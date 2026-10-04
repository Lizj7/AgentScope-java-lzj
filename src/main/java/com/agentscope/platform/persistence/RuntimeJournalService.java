package com.agentscope.platform.persistence;

import com.agentscope.platform.runtime.RuntimeModels.PendingInteraction;
import com.agentscope.platform.runtime.RuntimeModels.PlatformEvent;
import com.agentscope.platform.runtime.RuntimeModels.RuntimeCheckpoint;
import com.agentscope.platform.runtime.RuntimeModels.RuntimeResult;
import com.fasterxml.jackson.databind.JsonNode;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

@Service
public class RuntimeJournalService {

    private static final Logger LOGGER = LoggerFactory.getLogger(RuntimeJournalService.class);

    private final NamedParameterJdbcTemplate jdbcTemplate;

    private final JsonColumnMapper jsonColumnMapper;

    private final SessionCommandRepository sessionRepository;

    public RuntimeJournalService(
            NamedParameterJdbcTemplate jdbcTemplate,
            JsonColumnMapper jsonColumnMapper,
            SessionCommandRepository sessionRepository) {
        this.jdbcTemplate = jdbcTemplate;
        this.jsonColumnMapper = jsonColumnMapper;
        this.sessionRepository = sessionRepository;
    }

    @Transactional
    public boolean claimExecution(RuntimeCheckpoint checkpoint) {
        int updated = jdbcTemplate.update(
                """
                UPDATE jng_agent_run run
                SET status = 'running', updated_at = CURRENT_TIMESTAMP
                WHERE run.id = :runId
                  AND run.session_id = :sessionId
                  AND run.status = 'queued'
                  AND EXISTS (
                      SELECT 1
                      FROM jng_agent_session session
                      WHERE session.id = :sessionId AND session.status = 'running'
                  )
                """,
                Map.of("runId", checkpoint.runId(), "sessionId", checkpoint.sessionId()));
        return updated == 1;
    }

    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public boolean heartbeat(RuntimeCheckpoint checkpoint) {
        lockSession(checkpoint.sessionId());
        int runUpdated = jdbcTemplate.update(
                """
                UPDATE jng_agent_run
                SET updated_at = CURRENT_TIMESTAMP
                WHERE id = :runId AND session_id = :sessionId AND status = 'running'
                """,
                Map.of("runId", checkpoint.runId(), "sessionId", checkpoint.sessionId()));
        if (runUpdated != 1) {
            return false;
        }
        int sessionUpdated = jdbcTemplate.update(
                """
                UPDATE jng_agent_session
                SET updated_at = CURRENT_TIMESTAMP
                WHERE id = :sessionId AND status = 'running'
                """,
                Map.of("sessionId", checkpoint.sessionId()));
        return sessionUpdated == 1;
    }

    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public void persistStageUpdate(
            String sessionId,
            String runId,
            String currentStage,
            JsonNode stateJson,
            JsonNode workflowStateJson) {
        lockSession(sessionId);
        requireCurrentExecution(sessionId, runId);
        jdbcTemplate.update(
                """
                UPDATE jng_agent_session
                SET current_stage = :currentStage, state_json = :stateJson,
                    workflow_state_json = :workflowState, updated_at = CURRENT_TIMESTAMP
                WHERE id = :id
                """,
                stateParameters(sessionId, currentStage, stateJson, workflowStateJson));
    }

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
        jdbcTemplate.update(
                """
                INSERT INTO jng_agent_stage_result (
                    id, session_id, run_id, sequence_no, stage_code, stage_name,
                    status, summary, content_markdown, data_json
                ) VALUES (
                    :id, :sessionId, :runId, :sequence, :stageCode, :stageName,
                    :status, :summary, :markdown, :data
                )
                """,
                new MapSqlParameterSource()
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
        jdbcTemplate.update(
                """
                UPDATE jng_agent_session
                SET current_stage = :currentStage, state_json = :stateJson,
                    workflow_state_json = :workflowState, updated_at = CURRENT_TIMESTAMP
                WHERE id = :id
                """,
                stateParameters(sessionId, stageCode, stateJson, workflowStateJson));
    }

    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public void persistEvents(String sessionId, String runId, List<PlatformEvent> events) {
        lockSession(sessionId);
        requireCurrentExecution(sessionId, runId);
        appendEvents(runId, events);
    }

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
        jdbcTemplate.update(
                """
                UPDATE jng_agent_run
                SET status = :status, output_text = :output, error_message = :error,
                    finished_at = :finishedAt, updated_at = CURRENT_TIMESTAMP
                WHERE id = :id AND status = 'running'
                """,
                new MapSqlParameterSource()
                        .addValue("id", checkpoint.runId())
                        .addValue("status", runStatus)
                        .addValue("output", result.outputText())
                        .addValue("error", result.errorMessage())
                        .addValue("finishedAt", now));
        if (checkpoint.externalResult() != null && "failed".equals(runStatus)) {
            restoreHumanCheckpoint(checkpoint);
            return;
        }
        boolean terminal = List.of("succeeded", "failed").contains(runStatus);
        jdbcTemplate.update(
                """
                UPDATE jng_agent_session
                SET status = :status, current_stage = :currentStage, output_text = :output,
                    state_json = :stateJson, workflow_state_json = :workflowState,
                    finished_at = :finishedAt, updated_at = CURRENT_TIMESTAMP
                WHERE id = :id
                """,
                new MapSqlParameterSource()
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
                    "assistant",
                    result.outputText(),
                    Map.of("run_id", checkpoint.runId()));
        }
        if (result.pendingInteraction() != null) {
            insertInteraction(checkpoint, result.pendingInteraction());
        }
    }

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
                List.of(new PlatformEvent(
                        "RUN_ERROR",
                        Map.of("message", safeError(errorMessage)))));
        jdbcTemplate.update(
                """
                UPDATE jng_agent_run
                SET status = 'failed', error_message = :error,
                    finished_at = :finishedAt, updated_at = CURRENT_TIMESTAMP
                WHERE id = :id AND status = 'running'
                """,
                new MapSqlParameterSource()
                        .addValue("id", checkpoint.runId())
                        .addValue("error", safeError(errorMessage))
                        .addValue("finishedAt", now));
        if (checkpoint.externalResult() != null) {
            restoreHumanCheckpoint(checkpoint);
        } else {
            jdbcTemplate.update(
                    """
                    UPDATE jng_agent_session
                    SET status = 'failed', finished_at = :finishedAt,
                        updated_at = CURRENT_TIMESTAMP
                    WHERE id = :id
                    """,
                    new MapSqlParameterSource()
                            .addValue("id", checkpoint.sessionId())
                            .addValue("finishedAt", now));
        }
    }

    @Transactional
    public void finishDebugRun(String runId, String status, String output, String error) {
        jdbcTemplate.update(
                """
                UPDATE jng_agent_run
                SET status = :status, output_text = :output, error_message = :error,
                    finished_at = :finishedAt, updated_at = CURRENT_TIMESTAMP
                WHERE id = :id
                """,
                new MapSqlParameterSource()
                        .addValue("id", runId)
                        .addValue("status", status)
                        .addValue("output", output)
                        .addValue("error", error)
                        .addValue("finishedAt", LocalDateTime.now(ZoneOffset.UTC)));
    }

    private void appendEvents(String runId, List<PlatformEvent> events) {
        int sequence = sessionRepository.nextEventSequence(runId);
        for (PlatformEvent event : events) {
            jdbcTemplate.update(
                    """
                    INSERT INTO jng_agent_run_event (
                        id, run_id, sequence_no, event_type, payload_json
                    ) VALUES (
                        :id, :runId, :sequence, :eventType, :payload
                    )
                    """,
                    new MapSqlParameterSource()
                            .addValue("id", UUID.randomUUID().toString())
                            .addValue("runId", runId)
                            .addValue("sequence", sequence++)
                            .addValue("eventType", event.type())
                            .addValue("payload", jsonColumnMapper.toJson(event.payload())));
        }
    }

    private void insertInteraction(RuntimeCheckpoint checkpoint, PendingInteraction pending) {
        jdbcTemplate.update(
                """
                INSERT INTO jng_human_interaction (
                    id, session_id, run_id, reply_id, tool_call_id,
                    tool_name, status, request_json
                ) VALUES (
                    :id, :sessionId, :runId, :replyId, :toolCallId,
                    :toolName, 'pending', :request
                )
                """,
                new MapSqlParameterSource()
                        .addValue("id", UUID.randomUUID().toString())
                        .addValue("sessionId", checkpoint.sessionId())
                        .addValue("runId", checkpoint.runId())
                        .addValue("replyId", pending.replyId())
                        .addValue("toolCallId", pending.toolCallId())
                        .addValue("toolName", pending.toolName())
                        .addValue("request", jsonColumnMapper.toJson(pending.request())));
    }

    private void restoreHumanCheckpoint(RuntimeCheckpoint checkpoint) {
        jdbcTemplate.update(
                """
                UPDATE jng_agent_session
                SET status = 'waiting_human', state_json = :stateJson,
                    workflow_state_json = :workflowState, finished_at = NULL,
                    updated_at = CURRENT_TIMESTAMP
                WHERE id = :id
                """,
                new MapSqlParameterSource()
                        .addValue("id", checkpoint.sessionId())
                        .addValue("stateJson", checkpoint.externalResult().checkpointState().toString())
                        .addValue(
                                "workflowState",
                                checkpoint.externalResult().checkpointWorkflowState().toString()));
        jdbcTemplate.update(
                """
                UPDATE jng_agent_session
                SET current_stage = :currentStage
                WHERE id = :id
                """,
                new MapSqlParameterSource()
                        .addValue("id", checkpoint.sessionId())
                        .addValue(
                                "currentStage",
                                checkpoint.externalResult().checkpointCurrentStage()));
        jdbcTemplate.update(
                """
                UPDATE jng_human_interaction
                SET status = 'pending', response_json = NULL, responded_at = NULL
                WHERE id = :id
                """,
                Map.of("id", checkpoint.externalResult().interactionId()));
    }

    private MapSqlParameterSource stateParameters(
            String sessionId,
            String currentStage,
            JsonNode stateJson,
            JsonNode workflowStateJson) {
        return new MapSqlParameterSource()
                .addValue("id", sessionId)
                .addValue("currentStage", currentStage)
                .addValue("stateJson", stateJson.toString())
                .addValue("workflowState", workflowStateJson.toString());
    }

    private void lockSession(String sessionId) {
        jdbcTemplate.queryForList(
                "SELECT id FROM jng_agent_session WHERE id = :id FOR UPDATE",
                Map.of("id", sessionId));
    }

    private void requireCurrentExecution(String sessionId, String runId) {
        if (!isCurrentExecution(sessionId, runId)) {
            throw new StaleRuntimeExecutionException(
                    "Runtime execution is no longer current for session " + sessionId);
        }
    }

    private boolean isCurrentExecution(String sessionId, String runId) {
        Integer count = jdbcTemplate.queryForObject(
                """
                SELECT COUNT(*)
                FROM jng_agent_run run
                JOIN jng_agent_session session ON session.id = run.session_id
                WHERE run.id = :runId
                  AND run.session_id = :sessionId
                  AND run.status = 'running'
                  AND session.status = 'running'
                """,
                Map.of("runId", runId, "sessionId", sessionId),
                Integer.class);
        return count != null && count == 1;
    }

    private String safeError(String value) {
        if (value == null || value.isBlank()) {
            return "Agent runtime failed";
        }
        return value.length() > 8000 ? value.substring(0, 8000) : value;
    }
}
