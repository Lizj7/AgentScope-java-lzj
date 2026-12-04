package com.agentscope.platform.service;

import com.agentscope.platform.chat.ChatContextAssembler;
import com.agentscope.platform.chat.ChatContextAssembler.Context;
import com.agentscope.platform.chat.ChatModel;
import com.agentscope.platform.chat.ChatSubagentRouter;
import com.agentscope.platform.common.constant.ChatLimits;
import com.agentscope.platform.common.constant.ErrorMessages;
import com.agentscope.platform.common.constant.MessageRoles;
import com.agentscope.platform.common.constant.RecordStatus;
import com.agentscope.platform.common.exception.ApiRequestException;
import com.agentscope.platform.dto.ChatDtos.ChatAgentOption;
import com.agentscope.platform.dto.ChatDtos.ChatMessageRequest;
import com.agentscope.platform.dto.ChatDtos.ChatMessageView;
import com.agentscope.platform.dto.ChatDtos.ConversationView;
import com.agentscope.platform.dto.RuntimeRequests.SessionCreateRequest;
import com.agentscope.platform.dto.SessionViews.AgentSessionView;
import com.agentscope.platform.persistence.repository.ChatRepository;
import com.agentscope.platform.persistence.repository.ChatRepository.Conversation;
import com.agentscope.platform.persistence.repository.ChatRepository.Message;
import com.agentscope.platform.persistence.repository.SessionQueryRepository;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.core.task.TaskExecutor;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.support.TransactionTemplate;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.FutureTask;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicLong;
import java.util.function.Consumer;

/** ChatService 业务服务，负责业务校验与流程协调。 */
@Service
@lombok.RequiredArgsConstructor
public class ChatService {

    private static final Logger LOGGER = LoggerFactory.getLogger(ChatService.class);
    private final ChatRepository repository;
    private final SessionQueryRepository sessions;
    private final RuntimeCommandService runtime;
    private final ModelCatalogService models;
    private final ChatModel model;
    private final ChatContextAssembler contexts;
    private final ChatSubagentRouter subagents;
    private final TransactionTemplate transactions;

    @Qualifier("chatRuntimeExecutor")
    private final TaskExecutor executor;

    /** 创建业务对象并返回处理结果。 */
    public ConversationView create(String requestedModel) {
        String id = transactions.execute(status -> repository.create(selectModel(requestedModel)));
        return get(id);
    }

    /** 处理 list 对应的业务逻辑。 */
    public List<ConversationView> list() {
        return repository.list().stream().map(item -> view(item, List.of())).toList();
    }

    /** 读取聊天可用的主智能体入口。 */
    public List<ChatAgentOption> agentOptions() {
        return subagents.options();
    }

    /** 读取当前对象的配置或业务属性。 */
    public ConversationView get(String id) {
        return transactions.execute(
                status -> {
                    Conversation conversation = repository.find(id, true);
                    repository.expire(conversation);
                    List<ChatMessageView> messages = new ArrayList<>();
                    for (Message message : repository.messages(id)) {
                        AgentSessionView task =
                                message.taskSessionId() == null
                                        ? null
                                        : sessions.findById(message.taskSessionId()).orElse(null);
                        String content = message.content();
                        if (task != null) {
                            content = taskResult(task);
                            repository.updateTaskResult(id, message, content);
                        }
                        messages.add(
                                new ChatMessageView(
                                        message.id(),
                                        message.sequenceNo(),
                                        message.role(),
                                        content,
                                        message.requestId(),
                                        message.agentId(),
                                        message.taskSessionId(),
                                        message.modelName(),
                                        message.status(),
                                        message.errorMessage(),
                                        message.createdAt(),
                                        task));
                    }
                    return view(repository.find(id, false), messages);
                });
    }

    /** 处理 send 对应的业务逻辑。 */
    public ConversationView send(String id, ChatMessageRequest request) {
        return complete(prepare(id, request), null);
    }

    /** 处理 prepare 对应的业务逻辑。 */
    public PreparedTurn prepare(String id, ChatMessageRequest request) {
        validateRequestId(request.requestId());
        get(id); // Reconcile completed task reports before taking the history snapshot.
        return new PreparedTurn(id, request, transactions.execute(status -> reserve(id, request)));
    }

    /** 处理 initial 对应的业务逻辑。 */
    public ConversationView initial(PreparedTurn turn) {
        return get(turn.id);
    }

    /** 处理 complete 对应的业务逻辑。 */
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
        Consumer<String> receive =
                text -> {
                    if (cancelled.get()) {
                        return;
                    }
                    partial.append(text);
                    long now = System.nanoTime();
                    if (savedAt.get() == 0
                            || now - savedAt.get()
                                    >= TimeUnit.MILLISECONDS.toNanos(
                                            ChatLimits.PARTIAL_SAVE_INTERVAL_MILLIS)) {
                        transactions.executeWithoutResult(
                                status -> {
                                    Conversation current = repository.find(id, true);
                                    if (!sameGeneration(current, reservation)) {
                                        cancelled.set(true);
                                    }
                                    if (!cancelled.get()) {
                                        repository.savePartial(
                                                id,
                                                request,
                                                reservation.modelName(),
                                                partial.toString());
                                    }
                                });
                        savedAt.set(now);
                    }
                    if (!cancelled.get()) {
                        onDelta.accept(text);
                    }
                };
        FutureTask<Generated> generation =
                new FutureTask<>(() -> generate(turn, onDelta == null ? null : receive));
        try {
            executor.execute(generation);
            Generated generated = generation.get(ChatLimits.REPLY_WAIT_SECONDS, TimeUnit.SECONDS);
            transactions.executeWithoutResult(status -> finishGeneration(turn, generated));
        } catch (Exception exception) {
            cancelled.set(true);
            generation.cancel(true);
            if (exception instanceof InterruptedException) {
                Thread.currentThread().interrupt();
            }
            LOGGER.warn(
                    "Chat generation failed for conversation {}: {}",
                    id,
                    exception.getClass().getSimpleName());
            transactions.executeWithoutResult(
                    status -> {
                        if (!sameGeneration(repository.find(id, true), reservation)) {
                            return;
                        }
                        if (!partial.isEmpty()) {
                            repository.savePartial(
                                    id, request, reservation.modelName(), partial.toString());
                        }
                        repository.fail(
                                id,
                                request.requestId(),
                                failureMessage(request, partial.isEmpty(), exception));
                    });
        }
        return get(id);
    }

    /** 在事务外完成主智能体路由或对话生成。 */
    private Generated generate(PreparedTurn turn, Consumer<String> onDelta) {
        Reservation reservation = turn.reservation;
        Conversation conversation = reservation.conversation();
        String modelName = reservation.modelName();
        String content = turn.request.content();
        if (ChatSubagentRouter.SUPER_AGENT_ID.equals(turn.request.agentId())) {
            String input = taskInput(conversation, reservation.history(), content);
            Optional<String> target = subagents.select(modelName, input);
            if (target.isPresent()) {
                return new Generated(
                        null,
                        conversation.summary(),
                        conversation.summaryThrough(),
                        new SessionCreateRequest(target.get(), input, modelName));
            }
        }
        Context context =
                contexts.assemble(
                        modelName,
                        conversation.summary(),
                        conversation.summaryThrough(),
                        reservation.history(),
                        content);
        String output = onDelta == null
                ? model.generate(modelName, context.messages())
                : model.stream(modelName, context.messages(), onDelta);
        return new Generated(output, context.summary(), context.summaryThrough(), null);
    }

    /** 在同一事务内创建子任务、关联消息并释放生成占用。 */
    private void finishGeneration(PreparedTurn turn, Generated generated) {
        Reservation reservation = turn.reservation;
        if (!sameGeneration(repository.find(turn.id, true), reservation)) {
            throw new ApiRequestException(HttpStatus.CONFLICT, "该生成请求已过期。");
        }
        boolean changed = hasTaskReportChanged(repository.messages(turn.id), reservation.history());
        AgentSessionView task = generated.delegation() == null
                ? null
                : runtime.createSession(generated.delegation());
        repository.finish(
                turn.id,
                turn.request,
                reservation.modelName(),
                task == null ? generated.output() : taskResult(task),
                changed ? null : generated.summary(),
                changed ? 0 : generated.summaryThrough(),
                task == null ? null : task.id());
    }

    /** 为失败的聊天轮次保存可直接展示的错误。 */
    private String failureMessage(ChatMessageRequest request, boolean noPartial, Exception failure) {
        if (!noPartial) {
            return "回复生成失败，已保留生成内容，请重试此消息。";
        }
        if (ChatSubagentRouter.SUPER_AGENT_ID.equals(request.agentId())) {
            Throwable cause = failure instanceof ExecutionException ? failure.getCause() : failure;
            if (cause instanceof ApiRequestException rejection && rejection.getDetail() instanceof String detail) {
                return detail;
            }
            return ErrorMessages.CHAT_SUPER_AGENT_FAILED;
        }
        return "回复生成失败，请重试此消息。";
    }

    /** 处理 reserve 对应的业务逻辑。 */
    private Reservation reserve(String id, ChatMessageRequest request) {
        Conversation conversation = repository.find(id, true);
        repository.expire(conversation);
        conversation = repository.find(id, true);
        List<Message> history = repository.messages(id);
        Message previous =
                history.stream()
                        .filter(
                                item ->
                                        MessageRoles.USER.equals(item.role())
                                                && request.requestId().equals(item.requestId()))
                        .findFirst()
                        .orElse(null);
        String fallbackModel = previous == null ? conversation.modelName() : previous.modelName();
        String selected =
                selectModel(request.modelName() == null ? fallbackModel : request.modelName());
        if (previous != null) {
            if (!previous.content().equals(request.content())
                    || !Objects.equals(previous.agentId(), request.agentId())
                    || !previous.modelName().equals(selected)) {
                throw new ApiRequestException(HttpStatus.CONFLICT, "同一请求 ID 不能用于不同消息。");
            }
            if (!RecordStatus.FAILED.equals(previous.status())) {
                return new Reservation(conversation, selected, List.of(), true);
            }
            // A failed older turn cannot be replayed after newer turns: it would reorder the
            // conversation.
            if (history.stream()
                    .anyMatch(
                            item ->
                                    item.sequenceNo() > previous.sequenceNo()
                                            && !item.requestId().equals(request.requestId()))) {
                throw new ApiRequestException(HttpStatus.CONFLICT, "该消息之后已有新消息，请作为新消息发送。");
            }
        }
        repository.requireIdle(conversation);
        repository.begin(id, request, selected, previous != null);
        if (request.agentId() != null
                && !request.agentId().isBlank()
                && !ChatSubagentRouter.SUPER_AGENT_ID.equals(request.agentId())) {
            String input = taskInput(conversation, history, request.content());
            AgentSessionView task =
                    runtime.createSession(
                            new SessionCreateRequest(request.agentId(), input, selected));
            repository.finish(
                    id,
                    request,
                    selected,
                    taskResult(task),
                    conversation.summary(),
                    conversation.summaryThrough(),
                    task.id());
            return new Reservation(conversation, selected, List.of(), true);
        }
        return new Reservation(repository.find(id, false), selected, history, false);
    }

    /** 检查模型生成期间任务报告是否被轮询更新，避免覆盖新的历史摘要。 */
    private boolean hasTaskReportChanged(List<Message> current, List<Message> previous) {
        for (Message message : current) {
            if (message.taskSessionId() != null
                    && previous.stream()
                            .noneMatch(
                                    before ->
                                            before.id().equals(message.id())
                                                    && before.content()
                                                            .equals(message.content()))) {
                return true;
            }
        }
        return false;
    }

    /** 处理 sameGeneration 对应的业务逻辑。 */
    private boolean sameGeneration(Conversation current, Reservation reservation) {
        return Objects.equals(
                        current.activeRequestId(), reservation.conversation().activeRequestId())
                && Objects.equals(current.activeSince(), reservation.conversation().activeSince());
    }

    /** 处理 taskInput 对应的业务逻辑。 */
    private String taskInput(Conversation conversation, List<Message> history, String input) {
        List<Message> relevant =
                history.stream()
                        .filter(item -> RecordStatus.SUCCEEDED.equals(item.status()))
                        .filter(item -> item.sequenceNo() > conversation.summaryThrough())
                        .toList();
        StringBuilder prior = new StringBuilder();
        for (int index = relevant.size() - 1; index >= 0; index--) {
            Message message = relevant.get(index);
            String text = message.role() + ": " + message.content() + "\n";
            int remaining = ChatLimits.MAX_HISTORY_CHARACTERS - prior.length();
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
        return prior.isEmpty()
                ? input
                : "当前用户任务：\n" + input + "\n\n以下是此前对话参考资料，请以当前任务为准：\n" + prior;
    }

    /** 处理 taskResult 对应的业务逻辑。 */
    private String taskResult(AgentSessionView task) {
        if (RecordStatus.SUCCEEDED.equals(task.status())) {
            return task.stageResults().stream()
                    .filter(item -> "report_generation".equals(item.stageCode()))
                    .filter(
                            item ->
                                    item.contentMarkdown() != null
                                            && !item.contentMarkdown().isBlank())
                    .reduce((first, last) -> last)
                    .map(item -> item.contentMarkdown())
                    .orElse(task.outputText() == null ? "分析任务已完成。" : task.outputText());
        }
        return switch (task.status()) {
            case RecordStatus.FAILED -> "智能体分析失败，可在任务卡片中重试。";
            case RecordStatus.WAITING_HUMAN -> "智能体分析正在等待人工审核。";
            default -> "智能体分析正在进行，完成后结果会加入当前对话。";
        };
    }

    /** 处理 selectModel 对应的业务逻辑。 */
    private String selectModel(String requested) {
        String selected =
                requested == null || requested.isBlank()
                        ? models.catalog().defaultModel()
                        : requested.strip();
        if (!models.catalog().models().contains(selected)) {
            throw new ApiRequestException(HttpStatus.UNPROCESSABLE_ENTITY, "所选模型不可用。");
        }
        return selected;
    }

    /** 校验输入内容与业务约束。 */
    private void validateRequestId(String id) {
        try {
            if (!UUID.fromString(id).toString().equalsIgnoreCase(id)) {
                throw new IllegalArgumentException();
            }
        } catch (IllegalArgumentException exception) {
            throw new ApiRequestException(HttpStatus.UNPROCESSABLE_ENTITY, "request_id 必须是 UUID。");
        }
    }

    /** 处理 view 对应的业务逻辑。 */
    private ConversationView view(Conversation conversation, List<ChatMessageView> messages) {
        return new ConversationView(
                conversation.id(),
                conversation.title(),
                conversation.modelName(),
                conversation.activeRequestId() == null ? "idle" : RecordStatus.RUNNING,
                conversation.createdAt(),
                conversation.updatedAt(),
                List.copyOf(messages));
    }

    /** PreparedTurn 类型，封装当前模块的数据与行为。 */
    public static final class PreparedTurn {
        private final String id;
        private final ChatMessageRequest request;
        private final Reservation reservation;

        /** 创建业务对象并返回处理结果。 */
        private PreparedTurn(String id, ChatMessageRequest request, Reservation reservation) {
            this.id = id;
            this.request = request;
            this.reservation = reservation;
        }
    }

    /** Reservation 类型，封装当前模块的数据与行为。 */
    private record Reservation(
            Conversation conversation,
            String modelName,
            List<Message> history,
            boolean duplicate) {}

    /** Generated 类型，封装当前模块的数据与行为。 */
    private record Generated(String output, String summary, int summaryThrough, SessionCreateRequest delegation) {}
}
