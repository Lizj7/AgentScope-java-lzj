package com.hzbank.risk.newsagent.service.platform;

import com.hzbank.risk.newsagent.util.LogSupport;

import com.hzbank.risk.newsagent.util.SessionTraceCache;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ObjectNode;
import com.hzbank.risk.newsagent.common.platform.constant.ErrorMessages;
import com.hzbank.risk.newsagent.common.platform.constant.RecordStatus;
import com.hzbank.risk.newsagent.common.platform.constant.SkillTypes;
import com.hzbank.risk.newsagent.common.platform.exception.ApiRequestException;
import com.hzbank.risk.newsagent.common.platform.exception.HumanInteractionContractException;
import com.hzbank.risk.newsagent.common.platform.exception.ResourceNotFoundException;
import com.hzbank.risk.newsagent.common.platform.exception.WorkflowDefinitionException;
import com.hzbank.risk.newsagent.config.OperBaseInfo;
import com.hzbank.risk.newsagent.dto.platform.RunView;
import com.hzbank.risk.newsagent.dto.platform.RuntimeRequests.HumanInteractionResponse;
import com.hzbank.risk.newsagent.dto.platform.RuntimeRequests.RunCreateRequest;
import com.hzbank.risk.newsagent.dto.platform.RuntimeRequests.SessionCreateRequest;
import com.hzbank.risk.newsagent.dto.platform.SessionViews.AgentSessionView;
import com.hzbank.risk.newsagent.repository.platform.ChatRepository;
import com.hzbank.risk.newsagent.repository.platform.RunQueryRepository;
import com.hzbank.risk.newsagent.repository.platform.RuntimeConfigurationRepository;
import com.hzbank.risk.newsagent.repository.platform.SessionCommandRepository;
import com.hzbank.risk.newsagent.repository.platform.SessionQueryRepository;
import com.hzbank.risk.newsagent.repository.platform.SessionCommandRepository.CreatedSession;
import com.hzbank.risk.newsagent.repository.platform.SessionCommandRepository.LockedInteraction;
import com.hzbank.risk.newsagent.repository.platform.SessionCommandRepository.LockedSession;
import com.hzbank.risk.newsagent.repository.platform.SessionCommandRepository.ResumeRun;
import com.hzbank.risk.newsagent.runtime.AgentScopeRuntime;
import com.hzbank.risk.newsagent.runtime.HumanInteractionContractService;
import com.hzbank.risk.newsagent.runtime.RuntimeModels.AgentDefinition;
import com.hzbank.risk.newsagent.runtime.RuntimeModels.RuntimeCheckpoint;
import com.hzbank.risk.newsagent.runtime.RuntimeModels.SkillPackage;
import com.hzbank.risk.newsagent.runtime.RuntimeStateCodec;
import com.hzbank.risk.newsagent.runtime.SessionExecutionCoordinator;
import com.hzbank.risk.newsagent.service.sandbox.opensandbox.OpenSandboxLifecycleManager;
import com.hzbank.risk.newsagent.workflow.platform.WorkflowGuard;
import com.hzbank.risk.newsagent.workflow.platform.WorkflowManifestValidator;
import com.hzbank.risk.newsagent.workflow.platform.WorkflowState;
import io.agentscope.core.state.AgentState;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;

import java.util.LinkedHashMap;
import java.util.Map;

/** RuntimeCommandService 业务服务，负责业务校验与流程协调。 */
@Service
@lombok.RequiredArgsConstructor
public class RuntimeCommandService {

    private static final Logger LOGGER = LoggerFactory.getLogger(RuntimeCommandService.class);

    private final CutoverService cutoverService;

    private final RuntimeConfigurationRepository configurationRepository;

    private final SessionCommandRepository sessionCommandRepository;

    private final SessionQueryRepository sessionQueryRepository;

    private final RunQueryRepository runQueryRepository;

    private final RuntimeJournalService journalService;

    private final WorkflowManifestValidator workflowValidator;

    private final RuntimeStateCodec stateCodec;

    private final SessionExecutionCoordinator executionCoordinator;

    private final AgentScopeRuntime runtime;

    private final HumanInteractionContractService humanInteractionContracts;

    private final ObjectMapper objectMapper;

    private final ModelCatalogService modelCatalog;


    private final ChatRepository chatRepository;

    private final RunArchiveService runArchiveService;

    private final OpenSandboxLifecycleManager openSandboxLifecycleManager;

    /**
     * 创建智能体会话与首个检查点，并触发异步执行。
     *
     * <p>【事务后置异步回调 | TransactionSynchronization.afterCommit -> agentRuntimeExecutor】
     * 当前事务提交成功后，经由 {@link SessionExecutionCoordinator#submitCheckpointAsync}
     * 投递至异步线程池执行，避免子线程读到未提交的会话数据。
     */
    @Transactional
    public AgentSessionView createSession(SessionCreateRequest request, String operNo, String nodeNo) {
        long startNanos = System.nanoTime();
        cutoverService.requireSessionCreationAllowed();
        AgentDefinition agent =
                modelCatalog.forTask(loadCurrentAgent(request.agentId()), request.modelName());
        // 取 orchestrator markdown（单次取值 + 显式判空，防 markdown() 为 null 时误判自由模式）
        String orchestrator =
                agent.skills().stream()
                        .filter(skill -> SkillTypes.ORCHESTRATOR.equals(skill.role()))
                        .map(SkillPackage::markdown)
                        .filter(java.util.Objects::nonNull)
                        .findFirst()
                        .orElseThrow(
                                () ->
                                        unprocessableException(
                                                "SKILL-driven session requires exactly one"
                                                    + " orchestrator SKILL"));
        // 有 workflow 才解析；无 workflow → 自由模式，spec=null
        WorkflowManifestValidator.WorkflowSpec spec;
        if (workflowValidator.hasWorkflowManifest(orchestrator)) {
            try {
                spec = workflowValidator.parse(orchestrator);
            } catch (WorkflowDefinitionException exception) {
                throw unprocessableException(
                        Map.of("code", "invalid_workflow", "errors", exception.getErrors()));
            }
        } else {
            spec = null;
        }
        WorkflowState workflowState = (spec == null) ? null : WorkflowState.initial(spec.initial());
        // title 仅由用户原始输入派生；rawInputText 为空时回退用 inputText（兼容 /sessions 直连接口）
        String titleSource =
                request.rawInputText() != null && !request.rawInputText().isBlank()
                        ? request.rawInputText()
                        : request.inputText();
        CreatedSession created =
                sessionCommandRepository.insertSession(
                        agent.id(),
                        agent.modelName(),
                        request.inputText(),
                        titleSource,
                        spec,
                        workflowState,
                        configurationRepository.bindingSnapshot(agent),
                        stateCodec.emptyEnvelope(cutoverService.currentMode()),
                        operNo,
                        nodeNo,
                        request.conversationId());
        LockedSession locked =
                sessionCommandRepository.lockSession(created.sessionId()).orElseThrow();
        RuntimeCheckpoint checkpoint =
                sessionCommandRepository.checkpoint(
                        locked, created.runId(), request.inputText(), request.conversationId(), null);
        // 事务提交后再投递至异步执行器，避免未提交读导致的脏读问题
        SessionTraceCache.remember(created.sessionId());
        runAfterTransactionCommit(() -> executionCoordinator.submitCheckpointAsync(checkpoint));
        LOGGER.info("[命令入口] 创建智能体会话并投递执行 operNo={} agentId={} sessionId={} runId={} convId={} costMs={}",
                operNo, agent.id(), created.sessionId(), created.runId(), request.conversationId(),
                LogSupport.costMs(startNanos));
        return sessionQueryRepository.findById(created.sessionId()).orElseThrow();
    }

    /**
     * 重试已失败的智能体会话，并从持久化检查点恢复异步执行。
     *
     * <p>【事务后置异步回调 | TransactionSynchronization.afterCommit -> agentRuntimeExecutor】
     */
    @Transactional
    public AgentSessionView retrySession(String sessionId) {
        long startNanos = System.nanoTime();
        LockedSession session =
                sessionCommandRepository
                        .lockSession(sessionId)
                        .orElseThrow(
                                () ->
                                        new ResourceNotFoundException(
                                                ErrorMessages.AGENT_SESSION_NOT_FOUND));
        if (!RecordStatus.FAILED.equals(session.status())) {
            throw conflictException(ErrorMessages.ONLY_A_FAILED_SESSION_CAN_BE_RETRIED);
        }
        requireCheckpoint(session);
        if (journalService.retryAsyncJob(sessionId)) {
            SessionTraceCache.remember(sessionId);
            LOGGER.info("[命令入口] 重试会话已转交异步作业恢复 operNo={} agentId={} sessionId={} costMs={}",
                    session.operNo(), session.agentId(), sessionId, LogSupport.costMs(startNanos));
            return sessionQueryRepository.findById(sessionId).orElseThrow();
        }
        AgentDefinition agent =
                configurationRepository.findPinnedAgent(
                        session.agentId(), session.bindingSnapshotJson());
        WorkflowGuard guard = buildWorkflowGuard(session);
        AgentState restoredState = stateCodec.decode(session.stateJson(), session.id());
        if (guard.canFinish(restoredState)) {
            throw conflictException(ErrorMessages.WORKFLOW_IS_ALREADY_AT_A_TERMINAL_STAGE);
        }
        String prompt = buildContinuationPrompt(guard, restoredState);
        String conversationId = resolveConversationId(session);
        String runId =
                sessionCommandRepository.startRecoveryRun(session, agent.modelName(), prompt);
        RuntimeCheckpoint checkpoint =
                sessionCommandRepository.checkpoint(session, runId, prompt, conversationId, null);
        SessionTraceCache.remember(sessionId);
        runAfterTransactionCommit(() -> executionCoordinator.submitCheckpointAsync(checkpoint));
        LOGGER.info("[命令入口] 重试智能体会话并投递恢复运行 operNo={} agentId={} sessionId={} runId={} costMs={}",
                session.operNo(), session.agentId(), sessionId, runId, LogSupport.costMs(startNanos));
        return sessionQueryRepository.findById(sessionId).orElseThrow();
    }

    /**
     * 消费人工检查点响应，并基于新检查点恢复智能体会话的异步执行。
     *
     * <p>【事务后置异步回调 | TransactionSynchronization.afterCommit -> agentRuntimeExecutor】
     */
    @Transactional
    public AgentSessionView respondHumanInteraction(
            String sessionId, String interactionId, HumanInteractionResponse body) {
        long startNanos = System.nanoTime();
        LockedSession session =
                sessionCommandRepository
                        .lockSession(sessionId)
                        .orElseThrow(
                                () ->
                                        new ResourceNotFoundException(
                                                ErrorMessages.PENDING_INTERACTION_NOT_FOUND));
        LockedInteraction interaction =
                sessionCommandRepository
                        .lockInteraction(interactionId)
                        .filter(value -> sessionId.equals(value.sessionId()))
                        .orElseThrow(
                                () ->
                                        new ResourceNotFoundException(
                                                ErrorMessages.PENDING_INTERACTION_NOT_FOUND));
        if (!RecordStatus.PENDING.equals(interaction.status())
                || !RecordStatus.WAITING_HUMAN.equals(session.status())) {
            throw conflictException(ErrorMessages.INTERACTION_HAS_ALREADY_BEEN_HANDLED);
        }
        if (!body.response().isObject()) {
            throw unprocessableException(ErrorMessages.RESPONSE_MUST_BE_AN_OBJECT);
        }
        requireCheckpoint(session);
        AgentDefinition agent =
                configurationRepository.findPinnedAgent(
                        session.agentId(), session.bindingSnapshotJson());
        WorkflowGuard guard = buildWorkflowGuard(session);
        ObjectNode response;
        try {
            response =
                    humanInteractionContracts.normalizeResponse(
                            interaction.requestJson(), (ObjectNode) body.response());
        } catch (HumanInteractionContractException exception) {
            throw unprocessableException(
                    Map.of(
                            "code",
                            "invalid_human_interaction_response",
                            "message",
                            exception.getMessage()));
        }
        String interactionType = interaction.requestJson().path("interaction_type").asText(null);
        if ("retry".equals(response.path("action").asText())) {
            ObjectNode control = objectMapper.createObjectNode();
            control.put("type", "retry_stage");
            control.put("stage_code", session.currentStage());
            control.put("interaction_type", interactionType);
            control.put(
                    "instruction",
                    "Retry every external tool required by the current stage before advancing.");
            response.set("control", control);
        } else if (interactionType != null) {
            guard.recordHumanInteraction(interactionType);
        }
        JsonNode updatedWorkflowState = objectMapper.valueToTree(guard.state());
        String conversationId = resolveConversationId(session);
        ResumeRun resume =
                sessionCommandRepository.consumeInteraction(
                        session, interaction, agent.modelName(), response, updatedWorkflowState);
        RuntimeCheckpoint checkpoint =
                new RuntimeCheckpoint(
                        session.id(),
                        resume.runId(),
                        session.agentId(),
                        conversationId,
                        session.operNo(),
                        response.toString(),
                        session.stateJson(),
                        session.workflowSpecJson(),
                        updatedWorkflowState,
                        session.bindingSnapshotJson(),
                        resume.externalResult());
        SessionTraceCache.remember(sessionId);
        runAfterTransactionCommit(() -> executionCoordinator.submitCheckpointAsync(checkpoint));
        LOGGER.info("[命令入口] 消费人工检查点并投递恢复运行 operNo={} agentId={} sessionId={} runId={}"
                        + " interactionId={} action={} costMs={}",
                session.operNo(), session.agentId(), sessionId, resume.runId(), interactionId,
                response.path("action").asText("-"), LogSupport.costMs(startNanos));
        return sessionQueryRepository.findById(sessionId).orElseThrow();
    }

    /**
     * 用户手动停止会话：先中断执行线程，再在事务内标记 run/session/interaction 为终止态，
     * 并在事务提交后异步触发 NAS 归档。
     *
     * <p>【事务后置异步回调 | TransactionSynchronization.afterCommit -> @Async("nasArchiveExecutor")】
     * 若会话无活跃执行（如 waiting_human），仅走 DB 路径标记终态。
     */
    @Transactional
    public AgentSessionView stopSession(String sessionId) {
        LockedSession session =
                sessionCommandRepository
                        .lockSession(sessionId)
                        .orElseThrow(
                                () ->
                                        new ResourceNotFoundException(
                                                ErrorMessages.AGENT_SESSION_NOT_FOUND));
        LOGGER.info("[命令入口] 开始停止智能体会话 sessionId={} status={}", sessionId, session.status());
        if (RecordStatus.STOPPED.equals(session.status())) {
            throw conflictException(ErrorMessages.SESSION_IS_ALREADY_TERMINATED);
        }
        // 立即中断执行线程（若存在）；DB 状态由下方事务统一更新并返回停止前绑定的 sandboxId
        boolean interrupted = executionCoordinator.stop(sessionId);
        LOGGER.info("[命令入口] 停止会话线程中断结果 sessionId={} result={}", sessionId,
                interrupted ? "已中断活跃线程" : "无活跃执行（waiting_human/其他副本/已结束）");
        final String previousSandboxId = journalService.stopSession(sessionId);
        LOGGER.info(
                "[命令入口] 停止会话 DB 状态更新完成 sessionId={} previousSandboxId={}",
                sessionId,
                previousSandboxId);
        // 事务提交后再销毁 OpenSandbox 容器并触发 NAS 归档，确保 DB stopped 状态先于容器终止对其他副本可见。
        final String runId = sessionCommandRepository.findLatestRunId(sessionId);
        final String operNo = session.operNo();
        String boundConversation = executionCoordinator.findBoundConversationId(sessionId);
        final String conv =
                boundConversation != null && !boundConversation.isBlank()
                        ? boundConversation
                        : resolveConversationId(session);
        runAfterTransactionCommit(
                () -> {
                    openSandboxLifecycleManager.killSandboxQuietly(previousSandboxId);
                    try {
                        runArchiveService.archive(sessionId, runId, operNo, conv);
                    } catch (RuntimeException e) {
                        LOGGER.warn("[产物归档] 提交异步归档任务失败 sessionId={}", sessionId, e);
                    }
                });
        return sessionQueryRepository.findById(sessionId).orElseThrow();
    }

    /** 创建并同步执行一次调试运行（不走会话检查点与异步执行器）。 */
    public RunView createRun(RunCreateRequest request) {
        long startNanos = System.nanoTime();
        AgentDefinition agent = loadCurrentAgent(request.agentId());
        String runId =
                sessionCommandRepository.insertDebugRun(
                        agent.id(), request.inputText(), agent.modelName());
        LOGGER.info("[命令入口] 开始执行调试运行 agentId={} runId={} model={}",
                agent.id(), runId, LogSupport.summary(agent.modelName()));
        try {
            String output = runtime.executeDebug(agent, runId, request.inputText());
            journalService.finishDebugRun(runId, RecordStatus.SUCCEEDED, output, null);
            LOGGER.info("[命令入口] 调试运行完成 agentId={} runId={} status={} costMs={}",
                    agent.id(), runId, RecordStatus.SUCCEEDED, LogSupport.costMs(startNanos));
        } catch (RuntimeException exception) {
            LOGGER.error("[命令入口] 调试运行失败 agentId={} runId={} costMs={}",
                    agent.id(), runId, LogSupport.costMs(startNanos), exception);
            journalService.finishDebugRun(runId, RecordStatus.FAILED, null, exception.getMessage());
        }
        return runQueryRepository.findById(runId).orElseThrow();
    }

    /** 加载当前已发布的智能体定义，不存在时抛出 404。 */
    private AgentDefinition loadCurrentAgent(String agentId) {
        return configurationRepository
                .findCurrentAgent(agentId)
                .orElseThrow(() -> new ResourceNotFoundException(ErrorMessages.AGENT_NOT_FOUND));
    }

    /** 优先使用会话表自身记录的 conversation_id（主子智能体任务），缺失时回退查询旧聊天消息表。 */
    private String resolveConversationId(LockedSession session) {
        if (session.conversationId() != null && !session.conversationId().isBlank()) {
            return session.conversationId().trim();
        }
        return chatRepository == null ? null : chatRepository.findConversationIdBySessionId(session.id());
    }

    /** 校验会话具备可用的 Java 运行时检查点与工作流状态，不满足时抛出 409。 */
    private void requireCheckpoint(LockedSession session) {
        if (session.stateJson() == null
                || session.workflowSpecJson() == null
                || session.workflowStateJson() == null) {
            throw conflictException(ErrorMessages.AGENT_CHECKPOINT_IS_UNAVAILABLE);
        }
        try {
            stateCodec.requireJavaEnvelope(session.stateJson());
        } catch (IllegalStateException exception) {
            throw conflictException(exception.getMessage());
        }
    }

    /** 从锁定会话的检查点反序列化并构建工作流守卫。 */
    private WorkflowGuard buildWorkflowGuard(LockedSession session) {
        try {
            WorkflowManifestValidator.WorkflowSpec spec =
                    objectMapper.treeToValue(
                            session.workflowSpecJson(),
                            WorkflowManifestValidator.WorkflowSpec.class);
            WorkflowState state =
                    objectMapper.treeToValue(session.workflowStateJson(), WorkflowState.class);
            return new WorkflowGuard(spec, state);
        } catch (Exception exception) {
            throw conflictException(ErrorMessages.WORKFLOW_CHECKPOINT_IS_INVALID);
        }
    }

    /** 构造失败重试时传递给智能体的续跑提示词。 */
    private String buildContinuationPrompt(WorkflowGuard guard, AgentState state) {
        Map<String, Object> details = new LinkedHashMap<>();
        details.put("current_stage", guard.state().getCurrentStage());
        details.put("allowed_next", guard.allowedNext());
        details.put("unmet_requirements", guard.unmetCurrentRequirements(state));
        return "Continue the persisted orchestrator workflow without repeating the progress report. "
                + objectMapper.valueToTree(details);
    }

    /**
     * 【事务事件回调 | Spring TransactionSynchronization.afterCommit】
     * 注册事务提交后执行的回调；若当前无活跃事务同步上下文则立即执行。
     */
    private void runAfterTransactionCommit(Runnable runnable) {
        if (!TransactionSynchronizationManager.isSynchronizationActive()) {
            runnable.run();
            return;
        }
        TransactionSynchronizationManager.registerSynchronization(
                new TransactionSynchronization() {
                    @Override
                    public void afterCommit() {
                        runnable.run();
                    }
                });
    }

    /** 构造 409 Conflict 业务异常。 */
    private ApiRequestException conflictException(Object detail) {
        return new ApiRequestException(HttpStatus.CONFLICT, detail);
    }

    /** 构造 422 Unprocessable Entity 业务异常。 */
    private ApiRequestException unprocessableException(Object detail) {
        return new ApiRequestException(HttpStatus.UNPROCESSABLE_ENTITY, detail);
    }
}
