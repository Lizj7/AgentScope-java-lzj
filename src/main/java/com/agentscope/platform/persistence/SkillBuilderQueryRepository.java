package com.agentscope.platform.persistence;

import com.agentscope.platform.api.dto.SkillBuilderViews.SkillBuilderAssetView;
import com.agentscope.platform.api.dto.SkillBuilderViews.SkillBuilderMessageView;
import com.agentscope.platform.api.dto.SkillBuilderViews.SkillBuilderSessionView;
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
public class SkillBuilderQueryRepository {

    private static final String SELECT_SESSIONS = """
            SELECT id, title, status, suggested_name, suggested_display_name,
                   suggested_description, suggested_skill_type, draft_markdown,
                   readiness, missing_information_json, resource_structure_json,
                   published_skill_id, created_at, updated_at
            FROM jng_skill_builder_session
            ORDER BY updated_at DESC
            LIMIT 100
            """;

    private static final String SELECT_SESSION = """
            SELECT id, title, status, suggested_name, suggested_display_name,
                   suggested_description, suggested_skill_type, draft_markdown,
                   readiness, missing_information_json, resource_structure_json,
                   published_skill_id, created_at, updated_at
            FROM jng_skill_builder_session
            WHERE id = :id
            """;

    private final NamedParameterJdbcTemplate jdbcTemplate;

    private final JsonColumnMapper jsonColumnMapper;

    public SkillBuilderQueryRepository(
            NamedParameterJdbcTemplate jdbcTemplate,
            JsonColumnMapper jsonColumnMapper) {
        this.jdbcTemplate = jdbcTemplate;
        this.jsonColumnMapper = jsonColumnMapper;
    }

    public List<SkillBuilderSessionView> findRecent() {
        List<BuilderRow> rows = jdbcTemplate.query(SELECT_SESSIONS, this::mapBuilderRow);
        return loadAggregates(rows);
    }

    public Optional<SkillBuilderSessionView> findById(String sessionId) {
        List<BuilderRow> rows = jdbcTemplate.query(
                SELECT_SESSION,
                Map.of("id", sessionId),
                this::mapBuilderRow);
        return loadAggregates(rows).stream().findFirst();
    }

    private List<SkillBuilderSessionView> loadAggregates(List<BuilderRow> rows) {
        if (rows.isEmpty()) {
            return List.of();
        }
        List<String> sessionIds = rows.stream().map(BuilderRow::id).toList();
        Map<String, List<SkillBuilderMessageView>> messages = loadMessages(sessionIds);
        Map<String, List<SkillBuilderAssetView>> assets = loadAssets(sessionIds);
        return rows.stream()
                .map(row -> new SkillBuilderSessionView(
                        row.id(),
                        row.title(),
                        row.status(),
                        row.suggestedName(),
                        row.suggestedDisplayName(),
                        row.suggestedDescription(),
                        row.suggestedSkillType(),
                        row.draftMarkdown(),
                        row.readiness(),
                        jsonColumnMapper.stringList(row.missingInformationJson()),
                        jsonColumnMapper.arrayNode(row.resourceStructureJson()),
                        row.publishedSkillId(),
                        row.createdAt(),
                        row.updatedAt(),
                        messages.getOrDefault(row.id(), List.of()),
                        assets.getOrDefault(row.id(), List.of())))
                .toList();
    }

    private Map<String, List<SkillBuilderMessageView>> loadMessages(List<String> sessionIds) {
        String sql = """
                SELECT id, session_id, sequence_no, role, content, metadata_json, created_at
                FROM jng_skill_builder_message
                WHERE session_id IN (:sessionIds)
                ORDER BY session_id, sequence_no
                """;
        Map<String, List<SkillBuilderMessageView>> result = new LinkedHashMap<>();
        jdbcTemplate.query(sql, parameters(sessionIds), resultSet -> {
            SkillBuilderMessageView message = new SkillBuilderMessageView(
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

    private Map<String, List<SkillBuilderAssetView>> loadAssets(List<String> sessionIds) {
        String sql = """
                SELECT id, session_id, resource_type, relative_path, media_type,
                       size_bytes, checksum, created_at
                FROM jng_skill_builder_asset
                WHERE session_id IN (:sessionIds)
                ORDER BY session_id, relative_path
                """;
        Map<String, List<SkillBuilderAssetView>> result = new LinkedHashMap<>();
        jdbcTemplate.query(sql, parameters(sessionIds), resultSet -> {
            SkillBuilderAssetView asset = new SkillBuilderAssetView(
                    resultSet.getString("id"),
                    resultSet.getString("resource_type"),
                    resultSet.getString("relative_path"),
                    resultSet.getString("media_type"),
                    resultSet.getInt("size_bytes"),
                    resultSet.getString("checksum"),
                    localDateTime(resultSet, "created_at"));
            add(result, resultSet.getString("session_id"), asset);
        });
        return result;
    }

    private BuilderRow mapBuilderRow(ResultSet resultSet, int rowNumber) throws SQLException {
        return new BuilderRow(
                resultSet.getString("id"),
                resultSet.getString("title"),
                resultSet.getString("status"),
                resultSet.getString("suggested_name"),
                resultSet.getString("suggested_display_name"),
                resultSet.getString("suggested_description"),
                resultSet.getString("suggested_skill_type"),
                resultSet.getString("draft_markdown"),
                resultSet.getInt("readiness"),
                resultSet.getObject("missing_information_json"),
                resultSet.getObject("resource_structure_json"),
                resultSet.getString("published_skill_id"),
                localDateTime(resultSet, "created_at"),
                localDateTime(resultSet, "updated_at"));
    }

    private MapSqlParameterSource parameters(List<String> sessionIds) {
        return new MapSqlParameterSource("sessionIds", sessionIds);
    }

    private static <T> void add(Map<String, List<T>> values, String key, T value) {
        values.computeIfAbsent(key, ignored -> new ArrayList<>()).add(value);
    }

    private static LocalDateTime localDateTime(ResultSet resultSet, String column) throws SQLException {
        java.sql.Timestamp timestamp = resultSet.getTimestamp(column);
        return timestamp == null ? null : timestamp.toLocalDateTime();
    }

    private record BuilderRow(
            String id,
            String title,
            String status,
            String suggestedName,
            String suggestedDisplayName,
            String suggestedDescription,
            String suggestedSkillType,
            String draftMarkdown,
            int readiness,
            Object missingInformationJson,
            Object resourceStructureJson,
            String publishedSkillId,
            LocalDateTime createdAt,
            LocalDateTime updatedAt) {
    }
}
