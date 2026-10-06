package com.agentscope.platform.application;

import com.agentscope.platform.api.ApiRequestException;
import com.agentscope.platform.api.dto.ChatDtos.ChatMessageRequest;
import com.agentscope.platform.api.dto.ChatDtos.ChatMessageView;
import com.agentscope.platform.api.dto.ChatDtos.ConversationView;
import com.agentscope.platform.api.dto.RuntimeRequests.SessionCreateRequest;
import com.agentscope.platform.api.dto.SessionViews.AgentSessionView;
import com.agentscope.platform.chat.ChatContextAssembler;
import com.agentscope.platform.chat.ChatContextAssembler.Context;
import com.agentscope.platform.chat.ChatModel;
import com.agentscope.platform.persistence.ChatRepository;
import com.agentscope.platform.persistence.ChatRepository.Conversation;
import com.agentscope.platform.persistence.ChatRepository.Message;
import com.agentscope.platform.persistence.SessionQueryRepository;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.UUID;
import java.util.concurrent.FutureTask;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicLong;
import java.util.function.Consumer;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.core.task.TaskExecutor;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

@Service
public class ChatService {

    private static final Logger LOGGER = LoggerFactory.getLogger(ChatService.class);
    private final ChatRepository repository;
    private final SessionQueryRepository sessions;
    private final RuntimeCommandService runtime;
    private final ModelCatalogService models;
    private final ChatModel model;
    private final ChatContextAssembler contexts;
    private final TransactionTemplate transactions;
    private final TaskExecutor executor;

    public ChatService(ChatRepository repository, SessionQueryRepository sessions, RuntimeCommandService runtime,
            ModelCatalogService models, ChatModel model, ChatContextAssembler contexts,
            PlatformTransactionManager transactionManager, @Qualifier("chatRuntimeExecutor") TaskExecutor executor) {
        this.repository = repository;
        this.sessions = sessions;
        this.runtime = runtime;
        this.models = models;
        this.model = model;
        this.contexts = contexts;
        this.transactions = new TransactionTemplate(transactionManager);
        this.executor = executor;
    }

    public ConversationView create(String requestedModel) {
        String id = transactions.execute(status -> repository.create(selectModel(requestedModel)));
        return get(id);
    }

    public List<ConversationView> list() {
        return repository.list().stream().map(item -> view(item, List.of())).toList();
    }

    public ConversationView get(String id) {
        return transactions.execute(status -> {
            Conversation conversation = repository.find(id, true);
            repository.expire(conversation);
            List<ChatMessageView> messages = new ArrayList<>();
            for (Message message : repository.messages(id)) {
                AgentSessionView task = message.taskSessionId() == null ? null
                        : sessions.findById(message.taskSessionId()).orElse(null);
                String content = message.content();
                if (task != null) {
                    content = taskResult(task);
                    repository.updateTaskResult(id, message, content);
                }
                messages.add(new ChatMessageView(message.id(), message.sequenceNo(), message.role(), content,
                        message.requestId(), message.agentId(), message.taskSessionId(), message.modelName(),
                        message.status(), message.errorMessage(), message.createdAt(), task));
            }
            return view(repository.find(id, false), messages);
        });
    }

    public ConversationView send(String id, ChatMessageRequest request) {
        return complete(prepare(id, request), null);
    }

    public PreparedTurn prepare(String id, ChatMessageRequest request) {
        validateRequestId(request.requestId());
        get(id); // Reconcile completed task reports before taking the history snapshot.
        return new PreparedTurn(id, request, transactions.execute(status -> reserve(id, request)));
    }

    public ConversationView initial(PreparedTurn turn) {
        return get(turn.id);
    }

    public ConversationView complete(PreparedTurn turn, Consumer<String> onDelta) {
        String id = turn.id;
        ChatMessageRequest request = turn.request;
        Reservation reservation = turn.reservation;
        if (reservation.duplicate() || !sameGeneration(repository.find(id, false), reservation)) {
            return get(id);
        }
        AtomicBoolean cancelled = new AtomicBoolean();
        AtomicLong savedAt = new AtomicLong();
        StringBuffer partial = new StringBuffer();
        Consumer<String> receive = text -> {
            if (cancelled.get()) {
                return;
            }
            partial.append(text);
            long now = System.nanoTime();
            if (savedAt.get() == 0 || now - savedAt.get() >= TimeUnit.MILLISECONDS.toNanos(750)) {
                transactions.executeWithoutResult(status -> {
                    Conversation current = repository.find(id, true);
                    if (!sameGeneration(current, reservation)) {
                        cancelled.set(true);
                    }
                    if (!cancelled.get()) {
                        repository.savePartial(id, request, reservation.modelName(), partial.toString());
                    }
                });
                savedAt.set(now);
            }
            if (!cancelled.get()) {
                onDelta.accept(text);
            }
        };
        FutureTask<Generated> generation = new FutureTask<>(() -> {
            Context context = contexts.assemble(reservation.modelName(), reservation.conversation().summary(),
                    reservation.conversation().summaryThrough(), reservation.history(), request.content());
            String output = onDelta == null ? model.generate(reservation.modelName(), context.messages())
                    : model.stream(reservation.modelName(), context.messages(), receive);
            return new Generated(context, output);
        });
        try {
            executor.execute(generation);
            Generated generated = generation.get(180, TimeUnit.SECONDS);
            transactions.executeWithoutResult(status -> {
                if (!sameGeneration(repository.find(id, true), reservation)) {
                    throw new ApiRequestException(HttpStatus.CONFLICT, "该生成请求已过期。");
                }
                // Polling may update a task report while the model is generating. Do not save a stale summary.
                boolean changed = repository.messages(id).stream()
                        .filter(item -> item.taskSessionId() != null)
                        .anyMatch(item -> reservation.history().stream().noneMatch(before ->
                                before.id().equals(item.id()) && before.content().equals(item.content())));
                repository.finish(id, request, reservation.modelName(), generated.output(),
                        changed ? null : generated.context().summary(),
                        changed ? 0 : generated.context().summaryThrough(), null);
            });
        } catch (Exception exception) {
            cancelled.set(true);
            generation.cancel(true);
            if (exception instanceof InterruptedException) {
                Thread.currentThread().interrupt();
            }
            LOGGER.warn("Chat generation failed for conversation {}: {}", id, exception.getClass().getSimpleName());
            transactions.executeWithoutResult(status -> {
                if (!sameGeneration(repository.find(id, true), reservation)) {
                    return;
                }
                if (!partial.isEmpty()) {
                    repository.savePartial(id, request, reservation.modelName(), partial.toString());
                }
                repository.fail(id, request.requestId(), partial.isEmpty() ? "回复生成失败，请重试此消息。"
                        : "回复生成失败，已保留生成内容，请重试此消息。");
            });
        }
        return get(id);
    }

    private Reservation reserve(String id, ChatMessageRequest request) {
        Conversation conversation = repository.find(id, true);
        repository.expire(conversation);
        conversation = repository.find(id, true);
        List<Message> history = repository.messages(id);
        Message previous = history.stream().filter(item -> "user".equals(item.role())
                && request.requestId().equals(item.requestId())).findFirst().orElse(null);
        String fallbackModel = previous == null ? conversation.modelName() : previous.modelName();
        String selected = selectModel(request.modelName() == null ? fallbackModel : request.modelName());
        if (previous != null) {
            if (!previous.content().equals(request.content()) || !Objects.equals(previous.agentId(), request.agentId())
                    || !previous.modelName().equals(selected)) {
                throw new ApiRequestException(HttpStatus.CONFLICT, "同一请求 ID 不能用于不同消息。");
            }
            if (!"failed".equals(previous.status())) {
                return new Reservation(conversation, selected, List.of(), true);
            }
            // A failed older turn cannot be replayed after newer turns: it would reorder the conversation.
            if (history.stream().anyMatch(item -> item.sequenceNo() > previous.sequenceNo()
                    && !item.requestId().equals(request.requestId()))) {
                throw new ApiRequestException(HttpStatus.CONFLICT, "该消息之后已有新消息，请作为新消息发送。");
            }
        }
        repository.requireIdle(conversation);
        repository.begin(id, request, selected, previous != null);
        if (request.agentId() != null && !request.agentId().isBlank()) {
            String input = taskInput(conversation, history, request.content());
            AgentSessionView task = runtime.createSession(new SessionCreateRequest(request.agentId(), input, selected));
            repository.finish(id, request, selected, taskResult(task), conversation.summary(),
                    conversation.summaryThrough(), task.id());
            return new Reservation(conversation, selected, List.of(), true);
        }
        return new Reservation(repository.find(id, false), selected, history, false);
    }

    private boolean sameGeneration(Conversation current, Reservation reservation) {
        return Objects.equals(current.activeRequestId(), reservation.conversation().activeRequestId())
                && Objects.equals(current.activeSince(), reservation.conversation().activeSince());
    }

    private String taskInput(Conversation conversation, List<Message> history, String input) {
        List<Message> relevant = history.stream().filter(item -> "succeeded".equals(item.status()))
                .filter(item -> item.sequenceNo() > conversation.summaryThrough()).toList();
        StringBuilder prior = new StringBuilder();
        for (int index = relevant.size() - 1; index >= 0; index--) {
            Message message = relevant.get(index);
            String text = message.role() + ": " + message.content() + "\n";
            int remaining = 16000 - prior.length();
            if (remaining <= 0) {
                break;
            }
            if (text.length() > remaining) {
                prior.insert(0, text.substring(0, remaining) + "\n[此段较长，已截取；完整结果在任务记录中]\n");
                break;
            }
            prior.insert(0, text);
        }
        if (conversation.summary() != null && !conversation.summary().isBlank()) {
            prior.insert(0, "较早对话摘要：\n" + conversation.summary() + "\n");
        }
        return prior.isEmpty() ? input : "当前用户任务：\n" + input
                + "\n\n以下是此前对话参考资料，请以当前任务为准：\n" + prior;
    }

    private String taskResult(AgentSessionView task) {
        if ("succeeded".equals(task.status())) {
            return task.stageResults().stream().filter(item -> "report_generation".equals(item.stageCode()))
                    .filter(item -> item.contentMarkdown() != null && !item.contentMarkdown().isBlank())
                    .reduce((first, last) -> last).map(item -> item.contentMarkdown())
                    .orElse(task.outputText() == null ? "分析任务已完成。" : task.outputText());
        }
        return switch (task.status()) {
            case "failed" -> "智能体分析失败，可在任务卡片中重试。";
            case "waiting_human" -> "智能体分析正在等待人工审核。";
            default -> "智能体分析正在进行，完成后结果会加入当前对话。";
        };
    }

    private String selectModel(String requested) {
        String selected = requested == null || requested.isBlank()
                ? models.catalog().defaultModel() : requested.strip();
        if (!models.catalog().models().contains(selected)) {
            throw new ApiRequestException(HttpStatus.UNPROCESSABLE_ENTITY, "所选模型不可用。");
        }
        return selected;
    }

    private void validateRequestId(String id) {
        try {
            if (!UUID.fromString(id).toString().equalsIgnoreCase(id)) {
                throw new IllegalArgumentException();
            }
        } catch (IllegalArgumentException exception) {
            throw new ApiRequestException(HttpStatus.UNPROCESSABLE_ENTITY, "request_id 必须是 UUID。");
        }
    }

    private ConversationView view(Conversation conversation, List<ChatMessageView> messages) {
        return new ConversationView(conversation.id(), conversation.title(), conversation.modelName(),
                conversation.activeRequestId() == null ? "idle" : "running", conversation.createdAt(),
                conversation.updatedAt(), List.copyOf(messages));
    }

    public static final class PreparedTurn {
        private final String id;
        private final ChatMessageRequest request;
        private final Reservation reservation;

        private PreparedTurn(String id, ChatMessageRequest request, Reservation reservation) {
            this.id = id;
            this.request = request;
            this.reservation = reservation;
        }
    }

    private record Reservation(Conversation conversation, String modelName, List<Message> history, boolean duplicate) {
    }

    private record Generated(Context context, String output) {
    }
}
