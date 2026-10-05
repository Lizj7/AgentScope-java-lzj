package com.agentscope.platform.application;

import com.agentscope.platform.api.ApiRequestException;
import com.agentscope.platform.api.ResourceNotFoundException;
import com.agentscope.platform.api.dto.RunView;
import com.agentscope.platform.api.dto.RuntimeRequests.HumanInteractionResponse;
import com.agentscope.platform.api.dto.RuntimeRequests.RunCreateRequest;
import com.agentscope.platform.api.dto.RuntimeRequests.SessionCreateRequest;
import com.agentscope.platform.api.dto.SessionViews.AgentSessionView;
import com.agentscope.platform.persistence.RunQueryRepository;
import com.agentscope.platform.persistence.RuntimeConfigurationRepository;
import com.agentscope.platform.persistence.RuntimeJournalService;
import com.agentscope.platform.persistence.SessionCommandRepository;
import com.agentscope.platform.persistence.SessionCommandRepository.CreatedSession;
import com.agentscope.platform.persistence.SessionCommandRepository.LockedInteraction;
import com.agentscope.platform.persistence.SessionCommandRepository.LockedSession;
import com.agentscope.platform.persistence.SessionCommandRepository.ResumeRun;
import com.agentscope.platform.persistence.SessionQueryRepository;
import com.agentscope.platform.runtime.RuntimeModels.AgentDefinition;
import com.agentscope.platform.runtime.RuntimeModels.RuntimeCheckpoint;
import com.agentscope.platform.runtime.AgentScopeRuntime;
import com.agentscope.platform.runtime.HumanInteractionContractException;
import com.agentscope.platform.runtime.HumanInteractionContractService;
import com.agentscope.platform.runtime.RuntimeStateCodec;
import com.agentscope.platform.runtime.SessionExecutionCoordinator;
import com.agentscope.platform.workflow.WorkflowDefinitionException;
import com.agentscope.platform.workflow.WorkflowGuard;
import com.agentscope.platform.workflow.WorkflowManifestValidator;
import com.agentscope.platform.workflow.WorkflowState;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ObjectNode;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;

@Service
public class RuntimeCommandService {

    private final RuntimeConfigurationRepository configurationRepository;

    private final CutoverService cutoverService;

    private final ModelCatalogService modelCatalog;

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

    public RuntimeCommandService(
            CutoverService cutoverService,
            RuntimeConfigurationRepository configurationRepository,
            SessionCommandRepository sessionCommandRepository,
            SessionQueryRepository sessionQueryRepository,
            RunQueryRepository runQueryRepository,
            RuntimeJournalService journalService,
            WorkflowManifestValidator workflowValidator,
            RuntimeStateCodec stateCodec,
            SessionExecutionCoordinator executionCoordinator,
            AgentScopeRuntime runtime,
            HumanInteractionContractService humanInteractionContracts,
            ObjectMapper objectMapper,
            ModelCatalogService modelCatalog) {
        this.cutoverService = cutoverService;
        this.modelCatalog = modelCatalog;
        this.configurationRepository = configurationRepository;
        this.sessionCommandRepository = sessionCommandRepository;
        this.sessionQueryRepository = sessionQueryRepository;
        this.runQueryRepository = runQueryRepository;
        this.journalService = journalService;
        this.workflowValidator = workflowValidator;
        this.stateCodec = stateCodec;
        this.executionCoordinator = executionCoordinator;
        this.runtime = runtime;
        this.humanInteractionContracts = humanInteractionContracts;
        this.objectMapper = objectMapper;
    }

    @Transactional
    public AgentSessionView createSession(SessionCreateRequest request) {
        cutoverService.requireSessionCreationAllowed();
        AgentDefinition agent = modelCatalog.forTask(currentAgent(request.agentId()), request.modelName());
        String orchestrator = agent.skills().stream()
                .filter(skill -> "orchestrator".equals(skill.role()))
                .findFirst()
                .orElseThrow(() -> unprocessable(
                        "SKILL-driven session requires exactly one orchestrator SKILL"))
                .markdown();
        WorkflowManifestValidator.WorkflowSpec spec;
        try {
            spec = workflowValidator.parse(orchestrator);
        } catch (WorkflowDefinitionException exception) {
            throw unprocessable(Map.of(
                    "code", "invalid_workflow",
                    "errors", exception.getErrors()));
        }
        WorkflowState workflowState = new WorkflowState();
        CreatedSession created = sessionCommandRepository.insertSession(
                agent.id(),
                agent.modelName(),
                request.inputText(),
                spec,
                workflowState,
                configurationRepository.bindingSnapshot(agent),
                stateCodec.emptyEnvelope(cutoverService.currentMode()));
        LockedSession locked = sessionCommandRepository.lockSession(created.sessionId()).orElseThrow();
        RuntimeCheckpoint checkpoint = sessionCommandRepository.checkpoint(
                locked, created.runId(), request.inputText(), null);
        afterCommit(() -> executionCoordinator.submit(checkpoint));
        return sessionQueryRepository.findById(created.sessionId()).orElseThrow();
    }

    @Transactional
    public AgentSessionView retrySession(String sessionId) {
        LockedSession session = sessionCommandRepository.lockSession(sessionId)
                .orElseThrow(() -> new ResourceNotFoundException("Agent session not found"));
        if (!"failed".equals(session.status())) {
            throw conflict("Only a failed session can be retried");
        }
        requireCheckpoint(session);
        AgentDefinition agent = configurationRepository.findPinnedAgent(
                session.agentId(), session.bindingSnapshotJson());
        WorkflowGuard guard = workflowGuard(session);
        if (guard.canFinish()) {
            throw conflict("Workflow is already at a terminal stage");
        }
        String prompt = continuationPrompt(guard);
        String runId = sessionCommandRepository.startRecoveryRun(session, agent.modelName(), prompt);
        RuntimeCheckpoint checkpoint = sessionCommandRepository.checkpoint(session, runId, prompt, null);
        afterCommit(() -> executionCoordinator.submit(checkpoint));
        return sessionQueryRepository.findById(sessionId).orElseThrow();
    }

    @Transactional
    public AgentSessionView respond(
            String sessionId,
            String interactionId,
            HumanInteractionResponse body) {
        LockedSession session = sessionCommandRepository.lockSession(sessionId)
                .orElseThrow(() -> new ResourceNotFoundException("Pending interaction not found"));
        LockedInteraction interaction = sessionCommandRepository.lockInteraction(interactionId)
                .filter(value -> sessionId.equals(value.sessionId()))
                .orElseThrow(() -> new ResourceNotFoundException("Pending interaction not found"));
        if (!"pending".equals(interaction.status()) || !"waiting_human".equals(session.status())) {
            throw conflict("Interaction has already been handled");
        }
        if (!body.response().isObject()) {
            throw unprocessable("response must be an object");
        }
        requireCheckpoint(session);
        AgentDefinition agent = configurationRepository.findPinnedAgent(
                session.agentId(), session.bindingSnapshotJson());
        WorkflowGuard guard = workflowGuard(session);
        ObjectNode response;
        try {
            response = humanInteractionContracts.normalizeResponse(
                    interaction.requestJson(),
                    (ObjectNode) body.response());
        } catch (HumanInteractionContractException exception) {
            throw unprocessable(Map.of(
                    "code", "invalid_human_interaction_response",
                    "message", exception.getMessage()));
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
        ResumeRun resume = sessionCommandRepository.consumeInteraction(
                session,
                interaction,
                agent.modelName(),
                response,
                updatedWorkflowState);
        RuntimeCheckpoint checkpoint = new RuntimeCheckpoint(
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

    public RunView createRun(RunCreateRequest request) {
        AgentDefinition agent = currentAgent(request.agentId());
        String runId = sessionCommandRepository.insertDebugRun(
                agent.id(), request.inputText(), agent.modelName());
        try {
            String output = runtime.executeDebug(agent, runId, request.inputText());
            journalService.finishDebugRun(runId, "succeeded", output, null);
        } catch (RuntimeException exception) {
            journalService.finishDebugRun(runId, "failed", null, exception.getMessage());
        }
        return runQueryRepository.findById(runId).orElseThrow();
    }

    private AgentDefinition currentAgent(String agentId) {
        return configurationRepository.findCurrentAgent(agentId)
                .orElseThrow(() -> new ResourceNotFoundException("Agent not found"));
    }

    private void requireCheckpoint(LockedSession session) {
        if (session.stateJson() == null
                || session.workflowSpecJson() == null
                || session.workflowStateJson() == null) {
            throw conflict("Agent checkpoint is unavailable");
        }
        try {
            stateCodec.requireJavaEnvelope(session.stateJson());
        } catch (IllegalStateException exception) {
            throw conflict(exception.getMessage());
        }
    }

    private WorkflowGuard workflowGuard(LockedSession session) {
        try {
            WorkflowManifestValidator.WorkflowSpec spec = objectMapper.treeToValue(
                    session.workflowSpecJson(), WorkflowManifestValidator.WorkflowSpec.class);
            WorkflowState state = objectMapper.treeToValue(
                    session.workflowStateJson(), WorkflowState.class);
            return new WorkflowGuard(spec, state);
        } catch (Exception exception) {
            throw conflict("Workflow checkpoint is invalid");
        }
    }

    private String continuationPrompt(WorkflowGuard guard) {
        Map<String, Object> details = new LinkedHashMap<>();
        details.put("current_stage", guard.state().getCurrentStage());
        details.put("allowed_next", guard.allowedNext());
        return "Continue the persisted orchestrator workflow without repeating the progress report. "
                + objectMapper.valueToTree(details);
    }

    private void afterCommit(Runnable runnable) {
        if (!TransactionSynchronizationManager.isSynchronizationActive()) {
            runnable.run();
            return;
        }
        TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
            @Override
            public void afterCommit() {
                runnable.run();
            }
        });
    }

    private ApiRequestException conflict(Object detail) {
        return new ApiRequestException(HttpStatus.CONFLICT, detail);
    }

    private ApiRequestException unprocessable(Object detail) {
        return new ApiRequestException(HttpStatus.UNPROCESSABLE_ENTITY, detail);
    }
}
