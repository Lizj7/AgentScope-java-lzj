package com.agentscope.platform.persistence;

import com.agentscope.platform.api.dto.SessionViews.AgentMessageView;
import com.agentscope.platform.api.dto.SessionViews.AgentSessionView;
import com.agentscope.platform.api.dto.SessionViews.AgentStageResultView;
import com.agentscope.platform.api.dto.SessionViews.HumanInteractionView;
import com.agentscope.platform.api.dto.SessionViews.RunEventView;
import com.agentscope.platform.runtime.HumanInteractionContractService;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.stereotype.Repository;

@Repository
public class SessionQueryRepository {

    private static final String SELECT_SESSIONS = """
            SELECT id, agent_id, title, status, current_stage, input_text, output_text,
                   started_at, finished_at, created_at, updated_at,
                   (SELECT r.model_name FROM jng_agent_run r WHERE r.session_id = jng_agent_session.id
                    ORDER BY r.created_at DESC, r.id DESC LIMIT 1) AS model_name
            FROM jng_agent_session
            ORDER BY created_at DESC
            LIMIT 100
            """;

    private static final String SELECT_SESSION = """
            SELECT id, agent_id, title, status, current_stage, input_text, output_text,
                   started_at, finished_at, created_at, updated_at,
                   (SELECT r.model_name FROM jng_agent_run r WHERE r.session_id = jng_agent_session.id
                    ORDER BY r.created_at DESC, r.id DESC LIMIT 1) AS model_name
            FROM jng_agent_session
            WHERE id = :id
            """;

    private final NamedParameterJdbcTemplate jdbcTemplate;

    private final JsonColumnMapper jsonColumnMapper;

    private final HumanInteractionContractService humanInteractionContracts;

    public SessionQueryRepository(
            NamedParameterJdbcTemplate jdbcTemplate,
            JsonColumnMapper jsonColumnMapper,
            HumanInteractionContractService humanInteractionContracts) {
        this.jdbcTemplate = jdbcTemplate;
        this.jsonColumnMapper = jsonColumnMapper;
        this.humanInteractionContracts = humanInteractionContracts;
    }

    public List<AgentSessionView> findRecent() {
        List<SessionRow> rows = jdbcTemplate.query(
                SELECT_SESSIONS,
                SessionQueryRepository::mapSessionRow);
        return loadAggregates(rows, false);
    }

    public Optional<AgentSessionView> findById(String sessionId) {
        List<SessionRow> rows = jdbcTemplate.query(
                SELECT_SESSION,
                Map.of("id", sessionId),
                SessionQueryRepository::mapSessionRow);
        return loadAggregates(rows, true).stream().findFirst();
    }

    private List<AgentSessionView> loadAggregates(List<SessionRow> rows, boolean includeEvents) {
        if (rows.isEmpty()) {
            return List.of();
        }
        List<String> sessionIds = rows.stream().map(SessionRow::id).toList();
        Map<String, List<AgentMessageView>> messages = loadMessages(sessionIds);
        Map<String, HumanInteractionView> interactions = loadPendingInteractions(sessionIds);
        Map<String, String> errors = loadLatestRunErrors(sessionIds);
        Map<String, List<AgentStageResultView>> stageResults = loadStageResults(sessionIds);
        return rows.stream()
                .map(row -> new AgentSessionView(
                        row.id(),
                        row.agentId(),
                        row.title(),
                        row.status(),
                        row.currentStage(),
                        row.inputText(),
                        row.outputText(),
                        row.startedAt(),
                        row.finishedAt(),
                        row.createdAt(),
                        row.updatedAt(),
                        errors.get(row.id()),
                        interactions.get(row.id()),
                        messages.getOrDefault(row.id(), List.of()),
                        stageResults.getOrDefault(row.id(), List.of()),
                        includeEvents ? loadEvents(row.id()) : List.of(), row.modelName()))
                .toList();
    }

    private List<RunEventView> loadEvents(String sessionId) {
        String sql = """
                SELECT id, run_id, sequence_no, event_type, payload_json, created_at
                FROM jng_agent_run_event
                WHERE run_id = (
                    SELECT id FROM jng_agent_run WHERE session_id = :sessionId
                    ORDER BY created_at DESC, id DESC LIMIT 1
                )
                ORDER BY sequence_no
                """;
        return jdbcTemplate.query(sql, Map.of("sessionId", sessionId), (resultSet, rowNumber) -> new RunEventView(
                resultSet.getString("id"),
                resultSet.getString("run_id"),
                resultSet.getInt("sequence_no"),
                resultSet.getString("event_type"),
                jsonColumnMapper.objectNode(resultSet.getObject("payload_json")),
                localDateTime(resultSet, "created_at")));
    }

    private Map<String, List<AgentMessageView>> loadMessages(List<String> sessionIds) {
        String sql = """
                SELECT id, session_id, sequence_no, role, content, metadata_json, created_at
                FROM jng_agent_message
                WHERE session_id IN (:sessionIds)
                ORDER BY session_id, sequence_no
                """;
        Map<String, List<AgentMessageView>> result = new LinkedHashMap<>();
        jdbcTemplate.query(sql, parameters(sessionIds), resultSet -> {
            AgentMessageView message = new AgentMessageView(
                    resultSet.getString("id"),
                    resultSet.getInt("sequence_no"),
                    resultSet.getString("role"),
                    resultSet.getString("content"),
                    jsonColumnMapper.objectNode(resultSet.getObject("metadata_json")),
                    localDateTime(resultSet, "created_at"));
            add(result, resultSet.getString("session_id"), message);
        });
        return result;
    }

    private Map<String, HumanInteractionView> loadPendingInteractions(List<String> sessionIds) {
        String sql = """
                SELECT id, session_id, run_id, status, request_json, response_json,
                       created_at, responded_at
                FROM jng_human_interaction
                WHERE session_id IN (:sessionIds) AND status = 'pending'
                ORDER BY session_id, created_at DESC
                """;
        Map<String, HumanInteractionView> result = new LinkedHashMap<>();
        jdbcTemplate.query(sql, parameters(sessionIds), resultSet -> {
            Object responseJson = resultSet.getObject("response_json");
            HumanInteractionView interaction = new HumanInteractionView(
                    resultSet.getString("id"),
                    resultSet.getString("session_id"),
                    resultSet.getString("run_id"),
                    resultSet.getString("status"),
                    humanInteractionContracts.normalizeForRead(
                            jsonColumnMapper.objectNode(resultSet.getObject("request_json"))),
                    responseJson == null ? null : jsonColumnMapper.objectNode(responseJson),
                    localDateTime(resultSet, "created_at"),
                    localDateTime(resultSet, "responded_at"));
            result.putIfAbsent(resultSet.getString("session_id"), interaction);
        });
        return result;
    }

    private Map<String, String> loadLatestRunErrors(List<String> sessionIds) {
        String sql = """
                SELECT session_id, error_message
                FROM jng_agent_run
                WHERE session_id IN (:sessionIds)
                ORDER BY session_id, created_at DESC
                """;
        Map<String, String> result = new LinkedHashMap<>();
        Map<String, Boolean> seen = new LinkedHashMap<>();
        jdbcTemplate.query(sql, parameters(sessionIds), resultSet -> {
            String sessionId = resultSet.getString("session_id");
            if (!seen.containsKey(sessionId)) {
                result.put(sessionId, resultSet.getString("error_message"));
                seen.put(sessionId, true);
            }
        });
        return result;
    }

    private Map<String, List<AgentStageResultView>> loadStageResults(List<String> sessionIds) {
        String sql = """
                SELECT id, session_id, run_id, sequence_no, stage_code, stage_name,
                       status, summary, content_markdown, data_json, created_at
                FROM jng_agent_stage_result
                WHERE session_id IN (:sessionIds)
                ORDER BY session_id, sequence_no
                """;
        Map<String, List<AgentStageResultView>> result = new LinkedHashMap<>();
        jdbcTemplate.query(sql, parameters(sessionIds), resultSet -> {
            AgentStageResultView stageResult = new AgentStageResultView(
                    resultSet.getString("id"),
                    resultSet.getString("run_id"),
                    resultSet.getInt("sequence_no"),
                    resultSet.getString("stage_code"),
                    resultSet.getString("stage_name"),
                    resultSet.getString("status"),
                    resultSet.getString("summary"),
                    resultSet.getString("content_markdown"),
                    jsonColumnMapper.objectNode(resultSet.getObject("data_json")),
                    localDateTime(resultSet, "created_at"));
            add(result, resultSet.getString("session_id"), stageResult);
        });
        return result;
    }

    private MapSqlParameterSource parameters(List<String> sessionIds) {
        return new MapSqlParameterSource("sessionIds", sessionIds);
    }

    private static <T> void add(Map<String, List<T>> values, String key, T value) {
        values.computeIfAbsent(key, ignored -> new ArrayList<>()).add(value);
    }

    private static SessionRow mapSessionRow(ResultSet resultSet, int rowNumber) throws SQLException {
        return new SessionRow(
                resultSet.getString("id"),
                resultSet.getString("agent_id"),
                resultSet.getString("title"),
                resultSet.getString("status"),
                resultSet.getString("current_stage"),
                resultSet.getString("input_text"),
                resultSet.getString("output_text"),
                localDateTime(resultSet, "started_at"),
                localDateTime(resultSet, "finished_at"),
                localDateTime(resultSet, "created_at"),
                localDateTime(resultSet, "updated_at"), resultSet.getString("model_name"));
    }

    private static LocalDateTime localDateTime(ResultSet resultSet, String column) throws SQLException {
        java.sql.Timestamp timestamp = resultSet.getTimestamp(column);
        return timestamp == null ? null : timestamp.toLocalDateTime();
    }

    private record SessionRow(
            String id,
            String agentId,
            String title,
            String status,
            String currentStage,
            String inputText,
            String outputText,
            LocalDateTime startedAt,
            LocalDateTime finishedAt,
            LocalDateTime createdAt,
            LocalDateTime updatedAt,
            String modelName) {
    }
}
