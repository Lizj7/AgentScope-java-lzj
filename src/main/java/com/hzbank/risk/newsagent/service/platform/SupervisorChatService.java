package com.hzbank.risk.newsagent.service.platform;

import com.hzbank.risk.newsagent.util.MdcScope;
import com.hzbank.risk.newsagent.util.MdcUtils;

import com.hzbank.risk.newsagent.util.LogSupport;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.hzbank.risk.newsagent.common.platform.constant.ChatLimits;
import com.hzbank.risk.newsagent.common.platform.constant.ErrorMessages;
import com.hzbank.risk.newsagent.common.platform.constant.MessageRoles;
import com.hzbank.risk.newsagent.common.platform.constant.RecordStatus;
import com.hzbank.risk.newsagent.common.platform.exception.ApiRequestException;
import com.hzbank.risk.newsagent.config.platform.OpenAIModelFactory;
import com.hzbank.risk.newsagent.config.platform.PlatformProperties;
import com.hzbank.risk.newsagent.config.platform.SupervisorProperties;
import com.hzbank.risk.newsagent.constant.DateTimeConstant;
import com.hzbank.risk.newsagent.dto.platform.ChatDtos.ChatMessageRequest;
import com.hzbank.risk.newsagent.dto.platform.ChatDtos.TurnInput;
import com.hzbank.risk.newsagent.dto.platform.ChatDtos.ConversationTaskBoardView;
import com.hzbank.risk.newsagent.dto.platform.ChatDtos.ConversationTaskItemView;
import com.hzbank.risk.newsagent.dto.platform.ChatDtos.ConversationView;
import com.hzbank.risk.newsagent.dto.platform.ChatDtos.TaskArtifactView;
import com.hzbank.risk.newsagent.dto.platform.SessionViews.AgentSessionView;
import com.hzbank.risk.newsagent.entity.platform.JngAgentSessionEntity;
import com.hzbank.risk.newsagent.entity.platform.JngTaskArtifactEntity;
import com.hzbank.risk.newsagent.entity.platform.PmgAgentEntity;
import com.hzbank.risk.newsagent.mapper.platform.PmgAgentMapper;
import com.hzbank.risk.newsagent.repository.platform.ChatRepository;
import com.hzbank.risk.newsagent.service.ExternalCall.RiskQaService;
import com.hzbank.risk.newsagent.repository.platform.ChatRepository.ChatConversation;
import com.hzbank.risk.newsagent.repository.platform.ChatRepository.Message;
import com.hzbank.risk.newsagent.repository.platform.JngAigcImageParseLogRepository;
import com.hzbank.risk.newsagent.repository.platform.SessionQueryRepository;
import com.hzbank.risk.newsagent.repository.platform.SupervisorTaskRepository;
import com.hzbank.risk.newsagent.runtime.GetCurrentTimeTool;
import com.hzbank.risk.newsagent.runtime.supervisor.CancelTaskTool;
import com.hzbank.risk.newsagent.runtime.supervisor.DispatchSubagentTool;
import com.hzbank.risk.newsagent.runtime.supervisor.InspectTaskProgressTool;
import com.hzbank.risk.newsagent.runtime.supervisor.ListConversationTasksTool;
import com.hzbank.risk.newsagent.runtime.supervisor.SupervisorExecutionContext;
import com.hzbank.risk.newsagent.runtime.supervisor.SupervisorRiskQaTool;
import com.hzbank.risk.newsagent.runtime.supervisor.SupervisorWebSearchTool;
import com.hzbank.risk.newsagent.runtime.supervisor.WorkspaceEditFileTool;
import com.hzbank.risk.newsagent.runtime.supervisor.WorkspaceListFilesTool;
import com.hzbank.risk.newsagent.runtime.supervisor.WorkspaceReadFileTool;
import com.hzbank.risk.newsagent.runtime.supervisor.WorkspaceWriteFileTool;
import com.hzbank.risk.newsagent.util.LlmSessionContext;
import io.agentscope.core.agent.RuntimeContext;
import io.agentscope.core.event.AgentEvent;
import io.agentscope.core.event.AgentResultEvent;
import io.agentscope.core.event.TextBlockDeltaEvent;
import io.agentscope.core.event.ToolCallStartEvent;
import io.agentscope.core.event.ToolResultEndEvent;
import io.agentscope.core.message.GenerateReason;
import io.agentscope.core.message.Msg;
import io.agentscope.core.state.AgentState;
import io.agentscope.core.tool.Toolkit;
import io.agentscope.extensions.model.openai.OpenAIChatModel;
import io.agentscope.harness.agent.HarnessAgent;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.support.TransactionTemplate;

import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicLong;
import java.util.concurrent.atomic.AtomicReference;
import java.util.function.BiConsumer;

/**
 * Super-Agent（主智能体 / Claw 协调器）对话引擎。
 *
 * <p>作为用户唯一面对的对话入口，彻底取代前置硬意图分类器：
 * <ul>
 *   <li>简单咨询/概念解释/快速联网检索：直接流式作答，不拉起任何重型子智能体；</li>
 *   <li>专业长流程分析任务：自主调用 {@code dispatch_subagent}（支持单轮并发派发多笔）投递到后台三级并发调度器；</li>
 *   <li>Claw 模式监测与控制：随时通过看板快照与
 *       {@code list_conversation_tasks}/{@code inspect_task_progress}/{@code cancel_task} 汇报或取消子任务；</li>
 *   <li>受控原生文件能力：通过 {@code workspace_list_files}/{@code workspace_read_file} 
 *       只读分析子任务 PDF/TXT 产物，通过 {@code workspace_write_file}/{@code workspace_edit_file} 
 *       在 {@code supervisor/} 目录撰写和修订汇总文档。</li>
 * </ul>
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class SupervisorChatService {

    private static final DateTimeFormatter TS =
            DateTimeFormatter.ofPattern(DateTimeConstant.DATE_TIME_PATTERN);

    private final PlatformProperties platformProperties;
    private final SupervisorProperties supervisorProperties;
    private final ChatRepository chatRepository;
    private final ChatService chatService;
    private final ModelCatalogService modelCatalogService;
    private final TitleGenerateService titleGenerateService;
    private final SupervisorContextAssembler contextAssembler;
    private final SupervisorWorkspaceService workspaceService;
    private final SubagentTaskDispatcher taskDispatcher;
    private final SupervisorTaskRepository supervisorTaskRepository;
    private final SessionQueryRepository sessionQueryRepository;
    private final ExternalWebSearchService externalWebSearchService;
    private final RiskQaService riskQaService;
    private final JngAigcImageParseLogRepository imageParseLogRepository;
    private final PmgAgentMapper agentMapper;
    private final ObjectMapper objectMapper;
    private final TransactionTemplate transactions;
    private final WorkflowIntakeGateService intakeGate;

    /** 活跃流式主智能体句柄表（conversationId -> HarnessAgent），支持前端点击停止立即 interrupt。 */
    private final Map<String, HarnessAgent> activeSupervisorAgents = new ConcurrentHashMap<>();

    /** 活跃流式主智能体执行线程表，用于在底层 HTTP/Reactor 阻塞时立刻打断等待。 */
    private final Map<String, Thread> activeSupervisorThreads = new ConcurrentHashMap<>();

    /** 活跃流式主智能体中断标记表，用于区分用户主动停止与系统异常。 */
    private final Map<String, AtomicBoolean> activeInterruptFlags = new ConcurrentHashMap<>();

    /** 预占不带识别结果的主控轮次。 */
    public PreparedSupervisorTurn prepareSupervisorTurn(
            String id, ChatMessageRequest request, String operNo, String nodeNo, String token, Long aigcLogId) {
        return prepareSupervisorTurn(id, new TurnInput(request, null, null, aigcLogId, null), operNo, nodeNo, token);
    }

    /** 事务内预占本轮对话，用户消息保留原文，只有主控实际输入附带识别内容。 */
    public PreparedSupervisorTurn prepareSupervisorTurn(
            String conversationId, TurnInput input, String operNo, String nodeNo, String token) {
        ChatMessageRequest request = input.original();
        Long aigcLogId = input.imageLogId();
        return transactions.execute(
                status -> {
                    chatRepository.findUser(conversationId, operNo);
                    ChatConversation conversation = chatRepository.findInternal(conversationId, true);
                    chatRepository.expire(conversation);
                    conversation = chatRepository.findInternal(conversationId, true);

                    List<Message> history = chatRepository.listChatMsgByConversationId(conversationId);
                    Message previous =
                            history.stream()
                                    .filter(
                                            item ->
                                                    MessageRoles.USER.equals(item.role())
                                                            && request.requestId().equals(item.requestId()))
                                    .findFirst()
                                    .orElse(null);

                    String fallbackModel =
                            previous == null ? conversation.modelName() : previous.modelName();
                    String selectedModel =
                            selectModel(
                                    request.modelName() == null ? fallbackModel : request.modelName());

                    if (previous != null) {
                        if (!previous.content().equals(request.content())
                                || !Objects.equals(previous.agentId(), request.agentId())
                                || !previous.modelName().equals(selectedModel)) {
                            throw new ApiRequestException(HttpStatus.CONFLICT, "同一请求 ID 不能用于不同消息。");
                        }
                        if (!RecordStatus.FAILED.equals(previous.status())) {
                            return new PreparedSupervisorTurn(
                                    conversationId,
                                    null,
                                    request,
                                    selectedModel,
                                    operNo,
                                    nodeNo,
                                    input.executionText(),
                                    true,
                                    null,
                                    token);
                        }
                        if (history.stream()
                                .anyMatch(
                                        item ->
                                                item.sequenceNo() > previous.sequenceNo()
                                                        && !request.requestId().equals(item.requestId()))) {
                            throw new ApiRequestException(
                                    HttpStatus.CONFLICT, "该消息之后已有新消息，请作为新消息发送。");
                        }
                    }

                    chatRepository.requirePreparation(conversation, input.preparationId());
                    String title = resolveConversationTitle(conversationId, conversation, request.content());
                    String assistantMessageId =
                            chatRepository.beginWithPendingAssistant(
                                    conversationId, request, selectedModel, previous != null, title);

                    if (aigcLogId != null) {
                        imageParseLogRepository.updateAgentSessionAndFilePath(
                                aigcLogId, assistantMessageId, request.filePath(), request.requestId());
                    }

                    return new PreparedSupervisorTurn(
                            conversationId,
                            assistantMessageId,
                            request,
                            selectedModel,
                            operNo,
                            nodeNo,
                            input.executionText(),
                            false,
                            intakeGate.startTurn(
                                    request.content(), input.ocrText() != null,
                                    conversationId, confirmsPendingExecution(request, history)),
                            token);
                });
    }

    /** 只有紧邻主控明确的执行确认问题时，简短肯定答复才代表同意执行。 */
    private boolean confirmsPendingExecution(ChatMessageRequest request, List<Message> history) {
        if (!request.content().strip().matches("(?i)(?:好|好的|可以|是|是的|确认|同意|ok|yes)[。！!]*")) {
            return false;
        }
        // history 来自已核对操作员归属并锁定的当前会话。只看紧邻的成功主控回复，不能跳过失败或其他目标。
        return history.stream()
                .filter(message -> !request.requestId().equals(message.requestId()))
                .reduce((previous, last) -> last)
                .filter(last -> MessageRoles.ASSISTANT.equals(last.role()) && last.agentId() == null
                        && last.taskSessionId() == null && RecordStatus.SUCCEEDED.equals(last.status())
                        && last.content() != null)
                .map(last -> last.content().strip().matches(
                        "(?s)(?:.*[。！？?\\n]\\s*)?(?:是否|要我|需要我|确认|可以|要不要)(?:需要|要|我|现在|立即|帮你|为您|为你){0,4}"
                                + "(?:继续|重新)?(?:执行|派发|启动|运行|重试|生成|分析|处理|导出|计算)"
                                + "[^。！？?\\n]{0,80}[？?]"))
                .orElse(false);
    }

    /** 读取主智能体预占后的初始会话视图（供 SSE accepted 事件推送）。 */
    public ConversationView loadInitialConversation(PreparedSupervisorTurn turn) {
        return chatService.getConversationDetail(turn.conversationId(), turn.operNo());
    }

    /**
     * 执行主智能体流式 ReAct 轮次：实时推送 {@code delta}/{@code tool_status}/{@code task_dispatched} 事件，
     * 并在结束时落库最终回复与释放会话占用。
     */
    public ConversationView executeSupervisorTurn(
            PreparedSupervisorTurn turn, BiConsumer<String, Object> sseEmitter) {
        if (turn.duplicate()) {
            return chatService.getConversationDetail(turn.conversationId(), turn.operNo());
        }
        // 快筛直答沿用本轮的 PENDING 消息，模型不可用时也能完成，不注册任何工具。
        String directReply = turn.intake().supervisorReply();
        if (directReply != null) {
            transactions.executeWithoutResult(s -> chatRepository.finish(turn.conversationId(),
                    turn.request(), turn.modelName(), directReply, null, 0, null));
            return chatService.getConversationDetail(turn.conversationId(), turn.operNo());
        }
        if (!platformProperties.isModelConfigured()) {
            transactions.executeWithoutResult(
                    s ->
                            chatRepository.fail(
                                    turn.conversationId(),
                                    turn.request().requestId(),
                                    ErrorMessages.LLM_API_KEY_OR_LEGACY_DEEPSEEK_API_KEY_IS_NOT_CONFIGURED));
            return chatService.getConversationDetail(turn.conversationId(), turn.operNo());
        }

        String conversationId = turn.conversationId();
        String requestId = turn.request().requestId();
        long start = System.nanoTime();
        List<PmgAgentEntity> subagents = contextAssembler.listDispatchableSubagents();
        String sysPrompt = contextAssembler.buildSystemPrompt(conversationId, subagents);
        List<Msg> inputMessages =
                contextAssembler.buildInputMessages(
                        conversationId, requestId, turn.executionText());

        // token 已在 web 请求线程上由 Controller 提前提取（见 PreparedSupervisorTurn.token），
        // 此处直接复用，避免在异步线程中访问 @RequestScope bean 导致 ScopeNotActiveException
        String currentToken = turn.token();
        SupervisorExecutionContext execCtx =
                new SupervisorExecutionContext(
                        conversationId,
                        turn.assistantMessageId(),
                        requestId,
                        turn.operNo(),
                        turn.nodeNo(),
                        turn.modelName(),
                        subagents,
                        taskDispatcher,
                        supervisorTaskRepository,
                        sessionQueryRepository,
                        workspaceService,
                        externalWebSearchService,
                        riskQaService,
                        currentToken,
                        objectMapper,
                        sseEmitter);

        Toolkit toolkit = buildSupervisorToolkit(execCtx, turn.intake());
        Set<String> allowedTools = new LinkedHashSet<>(toolkit.getToolNames());
        StringBuilder streamedText = new StringBuilder();
        AtomicReference<String> finalResultText = new AtomicReference<>(null);
        AtomicBoolean interrupted = new AtomicBoolean(false);
        AtomicLong lastSavedNanos = new AtomicLong(0L);

        var snapshot = MdcUtils.getCopyOfContextMap();
        Map<String, Long> toolStarts = new java.util.concurrent.ConcurrentHashMap<>();
        log.info("[主智能体] 开始流式推理 model={} subagentCount={} historyMsgCount={}",
                LogSupport.summary(turn.modelName()), subagents.size(), inputMessages.size());
        LlmSessionContext.set(conversationId);
        try (HarnessAgent agent = buildSupervisorAgent(turn, sysPrompt, toolkit, allowedTools)) {
            activeSupervisorAgents.put(conversationId, agent);
            activeSupervisorThreads.put(conversationId, Thread.currentThread());
            activeInterruptFlags.put(conversationId, interrupted);
            AgentState state =
                    AgentState.builder()
                            .userId(turn.operNo() == null ? "platform" : turn.operNo())
                            .sessionId(conversationId)
                            .build();
            RuntimeContext runtimeContext =
                    RuntimeContext.builder()
                            .userId(turn.operNo() == null ? "platform" : turn.operNo())
                            .sessionId(conversationId)
                            .agentState(state)
                            .build();

            agent.streamEvents(inputMessages, runtimeContext)
                    .doOnNext(
                            event -> {
                                try (MdcScope ignored = MdcScope.withSnapshot(snapshot)) {
                                    handleSupervisorEvent(
                                            event,
                                            turn,
                                            execCtx,
                                            streamedText,
                                            finalResultText,
                                            interrupted,
                                            lastSavedNanos, toolStarts);
                                }
                            })
                    // 派发被拒即终止本轮推理，不再让主控改写请求重试或自行生成产物。
                    .takeUntil(event -> turn.intake().supervisorReply() != null)
                    .blockLast();

            String reply = turn.intake().supervisorReply();
            String output = reply == null || !execCtx.dispatchedTasks().isEmpty()
                    ? resolveFinalOutput(finalResultText.get(), streamedText.toString(), execCtx) : reply;
            if (interrupted.get()) {
                transactions.executeWithoutResult(
                        s -> {
                            if (!output.isBlank()) {
                                chatRepository.savePartial(
                                        conversationId, turn.request(), turn.modelName(), output);
                            }
                            chatRepository.stop(conversationId, requestId);
                        });
            } else {
                transactions.executeWithoutResult(
                        s ->
                                chatRepository.finish(
                                        conversationId,
                                        turn.request(),
                                        turn.modelName(),
                                        output,
                                        null,
                                        0,
                                        null));
            }
        } catch (Exception e) {
            boolean stoppedByUser = interrupted.get() || Thread.interrupted();
            String partial = streamedText.toString();
            if (stoppedByUser) {
                log.info("[主智能体] 主智能体流式执行已响应用户停止 conversationId={} requestId={}", conversationId, requestId);
                transactions.executeWithoutResult(
                        s -> {
                            if (!partial.isBlank()) {
                                chatRepository.savePartial(
                                        conversationId, turn.request(), turn.modelName(), partial);
                            }
                            chatRepository.stop(conversationId, requestId);
                        });
            } else {
                log.error("[主智能体] 执行失败 conversationId={} requestId={} costMs={}",
                        conversationId, requestId, LogSupport.costMs(start), e);
                transactions.executeWithoutResult(
                        s -> {
                            if (!partial.isBlank()) {
                                chatRepository.savePartial(
                                        conversationId, turn.request(), turn.modelName(), partial);
                            }
                            chatRepository.fail(
                                    conversationId,
                                    requestId,
                                    partial.isBlank()
                                            ? "主智能体生成回复失败：" + safeMessage(e)
                                            : "回复生成中断，已保留部分内容：" + safeMessage(e));
                        });
            }
        } finally {
            String output = finalResultText.get();
            log.info("[主智能体] 轮次结束 interrupted={} outputLen={} dispatchedCount={} costMs={}",
                    interrupted.get(), output == null ? streamedText.length() : output.length(),
                    execCtx.dispatchedTasks().size(), LogSupport.costMs(start));
            activeSupervisorAgents.remove(conversationId);
            activeSupervisorThreads.remove(conversationId);
            activeInterruptFlags.remove(conversationId);
            LlmSessionContext.clear();
        }
        return chatService.getConversationDetail(conversationId, turn.operNo());
    }

    /** 若当前对话的主智能体正在流式生成，立即触发 SDK 中断并打断阻塞中的工作线程。 */
    public boolean stopSupervisorIfActive(String conversationId) {
        HarnessAgent active = activeSupervisorAgents.get(conversationId);
        Thread worker = activeSupervisorThreads.get(conversationId);
        AtomicBoolean flag = activeInterruptFlags.get(conversationId);
        if (active == null && worker == null) {
            return false;
        }
        log.info("[主智能体] 中断正在流式生成的主智能体 conversationId={}", conversationId);
        if (flag != null) {
            flag.set(true);
        }
        if (active != null) {
            try {
                active.interrupt();
            } catch (Exception e) {
                log.warn("[主智能体] interrupt 异常 conversationId={}: {}", conversationId,
                        LogSupport.error(e));
            }
        }
        if (worker != null) {
            worker.interrupt();
        }
        return true;
    }

    /** 查询指定对话的 Claw 子任务看板（供前端状态栏与多任务并发轮询使用）。 */
    public ConversationTaskBoardView getConversationTaskBoard(String conversationId, String operNo) {
        // 校验当前操作员对该对话的访问权限
        chatRepository.findUser(conversationId, operNo);

        Map<String, String> agentNames = new LinkedHashMap<>();
        for (PmgAgentEntity a : agentMapper.selectList(null)) {
            agentNames.put(a.getId(), a.getName());
        }
        List<JngAgentSessionEntity> sessions =
                supervisorTaskRepository.listSessionsByConversation(conversationId);
        Map<String, LocalDateTime> starts = supervisorTaskRepository.sessionStarts(
                sessions.stream().map(JngAgentSessionEntity::getId).toList());
        Map<String, Integer> queuePositions =
                sessions.stream().anyMatch(s -> RecordStatus.QUEUED.equals(s.getStatus()))
                        ? supervisorTaskRepository.queuePositions() : Map.of();
        List<JngTaskArtifactEntity> allArtifacts =
                supervisorTaskRepository.listArtifactsByConversation(conversationId);
        Map<String, List<TaskArtifactView>> artByTask = new LinkedHashMap<>();
        for (JngTaskArtifactEntity art : allArtifacts) {
            artByTask
                    .computeIfAbsent(art.getTaskSessionId(), k -> new ArrayList<>())
                    .add(toArtifactView(art));
        }

        int running = 0;
        int queued = 0;
        var active = sessionQueryRepository.activeJobs(sessions.stream()
                .filter(s -> RecordStatus.WAITING_ASYNC_JOB.equals(s.getStatus()))
                .map(JngAgentSessionEntity::getId).toList());
        int waitingAsync = 0;
        int waitingHuman = 0;
        int succeeded = 0;
        int failed = 0;
        List<ConversationTaskItemView> items = new ArrayList<>(sessions.size());
        for (JngAgentSessionEntity s : sessions) {
            String status = s.getStatus() == null ? "" : s.getStatus();
            switch (status) {
                case RecordStatus.RUNNING -> running++;
                case RecordStatus.QUEUED -> queued++;
                case RecordStatus.WAITING_HUMAN -> waitingHuman++;
                case RecordStatus.WAITING_ASYNC_JOB -> waitingAsync++;
                case RecordStatus.SUCCEEDED -> succeeded++;
                case RecordStatus.FAILED -> failed++;
                default -> {
                    // 取消和停止不占用活跃任务计数。
                }
            }
            int queuePos =
                    RecordStatus.QUEUED.equals(status)
                            ? queuePositions.getOrDefault(s.getId(), 0)
                            : 0;
            // 看板轮询接口仅承载轻量元数据与排队位次，不重复回传完整 events 大载荷（避免与 /conversations/{id} 重复拉取）
            items.add(
                    new ConversationTaskItemView(
                            s.getId(),
                            s.getChatMessageId(),
                            s.getAgentId(),
                            agentNames.getOrDefault(s.getAgentId(), s.getAgentId()),
                            s.getTitle(),
                            status,
                            s.getCurrentStage(),
                            queuePos,
                            s.getDispatchSeq() == null ? 0 : s.getDispatchSeq(),
                            formatTs(starts.getOrDefault(s.getId(), s.getStartedAt())),
                            formatTs(s.getFinishedAt()),
                            formatTs(s.getCreatedAt()),
                            null,
                            active.get(s.getId()),
                            artByTask.getOrDefault(s.getId(), List.of())));
        }
        return new ConversationTaskBoardView(
                conversationId, running, queued, waitingHuman, waitingAsync, succeeded, failed, items);
    }

    /** 查询指定对话下的全部归档产物（含子任务 PDF/TXT 与主智能体撰写的 MD 文档）。 */
    public List<TaskArtifactView> listConversationArtifacts(String conversationId, String operNo) {
        chatRepository.findUser(conversationId, operNo);
        return supervisorTaskRepository.listArtifactsByConversation(conversationId).stream()
                .map(this::toArtifactView)
                .toList();
    }

    /** 取消或停止指定对话中的单个子任务，并返回更新后的看板视图。 */
    public ConversationTaskBoardView cancelConversationTask(
            String conversationId, String sessionId, String operNo, String reason) {
        chatRepository.findUser(conversationId, operNo);
        taskDispatcher.cancelSubagentTask(
                sessionId,
                conversationId,
                operNo,
                reason == null || reason.isBlank() ? "用户在任务看板主动取消" : reason);
        return getConversationTaskBoard(conversationId, operNo);
    }

    /** 消费单条主智能体流式 SDK 事件，推送 SSE delta / tool_status 并定时暂存部分文本。 */
    private void handleSupervisorEvent(
            AgentEvent event,
            PreparedSupervisorTurn turn,
            SupervisorExecutionContext execCtx,
            StringBuilder streamedText,
            AtomicReference<String> finalResultText,
            AtomicBoolean interrupted,
            AtomicLong lastSavedNanos, Map<String, Long> toolStarts) {
        if (event instanceof TextBlockDeltaEvent delta) {
            String chunk = delta.getDelta();
            if (chunk != null && !chunk.isEmpty()) {
                streamedText.append(chunk);
                execCtx.emitSse(
                        "delta",
                        Map.of(
                                "request_id", turn.request().requestId(),
                                "text", chunk));
                long now = System.nanoTime();
                if (lastSavedNanos.get() == 0L
                        || now - lastSavedNanos.get()
                                >= TimeUnit.MILLISECONDS.toNanos(
                                        ChatLimits.PARTIAL_SAVE_INTERVAL_MILLIS)) {
                    lastSavedNanos.set(now);
                    String snapshot = streamedText.toString();
                    transactions.executeWithoutResult(
                            s ->
                                    chatRepository.savePartial(
                                            turn.conversationId(),
                                            turn.request(),
                                            turn.modelName(),
                                            snapshot));
                }
            }
        } else if (event instanceof ToolCallStartEvent toolStart) {
            String toolName = toolStart.getToolCallName();
            toolStarts.put(String.valueOf(toolStart.getToolCallId()), System.nanoTime());
            log.info("[主智能体] 调用工具开始 tool={}", LogSupport.summary(toolName));
            execCtx.emitSse(
                    "tool_status",
                    Map.of(
                            "request_id", turn.request().requestId(),
                            "tool_name", toolName == null ? "" : toolName,
                            "label", describeToolAction(toolName),
                            "status", "running"));
        } else if (event instanceof ToolResultEndEvent toolEnd) {
            String toolName = toolEnd.getToolCallName();
            Long start = toolStarts.remove(String.valueOf(toolEnd.getToolCallId()));
            log.info("[主智能体] 调用工具完成 tool={} costMs={}", LogSupport.summary(toolName),
                    start == null ? "-" : LogSupport.costMs(start));
            execCtx.emitSse(
                    "tool_status",
                    Map.of(
                            "request_id", turn.request().requestId(),
                            "tool_name", toolName == null ? "" : toolName,
                            "label", describeToolAction(toolName),
                            "status", "done"));
        } else if (event instanceof AgentResultEvent resultEvent) {
            if (resultEvent.getResult() != null) {
                if (resultEvent.getResult().getGenerateReason() == GenerateReason.INTERRUPTED) {
                    interrupted.set(true);
                }
                String text = resultEvent.getResult().getTextContent();
                if (text != null && !text.isBlank()) {
                    finalResultText.set(text);
                }
            }
        }
    }

    /** 装配主智能体受控工具箱（无业务 MCP、无宿主机 Shell，仅含调度/监测/受限工作区文件/时钟/联网检索）。 */
    private Toolkit buildSupervisorToolkit(
            SupervisorExecutionContext ctx, WorkflowIntakeGateService.IntakeTurn intake) {
        Toolkit toolkit = new Toolkit();
        toolkit.registerAgentTool(new DispatchSubagentTool(ctx, intake));
        toolkit.registerAgentTool(new ListConversationTasksTool(ctx));
        toolkit.registerAgentTool(new InspectTaskProgressTool(ctx));
        toolkit.registerAgentTool(new CancelTaskTool(ctx));
        toolkit.registerAgentTool(new WorkspaceListFilesTool(ctx));
        toolkit.registerAgentTool(new WorkspaceReadFileTool(ctx));
        toolkit.registerAgentTool(new WorkspaceWriteFileTool(ctx, intake));
        toolkit.registerAgentTool(new WorkspaceEditFileTool(ctx, intake));
        toolkit.registerAgentTool(new GetCurrentTimeTool());
        if (supervisorProperties.isWebSearchEnabled()) {
            toolkit.registerAgentTool(new SupervisorWebSearchTool(ctx));
        }
        if (supervisorProperties.isRiskQaEnabled()) {
            toolkit.registerAgentTool(new SupervisorRiskQaTool(ctx));
        }
        return toolkit;
    }

    /** 构建轻量级主智能体 HarnessAgent（禁用沙箱容器与所有未经审批的内置工具）。 */
    private HarnessAgent buildSupervisorAgent(
            PreparedSupervisorTurn turn,
            String sysPrompt,
            Toolkit toolkit,
            Set<String> allowedTools) {
        OpenAIChatModel chatModel =
                OpenAIModelFactory.create(
                        platformProperties,
                        turn.modelName(),
                        supervisorProperties.getTemperature(),
                        true,
                        turn.conversationId());
        HarnessAgent agent =
                HarnessAgent.builder()
                        .agentId("supervisor-" + turn.conversationId())
                        .name("平台主智能体")
                        .sysPrompt(sysPrompt)
                        .model(chatModel)
                        .toolkit(toolkit)
                        .maxIters(supervisorProperties.getMaxIterations())
                        .enablePendingToolRecovery(false)
                        .disableFilesystemTools()
                        .disableShellTool()
                        .disableDynamicSkills()
                        .disableDefaultWorkspaceSkills()
                        .disableMemoryTools()
                        .disableMemoryHooks()
                        .disableTranscript()
                        .disableSessionPersistence()
                        .disableWorkspaceContext()
                        .disableAtPathExpansion()
                        .disableSubagents()
                        .disableDynamicSubagents()
                        .disableToolsConfig()
                        .disableCompaction()
                        .disableToolResultEviction()
                        .build();
        List<String> unapproved =
                agent.getToolkit().getToolNames().stream()
                        .filter(name -> !allowedTools.contains(name))
                        .toList();
        unapproved.forEach(agent.getToolkit()::removeTool);
        return agent;
    }

    /** 优先返回最终结果，缺失时使用流式文本或已派发任务摘要。 */
    private String resolveFinalOutput(
            String resultText, String streamed, SupervisorExecutionContext execCtx) {
        if (resultText != null && !resultText.isBlank()) {
            return resultText.trim();
        }
        if (streamed != null && !streamed.isBlank()) {
            return streamed.trim();
        }
        if (!execCtx.dispatchedTasks().isEmpty()) {
            StringBuilder sb = new StringBuilder("已为您派发以下后台子智能体任务：\n");
            for (var t : execCtx.dispatchedTasks()) {
                sb.append("- **").append(t.title()).append("** (`").append(t.taskId()).append("`) — ");
                if (RecordStatus.QUEUED.equals(t.status())) {
                    sb.append("排队中（第 ").append(t.queuePosition()).append(" 位）\n");
                } else {
                    sb.append("运行中\n");
                }
            }
            return sb.toString();
        }
        return "已完成处理。";
    }

    /** 生成新对话标题，生成失败时截取原始内容。 */
    private String resolveConversationTitle(
            String conversationId, ChatConversation conversation, String content) {
        String rawTitle = content.strip().replaceAll("[\\r\\n]+", " ");
        if ("新对话".equals(conversation.title()) && !rawTitle.isBlank()) {
            LlmSessionContext.set(conversationId);
            try {
                String compressed = titleGenerateService.generateTitle(rawTitle);
                if (compressed != null && !compressed.isBlank()) {
                    return compressed.strip();
                }
            } catch (Exception e) {
                log.warn("[主智能体] 生成标题降级截断: {}", LogSupport.error(e));
            } finally {
                LlmSessionContext.clear();
            }
        }
        return rawTitle.isEmpty()
                ? ""
                : rawTitle.substring(0, Math.min(ChatLimits.MAX_TITLE_LENGTH, rawTitle.length()));
    }

    /** 从模型目录选择并校验本轮模型。 */
    private String selectModel(String requested) {
        String selected =
                requested == null || requested.isBlank()
                        ? modelCatalogService.catalog().defaultModel()
                        : requested.strip();
        if (!modelCatalogService.catalog().models().contains(selected)) {
            throw new ApiRequestException(HttpStatus.UNPROCESSABLE_ENTITY, "所选模型不可用。");
        }
        return selected;
    }

    /** 将归档产物转换为看板摘要。 */
    private TaskArtifactView toArtifactView(JngTaskArtifactEntity art) {
        return new TaskArtifactView(
                art.getId(),
                art.getConversationId(),
                art.getTaskSessionId(),
                art.getArtifactType(),
                art.getFileName(),
                art.getMediaType(),
                art.getSizeBytes() == null ? 0L : art.getSizeBytes(),
                null,
                art.getSummaryText(),
                formatTs(art.getCreatedAt()));
    }

    /** 将当前工具名转换为面向用户的进度提示。 */
    private String describeToolAction(String toolName) {
        if (toolName == null) {
            return "正在处理...";
        }
        return switch (toolName) {
            case "dispatch_subagent" -> "正在派发专职子智能体任务";
            case "list_conversation_tasks" -> "正在同步当前对话任务看板";
            case "inspect_task_progress" -> "正在查询子任务实时进展";
            case "cancel_task" -> "正在取消/停止指定子任务";
            case "workspace_list_files" -> "正在检索工作区与归档产物目录";
            case "workspace_read_file" -> "正在阅读工作区报告/产物文件";
            case "workspace_write_file" -> "正在撰写主智能体汇总文档";
            case "workspace_edit_file" -> "正在修订主智能体工作区文档";
            case "supervisor_web_search", "web_search" -> "正在执行公开联网信息检索";
            case "supervisor_risk_qa", "risk_qa" -> "正在调用 AIGC 风险问答系统";
            case "get_current_time" -> "正在校准系统时间";
            default -> "正在调用工具 " + toolName;
        };
    }

    /** 按看板格式输出非空时间。 */
    private String formatTs(LocalDateTime time) {
        return time == null ? null : TS.format(time);
    }

    /** 取异常消息，消息为空时使用异常类名。 */
    private String safeMessage(Exception e) {
        return e.getMessage() == null || e.getMessage().isBlank()
                ? e.getClass().getSimpleName()
                : e.getMessage();
    }

    /** 主智能体预占上下文快照。 */
    public record PreparedSupervisorTurn(
            String conversationId,
            String assistantMessageId,
            ChatMessageRequest request,
            String modelName,
            String operNo,
            String nodeNo,
            String executionText,
            boolean duplicate,
            WorkflowIntakeGateService.IntakeTurn intake,
            /** 在 web 请求线程上预提取的 token，避免异步线程访问 @RequestScope bean */
            String token) {}
}
