package com.agentscope.platform.service;

import com.agentscope.platform.common.constant.ErrorMessages;
import com.agentscope.platform.common.constant.RecordStatus;
import com.agentscope.platform.common.constant.SkillTypes;
import com.agentscope.platform.common.exception.ApiRequestException;
import com.agentscope.platform.common.exception.HumanInteractionContractException;
import com.agentscope.platform.common.exception.ResourceNotFoundException;
import com.agentscope.platform.common.exception.WorkflowDefinitionException;
import com.agentscope.platform.dto.RunView;
import com.agentscope.platform.dto.RuntimeRequests.HumanInteractionResponse;
import com.agentscope.platform.dto.RuntimeRequests.RunCreateRequest;
import com.agentscope.platform.dto.RuntimeRequests.SessionCreateRequest;
import com.agentscope.platform.dto.SessionViews.AgentSessionView;
import com.agentscope.platform.persistence.repository.RunQueryRepository;
import com.agentscope.platform.persistence.repository.RuntimeConfigurationRepository;
import com.agentscope.platform.persistence.repository.SessionCommandRepository;
import com.agentscope.platform.persistence.repository.SessionCommandRepository.CreatedSession;
import com.agentscope.platform.persistence.repository.SessionCommandRepository.LockedInteraction;
import com.agentscope.platform.persistence.repository.SessionCommandRepository.LockedSession;
import com.agentscope.platform.persistence.repository.SessionCommandRepository.ResumeRun;
import com.agentscope.platform.persistence.repository.SessionQueryRepository;
import com.agentscope.platform.runtime.AgentScopeRuntime;
import com.agentscope.platform.runtime.HumanInteractionContractService;
import com.agentscope.platform.runtime.RuntimeModels.AgentDefinition;
import com.agentscope.platform.runtime.RuntimeModels.RuntimeCheckpoint;
import com.agentscope.platform.runtime.RuntimeStateCodec;
import com.agentscope.platform.runtime.SessionExecutionCoordinator;
import com.agentscope.platform.workflow.WorkflowGuard;
import com.agentscope.platform.workflow.WorkflowManifestValidator;
import com.agentscope.platform.workflow.WorkflowState;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ObjectNode;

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

    /** 创建业务对象并返回处理结果。 */
    @Transactional
    public AgentSessionView createSession(SessionCreateRequest request) {
        cutoverService.requireSessionCreationAllowed();
        AgentDefinition agent =
                modelCatalog.forTask(currentAgent(request.agentId()), request.modelName());
        String orchestrator =
                agent.skills().stream()
                        .filter(skill -> SkillTypes.ORCHESTRATOR.equals(skill.role()))
                        .findFirst()
                        .orElseThrow(
                                () ->
                                        unprocessable(
                                                "SKILL-driven session requires exactly one"
                                                    + " orchestrator SKILL"))
                        .markdown();
        WorkflowManifestValidator.WorkflowSpec spec;
        try {
            spec = workflowValidator.parse(orchestrator);
        } catch (WorkflowDefinitionException exception) {
            throw unprocessable(
                    Map.of("code", "invalid_workflow", "errors", exception.getErrors()));
        }
        WorkflowState workflowState = new WorkflowState();
        CreatedSession created =
                sessionCommandRepository.insertSession(
                        agent.id(),
                        agent.modelName(),
                        request.inputText(),
                        spec,
                        workflowState,
                        configurationRepository.bindingSnapshot(agent),
                        stateCodec.emptyEnvelope(cutoverService.currentMode()));
        LockedSession locked =
                sessionCommandRepository.lockSession(created.sessionId()).orElseThrow();
        RuntimeCheckpoint checkpoint =
                sessionCommandRepository.checkpoint(
                        locked, created.runId(), request.inputText(), null);
        afterCommit(() -> executionCoordinator.submit(checkpoint));
        return sessionQueryRepository.findById(created.sessionId()).orElseThrow();
    }

    /** 处理 retrySession 对应的业务逻辑。 */
    @Transactional
    public AgentSessionView retrySession(String sessionId) {
        LockedSession session =
                sessionCommandRepository
                        .lockSession(sessionId)
                        .orElseThrow(
                                () ->
                                        new ResourceNotFoundException(
                                                ErrorMessages.AGENT_SESSION_NOT_FOUND));
        if (!RecordStatus.FAILED.equals(session.status())) {
            throw conflict(ErrorMessages.ONLY_A_FAILED_SESSION_CAN_BE_RETRIED);
        }
        requireCheckpoint(session);
        AgentDefinition agent =
                configurationRepository.findPinnedAgent(
                        session.agentId(), session.bindingSnapshotJson());
        WorkflowGuard guard = workflowGuard(session);
        if (guard.canFinish()) {
            throw conflict(ErrorMessages.WORKFLOW_IS_ALREADY_AT_A_TERMINAL_STAGE);
        }
        String prompt = continuationPrompt(guard);
        String runId =
                sessionCommandRepository.startRecoveryRun(session, agent.modelName(), prompt);
        RuntimeCheckpoint checkpoint =
                sessionCommandRepository.checkpoint(session, runId, prompt, null);
        afterCommit(() -> executionCoordinator.submit(checkpoint));
        return sessionQueryRepository.findById(sessionId).orElseThrow();
    }

    /** 处理 respond 对应的业务逻辑。 */
    @Transactional
    public AgentSessionView respond(
            String sessionId, String interactionId, HumanInteractionResponse body) {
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
            throw conflict(ErrorMessages.INTERACTION_HAS_ALREADY_BEEN_HANDLED);
        }
        if (!body.response().isObject()) {
            throw unprocessable(ErrorMessages.RESPONSE_MUST_BE_AN_OBJECT);
        }
        requireCheckpoint(session);
        AgentDefinition agent =
                configurationRepository.findPinnedAgent(
                        session.agentId(), session.bindingSnapshotJson());
        WorkflowGuard guard = workflowGuard(session);
        ObjectNode response;
        try {
            response =
                    humanInteractionContracts.normalizeResponse(
                            interaction.requestJson(), (ObjectNode) body.response());
        } catch (HumanInteractionContractException exception) {
            throw unprocessable(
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
        ResumeRun resume =
                sessionCommandRepository.consumeInteraction(
                        session, interaction, agent.modelName(), response, updatedWorkflowState);
        RuntimeCheckpoint checkpoint =
                new RuntimeCheckpoint(
                        session.id(),
                        resume.runId(),
                        session.agentId(),
                        response.toString(),
                        session.stateJson(),
                        session.workflowSpecJson(),
                        updatedWorkflowState,
                        session.bindingSnapshotJson(),
                        resume.externalResult());
        afterCommit(() -> executionCoordinator.submit(checkpoint));
        return sessionQueryRepository.findById(sessionId).orElseThrow();
    }

    /** 创建业务对象并返回处理结果。 */
    public RunView createRun(RunCreateRequest request) {
        AgentDefinition agent = currentAgent(request.agentId());
        String runId =
                sessionCommandRepository.insertDebugRun(
                        agent.id(), request.inputText(), agent.modelName());
        try {
            String output = runtime.executeDebug(agent, runId, request.inputText());
            journalService.finishDebugRun(runId, RecordStatus.SUCCEEDED, output, null);
        } catch (RuntimeException exception) {
            journalService.finishDebugRun(runId, RecordStatus.FAILED, null, exception.getMessage());
        }
        return runQueryRepository.findById(runId).orElseThrow();
    }

    /** 处理 currentAgent 对应的业务逻辑。 */
    private AgentDefinition currentAgent(String agentId) {
        return configurationRepository
                .findCurrentAgent(agentId)
                .orElseThrow(() -> new ResourceNotFoundException(ErrorMessages.AGENT_NOT_FOUND));
    }

    /** 检查业务前置条件，不满足时抛出统一异常。 */
    private void requireCheckpoint(LockedSession session) {
        if (session.stateJson() == null
                || session.workflowSpecJson() == null
                || session.workflowStateJson() == null) {
            throw conflict(ErrorMessages.AGENT_CHECKPOINT_IS_UNAVAILABLE);
        }
        try {
            stateCodec.requireJavaEnvelope(session.stateJson());
        } catch (IllegalStateException exception) {
            throw conflict(exception.getMessage());
        }
    }

    /** 处理 workflowGuard 对应的业务逻辑。 */
    private WorkflowGuard workflowGuard(LockedSession session) {
        try {
            WorkflowManifestValidator.WorkflowSpec spec =
                    objectMapper.treeToValue(
                            session.workflowSpecJson(),
                            WorkflowManifestValidator.WorkflowSpec.class);
            WorkflowState state =
                    objectMapper.treeToValue(session.workflowStateJson(), WorkflowState.class);
            return new WorkflowGuard(spec, state);
        } catch (Exception exception) {
            throw conflict(ErrorMessages.WORKFLOW_CHECKPOINT_IS_INVALID);
        }
    }

    /** 处理 continuationPrompt 对应的业务逻辑。 */
    private String continuationPrompt(WorkflowGuard guard) {
        Map<String, Object> details = new LinkedHashMap<>();
        details.put("current_stage", guard.state().getCurrentStage());
        details.put("allowed_next", guard.allowedNext());
        return "Continue the persisted orchestrator workflow without repeating the progress report."
                   + " "
                + objectMapper.valueToTree(details);
    }

    /** 处理 afterCommit 对应的业务逻辑。 */
    private void afterCommit(Runnable runnable) {
        if (!TransactionSynchronizationManager.isSynchronizationActive()) {
            runnable.run();
            return;
        }
        TransactionSynchronizationManager.registerSynchronization(
                new TransactionSynchronization() {
                    /** 处理 afterCommit 对应的业务逻辑。 */
                    @Override
                    public void afterCommit() {
                        runnable.run();
                    }
                });
    }

    /** 处理 conflict 对应的业务逻辑。 */
    private ApiRequestException conflict(Object detail) {
        return new ApiRequestException(HttpStatus.CONFLICT, detail);
    }

    /** 处理 unprocessable 对应的业务逻辑。 */
    private ApiRequestException unprocessable(Object detail) {
        return new ApiRequestException(HttpStatus.UNPROCESSABLE_ENTITY, detail);
    }
}
