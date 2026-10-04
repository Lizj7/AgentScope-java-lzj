package com.agentscope.platform.persistence;

import com.agentscope.platform.skillbuilder.SkillBuilderModels.BuilderAsset;
import com.agentscope.platform.skillbuilder.SkillBuilderModels.BuilderContext;
import com.agentscope.platform.skillbuilder.SkillBuilderModels.BuilderMessage;
import com.agentscope.platform.skillbuilder.SkillBuilderModels.BuilderTurn;
import com.fasterxml.jackson.databind.JsonNode;
import com.agentscope.platform.storage.SkillObjectStorage;
import com.agentscope.platform.skillbuilder.SkillResourceSupport;
import com.agentscope.platform.skillbuilder.SkillMarkdownSupport;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.stereotype.Repository;

@Repository
public class SkillBuilderCommandRepository {

    private final NamedParameterJdbcTemplate jdbcTemplate;

    private final JsonColumnMapper jsonColumnMapper;

    private final SkillObjectStorage objectStorage;

    public SkillBuilderCommandRepository(
            NamedParameterJdbcTemplate jdbcTemplate,
            JsonColumnMapper jsonColumnMapper,
            SkillObjectStorage objectStorage) {
        this.jdbcTemplate = jdbcTemplate;
        this.jsonColumnMapper = jsonColumnMapper;
        this.objectStorage = objectStorage;
    }

    public String insertSession(String initialMessage) {
        String sessionId = UUID.randomUUID().toString();
        String title = initialMessage.replace('\r', ' ').replace('\n', ' ');
        if (title.length() > 120) {
            title = title.substring(0, 120);
        }
        jdbcTemplate.update(
                """
                        INSERT INTO jng_skill_builder_session (
                            id, title, status, suggested_name, suggested_display_name,
                            suggested_description, suggested_skill_type, draft_markdown,
                            readiness, missing_information_json, resource_structure_json
                        ) VALUES (
                            :id, :title, 'draft', 'untitled-skill', '待完善 SKILL',
                            '待通过对话完善适用场景和能力边界。', 'capability', '',
                            0, :emptyArray, :emptyArray
                        )
                        """,
                new MapSqlParameterSource()
                        .addValue("id", sessionId)
                        .addValue("title", title)
                        .addValue("emptyArray", "[]"));
        insertMessage(sessionId, 1, "user", initialMessage, Map.of());
        return sessionId;
    }

    public Optional<BuilderContext> lockContext(String sessionId) {
        String sql = """
                SELECT id, status, suggested_name, suggested_display_name,
                       suggested_description, suggested_skill_type, draft_markdown,
                       readiness, missing_information_json, resource_structure_json
                FROM jng_skill_builder_session
                WHERE id = :id
                FOR UPDATE
                """;
        return jdbcTemplate.query(
                        sql,
                        Map.of("id", sessionId),
                        (resultSet, rowNumber) -> new LockedSession(
                                resultSet.getString("id"),
                                resultSet.getString("status"),
                                resultSet.getString("suggested_name"),
                                resultSet.getString("suggested_display_name"),
                                resultSet.getString("suggested_description"),
                                resultSet.getString("suggested_skill_type"),
                                resultSet.getString("draft_markdown"),
                                resultSet.getInt("readiness"),
                                jsonColumnMapper.stringList(
                                        resultSet.getObject("missing_information_json")),
                                jsonColumnMapper.arrayNode(
                                        resultSet.getObject("resource_structure_json"))))
                .stream()
                .findFirst()
                .map(this::loadContext);
    }

    public int nextSequence(String sessionId) {
        Integer current = jdbcTemplate.queryForObject(
                """
                        SELECT COALESCE(MAX(sequence_no), 0)
                        FROM jng_skill_builder_message
                        WHERE session_id = :sessionId
                        """,
                Map.of("sessionId", sessionId),
                Integer.class);
        return (current == null ? 0 : current) + 1;
    }

    public void insertMessage(
            String sessionId,
            int sequence,
            String role,
            String content,
            Map<String, Object> metadata) {
        jdbcTemplate.update(
                """
                        INSERT INTO jng_skill_builder_message (
                            id, session_id, sequence_no, role, content, metadata_json
                        ) VALUES (
                            :id, :sessionId, :sequenceNo, :role, :content, :metadata
                        )
                        """,
                new MapSqlParameterSource()
                        .addValue("id", UUID.randomUUID().toString())
                        .addValue("sessionId", sessionId)
                        .addValue("sequenceNo", sequence)
                        .addValue("role", role)
                        .addValue("content", content)
                        .addValue("metadata", jsonColumnMapper.toJson(metadata)));
    }

    public void applyTurn(String sessionId, BuilderTurn turn) {
        jdbcTemplate.update(
                """
                        UPDATE jng_skill_builder_session
                        SET status = 'draft',
                            suggested_name = :suggestedName,
                            suggested_display_name = :displayName,
                            suggested_description = :description,
                            suggested_skill_type = :skillType,
                            draft_markdown = :markdown,
                            readiness = :readiness,
                            missing_information_json = :missingInformation,
                            resource_structure_json = :resourceStructure,
                            updated_at = CURRENT_TIMESTAMP
                        WHERE id = :id
                        """,
                new MapSqlParameterSource()
                        .addValue("id", sessionId)
                        .addValue("suggestedName", turn.suggestedName())
                        .addValue("displayName", turn.suggestedDisplayName())
                        .addValue("description", turn.suggestedDescription())
                        .addValue("skillType", turn.suggestedSkillType())
                        .addValue("markdown", turn.draftMarkdown())
                        .addValue("readiness", turn.readiness())
                        .addValue(
                                "missingInformation",
                                jsonColumnMapper.toJson(turn.missingInformation()))
                        .addValue("resourceStructure", turn.resourceStructure().toString()));
        insertMessage(
                sessionId,
                nextSequence(sessionId),
                "assistant",
                turn.assistantMessage(),
                Map.of("readiness", turn.readiness()));
    }

    public void updateDraft(
            String sessionId,
            String name,
            String displayName,
            String description,
            String skillType,
            String markdown) {
        jdbcTemplate.update(
                """
                        UPDATE jng_skill_builder_session
                        SET suggested_name = :name,
                            suggested_display_name = :displayName,
                            suggested_description = :description,
                            suggested_skill_type = :skillType,
                            draft_markdown = :markdown,
                            updated_at = CURRENT_TIMESTAMP
                        WHERE id = :id
                        """,
                new MapSqlParameterSource()
                        .addValue("id", sessionId)
                        .addValue("name", name)
                        .addValue("displayName", displayName)
                        .addValue("description", description)
                        .addValue("skillType", skillType)
                        .addValue("markdown", markdown));
    }

    public String insertAsset(
            String sessionId,
            String resourceType,
            String relativePath,
            String content,
            String mediaType,
            int sizeBytes,
            String checksum) {
        return insertBinaryAsset(sessionId, resourceType, relativePath,
                content.getBytes(java.nio.charset.StandardCharsets.UTF_8), mediaType);
    }

    public String insertBinaryAsset(String sessionId, String resourceType, String relativePath,
                                    byte[] bytes, String mediaType) {
        int sizeBytes = bytes.length;
        String checksum = SkillMarkdownSupport.sha256(bytes);
        String objectKey = objectStorage.storeBytes(bytes, mediaType);
        String assetId = UUID.randomUUID().toString();
        jdbcTemplate.update(
                """
                        INSERT INTO jng_skill_builder_asset (
                            id, session_id, resource_type, relative_path, content,
                            media_type, size_bytes, checksum, object_key
                        ) VALUES (
                            :id, :sessionId, :resourceType, :relativePath, :content,
                            :mediaType, :sizeBytes, :checksum, :objectKey
                        )
                        """,
                new MapSqlParameterSource()
                        .addValue("id", assetId)
                        .addValue("sessionId", sessionId)
                        .addValue("resourceType", resourceType)
                        .addValue("relativePath", relativePath)
                        .addValue("content", "")
                        .addValue("objectKey", objectKey)
                        .addValue("mediaType", mediaType)
                        .addValue("sizeBytes", sizeBytes)
                        .addValue("checksum", checksum));
        return assetId;
    }

    public void deleteAllAssets(String sessionId) {
        jdbcTemplate.update("DELETE FROM jng_skill_builder_asset WHERE session_id = :id", Map.of("id", sessionId));
    }

    public boolean deleteAsset(String sessionId, String assetId) {
        return jdbcTemplate.update(
                "DELETE FROM jng_skill_builder_asset WHERE id = :id AND session_id = :sessionId",
                Map.of("id", assetId, "sessionId", sessionId)) == 1;
    }

    public List<SkillCommandRepository.SkillAssetSource> loadAssets(String sessionId) {
        return jdbcTemplate.query(
                """
                        SELECT resource_type, relative_path, content, media_type,
                               size_bytes, checksum, object_key
                        FROM jng_skill_builder_asset
                        WHERE session_id = :sessionId
                        ORDER BY relative_path
                        """,
                Map.of("sessionId", sessionId),
                (resultSet, rowNumber) -> new SkillCommandRepository.SkillAssetSource(
                        resultSet.getString("resource_type"),
                        resultSet.getString("relative_path"),
                        resultSet.getString("content"),
                        resultSet.getString("media_type"),
                        resultSet.getInt("size_bytes"),
                        resultSet.getString("checksum"),
                        resultSet.getString("object_key")));
    }

    public void markPublished(
            String sessionId,
            String skillId,
            String name,
            String displayName,
            String description,
            String skillType,
            String markdown) {
        jdbcTemplate.update(
                """
                        UPDATE jng_skill_builder_session
                        SET status = 'published',
                            published_skill_id = :skillId,
                            suggested_name = :name,
                            suggested_display_name = :displayName,
                            suggested_description = :description,
                            suggested_skill_type = :skillType,
                            draft_markdown = :markdown,
                            updated_at = CURRENT_TIMESTAMP
                        WHERE id = :id
                        """,
                new MapSqlParameterSource()
                        .addValue("id", sessionId)
                        .addValue("skillId", skillId)
                        .addValue("name", name)
                        .addValue("displayName", displayName)
                        .addValue("description", description)
                        .addValue("skillType", skillType)
                        .addValue("markdown", markdown));
    }

    private String assetPreview(java.sql.ResultSet row) throws java.sql.SQLException {
        String path = row.getString("relative_path");
        String type = row.getString("media_type");
        int size = row.getInt("size_bytes");
        if (!SkillResourceSupport.isText(path, type) || size > SkillMarkdownSupport.MAX_ASSET_BYTES) {
            return SkillResourceSupport.binaryNotice(path, type, size);
        }
        return SkillResourceSupport.preview(path, type, objectStorage.readBytes(row.getString("content"),
                row.getString("object_key"), row.getString("checksum")));
    }

    private BuilderContext loadContext(LockedSession session) {
        List<BuilderMessage> messages = jdbcTemplate.query(
                """
                        SELECT role, content
                        FROM jng_skill_builder_message
                        WHERE session_id = :sessionId
                        ORDER BY sequence_no
                        """,
                Map.of("sessionId", session.id()),
                (resultSet, rowNumber) -> new BuilderMessage(
                        resultSet.getString("role"),
                        resultSet.getString("content")));
        List<BuilderAsset> assets = jdbcTemplate.query(
                """
                        SELECT resource_type, relative_path, content, size_bytes, checksum, object_key, media_type
                        FROM jng_skill_builder_asset
                        WHERE session_id = :sessionId
                        ORDER BY relative_path
                        """,
                Map.of("sessionId", session.id()),
                (resultSet, rowNumber) -> new BuilderAsset(
                        resultSet.getString("resource_type"),
                        resultSet.getString("relative_path"),
                        assetPreview(resultSet),
                        resultSet.getInt("size_bytes")));
        return new BuilderContext(
                session.id(),
                session.status(),
                session.suggestedName(),
                session.displayName(),
                session.description(),
                session.skillType(),
                session.markdown(),
                session.readiness(),
                session.missingInformation(),
                session.resourceStructure(),
                List.copyOf(messages),
                List.copyOf(assets));
    }

    private record LockedSession(
            String id,
            String status,
            String suggestedName,
            String displayName,
            String description,
            String skillType,
            String markdown,
            int readiness,
            List<String> missingInformation,
            JsonNode resourceStructure) {
    }
}
