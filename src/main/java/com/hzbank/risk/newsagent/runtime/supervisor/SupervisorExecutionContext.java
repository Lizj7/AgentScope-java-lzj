package com.hzbank.risk.newsagent.runtime.supervisor;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.hzbank.risk.newsagent.entity.platform.PmgAgentEntity;
import com.hzbank.risk.newsagent.repository.platform.SessionQueryRepository;
import com.hzbank.risk.newsagent.repository.platform.SupervisorTaskRepository;
import com.hzbank.risk.newsagent.service.ExternalCall.RiskQaService;
import com.hzbank.risk.newsagent.service.platform.ExternalWebSearchService;
import com.hzbank.risk.newsagent.service.platform.SubagentTaskDispatcher;
import com.hzbank.risk.newsagent.service.platform.SubagentTaskDispatcher.DispatchResult;
import com.hzbank.risk.newsagent.service.platform.SupervisorWorkspaceService;

import java.util.List;
import java.util.Map;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.function.BiConsumer;

/**
 * 主智能体单轮执行上下文：承载当前对话归属信息、可派发子智能体白名单、单轮派发序号计数器与 SSE 事件回调。
 */
public final class SupervisorExecutionContext {

    private final String conversationId;
    private final String assistantMessageId;
    private final String requestId;
    private final String operNo;
    private final String nodeNo;
    private final String modelName;
    private final List<PmgAgentEntity> allowedSubagents;
    private final SubagentTaskDispatcher taskDispatcher;
    private final SupervisorTaskRepository taskRepository;
    private final SessionQueryRepository sessionQueryRepository;
    private final SupervisorWorkspaceService workspaceService;
    private final ExternalWebSearchService webSearchService;
    private final RiskQaService riskQaService;
    /** 当前请求的 JWT token（由 AuthJetInterceptor 注入 OperBaseInfo，在 web 请求线程内提取后传入）。 */
    private final String token;
    private final ObjectMapper objectMapper;
    private final BiConsumer<String, Object> sseEmitter;
    private final AtomicInteger dispatchSequence = new AtomicInteger(0);
    private final List<DispatchResult> dispatchedTasks = new CopyOnWriteArrayList<>();

    public SupervisorExecutionContext(
            String conversationId,
            String assistantMessageId,
            String requestId,
            String operNo,
            String nodeNo,
            String modelName,
            List<PmgAgentEntity> allowedSubagents,
            SubagentTaskDispatcher taskDispatcher,
            SupervisorTaskRepository taskRepository,
            SessionQueryRepository sessionQueryRepository,
            SupervisorWorkspaceService workspaceService,
            ExternalWebSearchService webSearchService,
            RiskQaService riskQaService,
            String token,
            ObjectMapper objectMapper,
            BiConsumer<String, Object> sseEmitter) {
        this.conversationId = conversationId;
        this.assistantMessageId = assistantMessageId;
        this.requestId = requestId;
        this.operNo = operNo;
        this.nodeNo = nodeNo;
        this.modelName = modelName;
        this.allowedSubagents = allowedSubagents == null ? List.of() : List.copyOf(allowedSubagents);
        this.taskDispatcher = taskDispatcher;
        this.taskRepository = taskRepository;
        this.sessionQueryRepository = sessionQueryRepository;
        this.workspaceService = workspaceService;
        this.webSearchService = webSearchService;
        this.riskQaService = riskQaService;
        this.token = token;
        this.objectMapper = objectMapper;
        this.sseEmitter = sseEmitter;
    }

    public String conversationId() {
        return conversationId;
    }

    public String assistantMessageId() {
        return assistantMessageId;
    }

    public String requestId() {
        return requestId;
    }

    public String operNo() {
        return operNo;
    }

    public String nodeNo() {
        return nodeNo;
    }

    public String modelName() {
        return modelName;
    }

    public List<PmgAgentEntity> allowedSubagents() {
        return allowedSubagents;
    }

    public SubagentTaskDispatcher taskDispatcher() {
        return taskDispatcher;
    }

    public SupervisorTaskRepository taskRepository() {
        return taskRepository;
    }

    public SessionQueryRepository sessionQueryRepository() {
        return sessionQueryRepository;
    }

    public SupervisorWorkspaceService workspaceService() {
        return workspaceService;
    }

    public ExternalWebSearchService webSearchService() {
        return webSearchService;
    }

    public RiskQaService riskQaService() {
        return riskQaService;
    }

    public String token() {
        return token;
    }

    public ObjectMapper objectMapper() {
        return objectMapper;
    }

    /** 分配本轮下一个单调递增的子任务派发序号（1, 2, 3...）。 */
    public int nextDispatchSeq() {
        return dispatchSequence.incrementAndGet();
    }

    /** 记录本轮已派发的子任务回执并实时向前端推送 task_dispatched SSE 事件。 */
    public void recordDispatchedTask(DispatchResult result) {
        dispatchedTasks.add(result);
        emitSse(
                "task_dispatched",
                Map.of(
                        "conversation_id", conversationId,
                        "request_id", requestId,
                        "chat_message_id", assistantMessageId == null ? "" : assistantMessageId,
                        "task_id", result.taskId(),
                        "agent_id", result.agentId(),
                        "agent_name", result.agentName(),
                        "title", result.title() == null ? "" : result.title(),
                        "status", result.status(),
                        "queue_position", result.queuePosition()));
    }

    public List<DispatchResult> dispatchedTasks() {
        return List.copyOf(dispatchedTasks);
    }

    /** 向前端 SSE 通道推送事件（同步非流式请求时静默忽略）。 */
    public void emitSse(String eventType, Object payload) {
        if (sseEmitter != null) {
            sseEmitter.accept(eventType, payload);
        }
    }
}
