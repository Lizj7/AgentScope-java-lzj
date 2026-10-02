package com.agentscope.platform.persistence;

import com.agentscope.platform.runtime.RuntimeModels.ExternalResult;
import com.agentscope.platform.runtime.RuntimeModels.RuntimeCheckpoint;
import com.fasterxml.jackson.databind.JsonNode;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.stereotype.Repository;

@Repository
public class SessionCommandRepository {

    private final NamedParameterJdbcTemplate jdbcTemplate;

    private final JsonColumnMapper jsonColumnMapper;

    public SessionCommandRepository(
            NamedParameterJdbcTemplate jdbcTemplate,
            JsonColumnMapper jsonColumnMapper) {
        this.jdbcTemplate = jdbcTemplate;
        this.jsonColumnMapper = jsonColumnMapper;
    }

    public CreatedSession insertSession(
            String agentId,
            String modelName,
            String inputText,
            Object workflowSpec,
            Object workflowState,
            Object bindingSnapshot,
            Object stateEnvelope) {
        String sessionId = UUID.randomUUID().toString();
        String runId = UUID.randomUUID().toString();
        LocalDateTime now = LocalDateTime.now(ZoneOffset.UTC);
        String title = inputText.strip().replaceAll("[\\r\\n]+", " ");
        if (title.length() > 120) {
            title = title.substring(0, 120);
        }
        String sessionSql = """
                INSERT INTO jng_agent_session (
                    id, agent_id, title, status, input_text, state_json,
                    workflow_spec_json, workflow_state_json, binding_snapshot_json, started_at
                ) VALUES (
                    :id, :agentId, :title, 'running', :inputText, :stateJson,
                    :workflowSpec, :workflowState, :bindingSnapshot, :startedAt
                )
                """;
        jdbcTemplate.update(sessionSql, new MapSqlParameterSource()
                .addValue("id", sessionId)
                .addValue("agentId", agentId)
                .addValue("title", title)
                .addValue("inputText", inputText)
                .addValue("stateJson", jsonColumnMapper.toJson(stateEnvelope))
                .addValue("workflowSpec", jsonColumnMapper.toJson(workflowSpec))
                .addValue("workflowState", jsonColumnMapper.toJson(workflowState))
                .addValue("bindingSnapshot", jsonColumnMapper.toJson(bindingSnapshot))
                .addValue("startedAt", now));
        insertMessage(sessionId, 1, "user", inputText, Map.of());
        insertRun(runId, sessionId, agentId, "workflow", "queued", inputText, modelName, now);
        return new CreatedSession(sessionId, runId);
    }

    public String insertDebugRun(String agentId, String inputText, String modelName) {
        String runId = UUID.randomUUID().toString();
        insertRun(
                runId,
                null,
                agentId,
                "debug",
                "running",
                inputText,
                modelName,
                LocalDateTime.now(ZoneOffset.UTC));
        return runId;
    }

    public Optional<LockedSession> lockSession(String sessionId) {
        String sql = """
                SELECT id, agent_id, status, current_stage, input_text, state_json,
                       workflow_spec_json, workflow_state_json, binding_snapshot_json
                FROM jng_agent_session
                WHERE id = :id
                FOR UPDATE
                """;
        return jdbcTemplate.query(sql, Map.of("id", sessionId), (resultSet, rowNumber) ->
                        new LockedSession(
                                resultSet.getString("id"),
                                resultSet.getString("agent_id"),
                                resultSet.getString("status"),
                                resultSet.getString("current_stage"),
                                resultSet.getString("input_text"),
                                nullableObject(resultSet.getObject("state_json")),
                                nullableObject(resultSet.getObject("workflow_spec_json")),
                                nullableObject(resultSet.getObject("workflow_state_json")),
                                jsonColumnMapper.arrayNode(
                                        resultSet.getObject("binding_snapshot_json"))))
                .stream()
                .findFirst();
    }

    public Optional<LockedInteraction> lockInteraction(String interactionId) {
        String sql = """
                SELECT id, session_id, run_id, reply_id, tool_call_id, tool_name,
                       status, request_json, response_json
                FROM jng_human_interaction
                WHERE id = :id
                FOR UPDATE
                """;
        return jdbcTemplate.query(sql, Map.of("id", interactionId), (resultSet, rowNumber) ->
                        new LockedInteraction(
                                resultSet.getString("id"),
                                resultSet.getString("session_id"),
                                resultSet.getString("run_id"),
                                resultSet.getString("reply_id"),
                                resultSet.getString("tool_call_id"),
                                resultSet.getString("tool_name"),
                                resultSet.getString("status"),
                                jsonColumnMapper.objectNode(resultSet.getObject("request_json"))))
                .stream()
                .findFirst();
    }

    public String startRecoveryRun(LockedSession session, String modelName, String inputText) {
        String runId = UUID.randomUUID().toString();
        LocalDateTime now = LocalDateTime.now(ZoneOffset.UTC);
        jdbcTemplate.update(
                """
                UPDATE jng_agent_session
                SET status = 'running', finished_at = NULL, updated_at = CURRENT_TIMESTAMP
                WHERE id = :id
                """,
                Map.of("id", session.id()));
        insertRun(
                runId,
                session.id(),
                session.agentId(),
                "workflow_recovery",
                "queued",
                inputText,
                modelName,
                now);
        return runId;
    }

    public ResumeRun consumeInteraction(
            LockedSession session,
            LockedInteraction interaction,
            String modelName,
            JsonNode response,
            JsonNode workflowState) {
        LocalDateTime now = LocalDateTime.now(ZoneOffset.UTC);
        String runId = UUID.randomUUID().toString();
        jdbcTemplate.update(
                """
                UPDATE jng_human_interaction
                SET status = 'completed', response_json = :response, responded_at = :respondedAt
                WHERE id = :id
                """,
                new MapSqlParameterSource()
                        .addValue("id", interaction.id())
                        .addValue("response", response.toString())
                        .addValue("respondedAt", now));
        jdbcTemplate.update(
                """
                UPDATE jng_agent_session
                SET status = 'running', workflow_state_json = :workflowState,
                    finished_at = NULL, updated_at = CURRENT_TIMESTAMP
                WHERE id = :id
                """,
                new MapSqlParameterSource()
                        .addValue("id", session.id())
                        .addValue("workflowState", workflowState.toString()));
        int sequence = nextMessageSequence(session.id());
        insertMessage(
                session.id(),
                sequence,
                "user",
                response.toString(),
                Map.of("interaction_id", interaction.id(), "kind", "human_review"));
        insertRun(
                runId,
                session.id(),
                session.agentId(),
                "workflow_resume",
                "queued",
                response.toString(),
                modelName,
                now);
        ExternalResult external = new ExternalResult(
                interaction.id(),
                interaction.replyId(),
                interaction.toolCallId(),
                interaction.toolName(),
                response,
                session.stateJson(),
                session.workflowStateJson(),
                session.currentStage());
        return new ResumeRun(runId, external);
    }

    public RuntimeCheckpoint checkpoint(
            LockedSession session,
            String runId,
            String inputText,
            ExternalResult externalResult) {
        return new RuntimeCheckpoint(
                session.id(),
                runId,
                session.agentId(),
                inputText,
                session.stateJson(),
                session.workflowSpecJson(),
                session.workflowStateJson(),
                session.bindingSnapshotJson(),
                externalResult);
    }

    public int nextMessageSequence(String sessionId) {
        Integer value = jdbcTemplate.queryForObject(
                """
                SELECT COALESCE(MAX(sequence_no), 0) + 1
                FROM jng_agent_message
                WHERE session_id = :sessionId
                """,
                Map.of("sessionId", sessionId),
                Integer.class);
        return value == null ? 1 : value;
    }

    public int nextStageSequence(String sessionId) {
        Integer value = jdbcTemplate.queryForObject(
                """
                SELECT COALESCE(MAX(sequence_no), 0) + 1
                FROM jng_agent_stage_result
                WHERE session_id = :sessionId
                """,
                Map.of("sessionId", sessionId),
                Integer.class);
        return value == null ? 1 : value;
    }

    public int nextEventSequence(String runId) {
        Integer value = jdbcTemplate.queryForObject(
                """
                SELECT COALESCE(MAX(sequence_no), 0) + 1
                FROM jng_agent_run_event
                WHERE run_id = :runId
                """,
                Map.of("runId", runId),
                Integer.class);
        return value == null ? 1 : value;
    }

    public void insertMessage(
            String sessionId,
            int sequence,
            String role,
            String content,
            Object metadata) {
        jdbcTemplate.update(
                """
                INSERT INTO jng_agent_message (
                    id, session_id, sequence_no, role, content, metadata_json
                ) VALUES (
                    :id, :sessionId, :sequence, :role, :content, :metadata
                )
                """,
                new MapSqlParameterSource()
                        .addValue("id", UUID.randomUUID().toString())
                        .addValue("sessionId", sessionId)
                        .addValue("sequence", sequence)
                        .addValue("role", role)
                        .addValue("content", content)
                        .addValue("metadata", jsonColumnMapper.toJson(metadata)));
    }

    private void insertRun(
            String runId,
            String sessionId,
            String agentId,
            String runType,
            String status,
            String inputText,
            String modelName,
            LocalDateTime now) {
        jdbcTemplate.update(
                """
                INSERT INTO jng_agent_run (
                    id, session_id, agent_id, run_type, status, input_text, model_name, started_at
                ) VALUES (
                    :id, :sessionId, :agentId, :runType, :status, :inputText, :modelName, :startedAt
                )
                """,
                new MapSqlParameterSource()
                        .addValue("id", runId)
                        .addValue("sessionId", sessionId)
                        .addValue("agentId", agentId)
                        .addValue("runType", runType)
                        .addValue("status", status)
                        .addValue("inputText", inputText)
                        .addValue("modelName", modelName)
                        .addValue("startedAt", now));
    }

    private JsonNode nullableObject(Object value) {
        return value == null ? null : jsonColumnMapper.objectNode(value);
    }

    public record CreatedSession(String sessionId, String runId) {
    }

    public record ResumeRun(String runId, ExternalResult externalResult) {
    }

    public record LockedSession(
            String id,
            String agentId,
            String status,
            String currentStage,
            String inputText,
            JsonNode stateJson,
            JsonNode workflowSpecJson,
            JsonNode workflowStateJson,
            JsonNode bindingSnapshotJson) {
    }

    public record LockedInteraction(
            String id,
            String sessionId,
            String runId,
            String replyId,
            String toolCallId,
            String toolName,
            String status,
            JsonNode requestJson) {
    }
}
