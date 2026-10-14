package com.agentscope.platform.service;

import com.agentscope.platform.common.constant.ErrorMessages;
import com.agentscope.platform.common.constant.MessageRoles;
import com.agentscope.platform.common.constant.RecordStatus;
import com.agentscope.platform.common.constant.RuntimeLimits;
import com.agentscope.platform.common.exception.StaleRuntimeExecutionException;
import com.agentscope.platform.persistence.mapper.JngAgentRunEventMapper;
import com.agentscope.platform.persistence.mapper.JngAgentRunMapper;
import com.agentscope.platform.persistence.mapper.JngAgentSessionMapper;
import com.agentscope.platform.persistence.mapper.JngAgentStageResultMapper;
import com.agentscope.platform.persistence.mapper.JngHumanInteractionMapper;
import com.agentscope.platform.persistence.repository.SessionCommandRepository;
import com.agentscope.platform.persistence.support.JsonColumnMapper;
import com.agentscope.platform.persistence.support.QueryParameters;
import com.agentscope.platform.runtime.RuntimeModels.PendingInteraction;
import com.agentscope.platform.runtime.RuntimeModels.PlatformEvent;
import com.agentscope.platform.runtime.RuntimeModels.RuntimeCheckpoint;
import com.agentscope.platform.runtime.RuntimeModels.RuntimeResult;
import com.fasterxml.jackson.databind.JsonNode;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/** RuntimeJournalService 业务服务，负责业务校验与流程协调。 */
@Service
@lombok.RequiredArgsConstructor
public class RuntimeJournalService {

    private static final Logger LOGGER = LoggerFactory.getLogger(RuntimeJournalService.class);

    private final JngAgentRunMapper jngAgentRunMapper;

    private final JngAgentSessionMapper jngAgentSessionMapper;

    private final JngAgentStageResultMapper jngAgentStageResultMapper;

    private final JngAgentRunEventMapper jngAgentRunEventMapper;

    private final JngHumanInteractionMapper jngHumanInteractionMapper;

    private final JsonColumnMapper jsonColumnMapper;

    private final SessionCommandRepository sessionRepository;

    /** 处理 claimExecution 对应的业务逻辑。 */
    @Transactional
    public boolean claimExecution(RuntimeCheckpoint checkpoint) {
        int updated =
                jngAgentRunMapper.claimExecution(
                        Map.of("runId", checkpoint.runId(), "sessionId", checkpoint.sessionId()));
        return updated == 1;
    }

    /** 处理 heartbeat 对应的业务逻辑。 */
    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public boolean heartbeat(RuntimeCheckpoint checkpoint) {
        lockSession(checkpoint.sessionId());
        int runUpdated =
                jngAgentRunMapper.renewRunLease(
                        Map.of("runId", checkpoint.runId(), "sessionId", checkpoint.sessionId()));
        if (runUpdated != 1) {
            return false;
        }
        int sessionUpdated =
                jngAgentSessionMapper.renewSessionLease(
                        Map.of("sessionId", checkpoint.sessionId()));
        return sessionUpdated == 1;
    }

    /** 持久化运行过程数据，保证恢复所需记录完整。 */
    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public void persistStageUpdate(
            String sessionId,
            String runId,
            String currentStage,
            JsonNode stateJson,
            JsonNode workflowStateJson) {
        lockSession(sessionId);
        requireCurrentExecution(sessionId, runId);
        jngAgentSessionMapper.updateStage(
                stateParameters(sessionId, currentStage, stateJson, workflowStateJson));
    }

    /** 持久化运行过程数据，保证恢复所需记录完整。 */
    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public void persistStageResult(
            String sessionId,
            String runId,
            String stageCode,
            String stageName,
            String status,
            String summary,
            String markdown,
            Object data,
            JsonNode stateJson,
            JsonNode workflowStateJson) {
        lockSession(sessionId);
        requireCurrentExecution(sessionId, runId);
        int sequence = sessionRepository.nextStageSequence(sessionId);
        jngAgentStageResultMapper.insertStageResult(
                new QueryParameters()
                        .addValue("id", UUID.randomUUID().toString())
                        .addValue("sessionId", sessionId)
                        .addValue("runId", runId)
                        .addValue("sequence", sequence)
                        .addValue("stageCode", stageCode)
                        .addValue("stageName", stageName)
                        .addValue("status", status)
                        .addValue("summary", summary)
                        .addValue("markdown", markdown)
                        .addValue("data", jsonColumnMapper.toJson(data)));
        jngAgentSessionMapper.markInteractionApplied(
                stateParameters(sessionId, stageCode, stateJson, workflowStateJson));
    }

    /** 持久化运行过程数据，保证恢复所需记录完整。 */
    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public void persistEvents(String sessionId, String runId, List<PlatformEvent> events) {
        lockSession(sessionId);
        requireCurrentExecution(sessionId, runId);
        appendEvents(runId, events);
    }

    /** 处理 finish 对应的业务逻辑。 */
    @Transactional
    public void finish(RuntimeCheckpoint checkpoint, RuntimeResult result) {
        lockSession(checkpoint.sessionId());
        if (!isCurrentExecution(checkpoint.sessionId(), checkpoint.runId())) {
            LOGGER.warn(
                    "Ignoring stale runtime completion for session {} and run {}",
                    checkpoint.sessionId(),
                    checkpoint.runId());
            return;
        }
        appendEvents(checkpoint.runId(), result.events());
        LocalDateTime now = LocalDateTime.now(ZoneOffset.UTC);
        String runStatus = result.status();
        jngAgentRunMapper.finishRun(
                new QueryParameters()
                        .addValue("id", checkpoint.runId())
                        .addValue("status", runStatus)
                        .addValue("output", result.outputText())
                        .addValue("error", result.errorMessage())
                        .addValue("finishedAt", now));
        if (checkpoint.externalResult() != null && RecordStatus.FAILED.equals(runStatus)) {
            restoreHumanCheckpoint(checkpoint);
            return;
        }
        boolean terminal = List.of(RecordStatus.SUCCEEDED, RecordStatus.FAILED).contains(runStatus);
        jngAgentSessionMapper.finishSession(
                new QueryParameters()
                        .addValue("id", checkpoint.sessionId())
                        .addValue("status", runStatus)
                        .addValue("currentStage", result.currentStage())
                        .addValue("output", result.outputText())
                        .addValue("stateJson", result.stateJson().toString())
                        .addValue("workflowState", result.workflowStateJson().toString())
                        .addValue("finishedAt", terminal ? now : null));
        if (result.outputText() != null && !result.outputText().isBlank()) {
            int sequence = sessionRepository.nextMessageSequence(checkpoint.sessionId());
            sessionRepository.insertMessage(
                    checkpoint.sessionId(),
                    sequence,
                    MessageRoles.ASSISTANT,
                    result.outputText(),
                    Map.of("run_id", checkpoint.runId()));
        }
        if (result.pendingInteraction() != null) {
            insertInteraction(checkpoint, result.pendingInteraction());
        }
    }

    /** 处理 fail 对应的业务逻辑。 */
    @Transactional
    public void fail(RuntimeCheckpoint checkpoint, String errorMessage) {
        lockSession(checkpoint.sessionId());
        if (!isCurrentExecution(checkpoint.sessionId(), checkpoint.runId())) {
            LOGGER.warn(
                    "Ignoring stale runtime failure for session {} and run {}",
                    checkpoint.sessionId(),
                    checkpoint.runId());
            return;
        }
        LocalDateTime now = LocalDateTime.now(ZoneOffset.UTC);
        appendEvents(
                checkpoint.runId(),
                List.of(
                        new PlatformEvent(
                                "RUN_ERROR", Map.of("message", safeError(errorMessage)))));
        jngAgentRunMapper.failRun(
                new QueryParameters()
                        .addValue("id", checkpoint.runId())
                        .addValue("error", safeError(errorMessage))
                        .addValue("finishedAt", now));
        if (checkpoint.externalResult() != null) {
            restoreHumanCheckpoint(checkpoint);
        } else {
            jngAgentSessionMapper.failSession(
                    new QueryParameters()
                            .addValue("id", checkpoint.sessionId())
                            .addValue("finishedAt", now));
        }
    }

    /** 处理 finishDebugRun 对应的业务逻辑。 */
    @Transactional
    public void finishDebugRun(String runId, String status, String output, String error) {
        jngAgentRunMapper.finishDebugRun(
                new QueryParameters()
                        .addValue("id", runId)
                        .addValue("status", status)
                        .addValue("output", output)
                        .addValue("error", error)
                        .addValue("finishedAt", LocalDateTime.now(ZoneOffset.UTC)));
    }

    /** 处理 appendEvents 对应的业务逻辑。 */
    private void appendEvents(String runId, List<PlatformEvent> events) {
        int sequence = sessionRepository.nextEventSequence(runId);
        for (PlatformEvent event : events) {
            jngAgentRunEventMapper.insertEvent(
                    new QueryParameters()
                            .addValue("id", UUID.randomUUID().toString())
                            .addValue("runId", runId)
                            .addValue("sequence", sequence++)
                            .addValue("eventType", event.type())
                            .addValue("payload", jsonColumnMapper.toJson(event.payload())));
        }
    }

    /** 写入业务记录并保留历史数据。 */
    private void insertInteraction(RuntimeCheckpoint checkpoint, PendingInteraction pending) {
        jngHumanInteractionMapper.insertInteraction(
                new QueryParameters()
                        .addValue("id", UUID.randomUUID().toString())
                        .addValue("sessionId", checkpoint.sessionId())
                        .addValue("runId", checkpoint.runId())
                        .addValue("replyId", pending.replyId())
                        .addValue("toolCallId", pending.toolCallId())
                        .addValue("toolName", pending.toolName())
                        .addValue("request", jsonColumnMapper.toJson(pending.request())));
    }

    /** 处理 restoreHumanCheckpoint 对应的业务逻辑。 */
    private void restoreHumanCheckpoint(RuntimeCheckpoint checkpoint) {
        jngAgentSessionMapper.saveHumanState(
                new QueryParameters()
                        .addValue("id", checkpoint.sessionId())
                        .addValue(
                                "stateJson",
                                checkpoint.externalResult().checkpointState().toString())
                        .addValue(
                                "workflowState",
                                checkpoint.externalResult().checkpointWorkflowState().toString()));
        jngAgentSessionMapper.saveHumanSession(
                new QueryParameters()
                        .addValue("id", checkpoint.sessionId())
                        .addValue(
                                "currentStage",
                                checkpoint.externalResult().checkpointCurrentStage()));
        jngHumanInteractionMapper.suspendRun(
                Map.of("id", checkpoint.externalResult().interactionId()));
    }

    /** 处理 stateParameters 对应的业务逻辑。 */
    private QueryParameters stateParameters(
            String sessionId, String currentStage, JsonNode stateJson, JsonNode workflowStateJson) {
        return new QueryParameters()
                .addValue("id", sessionId)
                .addValue("currentStage", currentStage)
                .addValue("stateJson", stateJson.toString())
                .addValue("workflowState", workflowStateJson.toString());
    }

    /** 锁定目标记录，保证后续变更的一致性。 */
    private void lockSession(String sessionId) {
        jngAgentSessionMapper.lockSessionId(Map.of("id", sessionId));
    }

    /** 检查业务前置条件，不满足时抛出统一异常。 */
    private void requireCurrentExecution(String sessionId, String runId) {
        if (!isCurrentExecution(sessionId, runId)) {
            throw new StaleRuntimeExecutionException(
                    ErrorMessages.RUNTIME_EXECUTION_IS_NO_LONGER_CURRENT_FOR_SESSION + sessionId);
        }
    }

    /** 判断当前对象是否满足指定业务条件。 */
    private boolean isCurrentExecution(String sessionId, String runId) {
        Integer count =
                jngAgentRunMapper.countCurrentExecution(
                        Map.of("runId", runId, "sessionId", sessionId));
        return count != null && count == 1;
    }

    /** 处理 safeError 对应的业务逻辑。 */
    private String safeError(String value) {
        if (value == null || value.isBlank()) {
            return "Agent runtime failed";
        }
        return value.length() > RuntimeLimits.MAX_ERROR_CHARACTERS
                ? value.substring(0, RuntimeLimits.MAX_ERROR_CHARACTERS)
                : value;
    }
}
