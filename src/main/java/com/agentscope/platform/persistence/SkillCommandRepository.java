package com.agentscope.platform.persistence;

import com.agentscope.platform.api.dto.SkillRequests.SkillCreateRequest;
import com.agentscope.platform.api.dto.SkillRequests.SkillVersionCreateRequest;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.HexFormat;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.stereotype.Repository;

@Repository
public class SkillCommandRepository {

    private final NamedParameterJdbcTemplate jdbcTemplate;

    private final JsonColumnMapper jsonColumnMapper;

    public SkillCommandRepository(
            NamedParameterJdbcTemplate jdbcTemplate,
            JsonColumnMapper jsonColumnMapper) {
        this.jdbcTemplate = jdbcTemplate;
        this.jsonColumnMapper = jsonColumnMapper;
    }

    public String insertSkill(
            SkillCreateRequest request,
            List<McpRequirementSource> requirements) {
        return insertSkill(request, requirements, List.of(), "Initial version");
    }

    public String insertPublishedBuilderSkill(
            SkillCreateRequest request,
            List<McpRequirementSource> requirements,
            List<SkillAssetSource> assets) {
        if (!request.publish()) {
            throw new IllegalArgumentException("Builder publication requires a published SKILL");
        }
        return insertSkill(
                request,
                requirements,
                assets,
                "Created with conversational SKILL builder");
    }

    private String insertSkill(
            SkillCreateRequest request,
            List<McpRequirementSource> requirements,
            List<SkillAssetSource> assets,
            String changeNote) {
        String skillId = UUID.randomUUID().toString();
        String versionId = UUID.randomUUID().toString();
        String state = request.publish() ? "published" : "draft";
        String insertSkill = """
                INSERT INTO pmg_skill (
                    id, name, display_name, description, skill_type, status, latest_version_id
                ) VALUES (
                    :id, :name, :displayName, :description, :skillType, :status, :latestVersionId
                )
                """;
        jdbcTemplate.update(insertSkill, new MapSqlParameterSource()
                .addValue("id", skillId)
                .addValue("name", request.name())
                .addValue("displayName", request.displayName())
                .addValue("description", request.description())
                .addValue("skillType", request.skillType())
                .addValue("status", state)
                .addValue("latestVersionId", request.publish() ? versionId : null));
        insertVersionRow(
                versionId,
                skillId,
                1,
                request.markdown(),
                state,
                changeNote);
        copyAssets(versionId, assets);
        replaceRequirements(skillId, requirements);
        return skillId;
    }

    public Optional<SkillIdentity> lockSkill(String skillId) {
        String sql = """
                SELECT id, name, skill_type
                FROM pmg_skill
                WHERE id = :id AND status <> 'deleted'
                FOR UPDATE
                """;
        return jdbcTemplate.query(
                        sql,
                        Map.of("id", skillId),
                        (resultSet, rowNumber) -> new SkillIdentity(
                                resultSet.getString("id"),
                                resultSet.getString("name"),
                                resultSet.getString("skill_type")))
                .stream()
                .findFirst();
    }

    public String insertVersion(
            SkillIdentity skill,
            SkillVersionCreateRequest request,
            List<McpRequirementSource> requirements) {
        return insertVersionWithAssets(skill, request, requirements, loadLatestAssets(skill.id()));
    }

    public String insertPackageVersion(SkillIdentity skill, SkillVersionCreateRequest request,
                                       List<McpRequirementSource> requirements, List<SkillAssetSource> assets) {
        return insertVersionWithAssets(skill, request, requirements, assets);
    }

    private String insertVersionWithAssets(SkillIdentity skill, SkillVersionCreateRequest request,
                                          List<McpRequirementSource> requirements,
                                          List<? extends SkillAssetValue> assets) {
        int versionNumber = jdbcTemplate.queryForObject(
                """
                        SELECT COALESCE(MAX(version_no), 0)
                        FROM pmg_skill_version
                        WHERE skill_id = :skillId
                        """,
                Map.of("skillId", skill.id()),
                Integer.class);
        String versionId = UUID.randomUUID().toString();
        String state = request.publish() ? "published" : "draft";
        insertVersionRow(
                versionId,
                skill.id(),
                versionNumber + 1,
                request.markdown(),
                state,
                request.changeNote());
        copyAssets(versionId, assets);
        if (request.mcpServerIds() != null) {
            replaceRequirements(skill.id(), requirements);
        }
        if (request.publish()) {
            jdbcTemplate.update(
                    """
                            UPDATE pmg_skill
                            SET latest_version_id = :versionId,
                                status = 'published',
                                updated_at = CURRENT_TIMESTAMP
                            WHERE id = :skillId
                            """,
                    Map.of("versionId", versionId, "skillId", skill.id()));
        }
        return versionId;
    }

    public List<String> boundAgentNames(String skillId, String versionId) {
        String sql = """
                SELECT DISTINCT agent.name
                FROM pmg_agent_skill_binding binding
                JOIN pmg_agent agent ON agent.id = binding.agent_id
                WHERE binding.skill_id = :skillId
                """;
        MapSqlParameterSource parameters = new MapSqlParameterSource("skillId", skillId);
        if (versionId != null) {
            sql += " AND binding.skill_version_id = :versionId";
            parameters.addValue("versionId", versionId);
        }
        return jdbcTemplate.queryForList(sql, parameters, String.class);
    }

    public boolean versionExists(String skillId, String versionId) {
        Integer count = jdbcTemplate.queryForObject("""
                SELECT COUNT(*) FROM pmg_skill_version
                WHERE skill_id = :skillId AND id = :versionId AND status <> 'deleted'
                """, Map.of("skillId", skillId, "versionId", versionId), Integer.class);
        return count != null && count > 0;
    }

    public void deleteSkill(String skillId) {
        // Preserve immutable content and assets for session snapshots and forensic history.
        jdbcTemplate.update("""
                UPDATE pmg_skill_version SET status = 'deleted' WHERE skill_id = :skillId
                """, Map.of("skillId", skillId));
        jdbcTemplate.update("""
                UPDATE pmg_skill SET status = 'deleted', latest_version_id = NULL,
                    updated_at = CURRENT_TIMESTAMP WHERE id = :skillId
                """, Map.of("skillId", skillId));
    }

    public void deleteVersion(String skillId, String versionId) {
        jdbcTemplate.update("""
                UPDATE pmg_skill_version SET status = 'deleted' WHERE id = :versionId AND skill_id = :skillId
                """, Map.of("skillId", skillId, "versionId", versionId));
        List<String> published = jdbcTemplate.queryForList("""
                SELECT id FROM pmg_skill_version WHERE skill_id = :skillId AND status = 'published'
                ORDER BY version_no DESC LIMIT 1
                """, Map.of("skillId", skillId), String.class);
        jdbcTemplate.update("""
                UPDATE pmg_skill SET latest_version_id = :versionId, status = :status,
                    updated_at = CURRENT_TIMESTAMP WHERE id = :skillId
                """, new MapSqlParameterSource("skillId", skillId)
                .addValue("versionId", published.isEmpty() ? null : published.get(0))
                .addValue("status", published.isEmpty() ? "draft" : "published"));
    }

    public List<McpRequirementSource> findMcpServers(List<String> serverIds) {
        if (serverIds.isEmpty()) {
            return List.of();
        }
        String sql = """
                SELECT id, name, tool_allowlist_json
                FROM pmg_mcp_server
                WHERE id IN (:serverIds)
                """;
        return jdbcTemplate.query(
                sql,
                new MapSqlParameterSource("serverIds", serverIds),
                (resultSet, rowNumber) -> new McpRequirementSource(
                        resultSet.getString("id"),
                        resultSet.getString("name"),
                        jsonColumnMapper.stringList(
                                resultSet.getObject("tool_allowlist_json"))));
    }

    private void insertVersionRow(
            String versionId,
            String skillId,
            int versionNumber,
            String markdown,
            String status,
            String changeNote) {
        String sql = """
                INSERT INTO pmg_skill_version (
                    id, skill_id, version_no, markdown, checksum, status, change_note
                ) VALUES (
                    :id, :skillId, :versionNo, :markdown, :checksum, :status, :changeNote
                )
                """;
        jdbcTemplate.update(sql, new MapSqlParameterSource()
                .addValue("id", versionId)
                .addValue("skillId", skillId)
                .addValue("versionNo", versionNumber)
                .addValue("markdown", markdown)
                .addValue("checksum", sha256(markdown))
                .addValue("status", status)
                .addValue("changeNote", changeNote));
    }

    public List<SkillAssetSource> loadVersionAssets(String versionId) {
        return jdbcTemplate.query("""
                SELECT resource_type, relative_path, content, media_type, size_bytes, checksum, object_key
                FROM pmg_skill_asset WHERE skill_version_id = :id ORDER BY relative_path
                """, Map.of("id", versionId), (row, number) -> new SkillAssetSource(
                        row.getString("resource_type"), row.getString("relative_path"), row.getString("content"),
                        row.getString("media_type"), row.getInt("size_bytes"), row.getString("checksum"),
                        row.getString("object_key")));
    }

    private List<SkillAssetContent> loadLatestAssets(String skillId) {
        String sql = """
                SELECT resource_type, relative_path, content, media_type, size_bytes, checksum, object_key
                FROM pmg_skill_asset
                WHERE skill_version_id = (
                    SELECT id
                    FROM pmg_skill_version
                    WHERE skill_id = :skillId AND status <> 'deleted'
                    ORDER BY version_no DESC
                    LIMIT 1
                )
                ORDER BY relative_path
                """;
        return jdbcTemplate.query(
                sql,
                Map.of("skillId", skillId),
                (resultSet, rowNumber) -> new SkillAssetContent(
                        resultSet.getString("resource_type"),
                        resultSet.getString("relative_path"),
                        resultSet.getString("content"),
                        resultSet.getString("media_type"),
                        resultSet.getInt("size_bytes"),
                        resultSet.getString("checksum"),
                        resultSet.getString("object_key")));
    }

    private void copyAssets(String versionId, List<? extends SkillAssetValue> assets) {
        String sql = """
                INSERT INTO pmg_skill_asset (
                    id, skill_version_id, resource_type, relative_path, content,
                    media_type, size_bytes, checksum, object_key
                ) VALUES (
                    :id, :versionId, :resourceType, :relativePath, :content,
                    :mediaType, :sizeBytes, :checksum, :objectKey
                )
                """;
        for (SkillAssetValue asset : assets) {
            jdbcTemplate.update(sql, new MapSqlParameterSource()
                    .addValue("id", UUID.randomUUID().toString())
                    .addValue("versionId", versionId)
                    .addValue("resourceType", asset.resourceType())
                    .addValue("relativePath", asset.relativePath())
                    .addValue("content", asset.content())
                    .addValue("objectKey", asset.objectKey())
                    .addValue("mediaType", asset.mediaType())
                    .addValue("sizeBytes", asset.sizeBytes())
                    .addValue("checksum", asset.checksum()));
        }
    }

    private void replaceRequirements(
            String skillId,
            List<McpRequirementSource> requirements) {
        jdbcTemplate.update(
                "DELETE FROM pmg_skill_mcp_requirement WHERE skill_id = :skillId",
                Map.of("skillId", skillId));
        String sql = """
                INSERT INTO pmg_skill_mcp_requirement (
                    id, skill_id, mcp_server_id, required_tools_json, required
                ) VALUES (
                    :id, :skillId, :serverId, :requiredTools, TRUE
                )
                """;
        for (McpRequirementSource requirement : requirements) {
            jdbcTemplate.update(sql, new MapSqlParameterSource()
                    .addValue("id", UUID.randomUUID().toString())
                    .addValue("skillId", skillId)
                    .addValue("serverId", requirement.id())
                    .addValue(
                            "requiredTools",
                            jsonColumnMapper.toJson(requirement.toolAllowlist())));
        }
    }

    private static String sha256(String value) {
        try {
            MessageDigest digest = MessageDigest.getInstance("SHA-256");
            return HexFormat.of().formatHex(digest.digest(value.getBytes(StandardCharsets.UTF_8)));
        } catch (NoSuchAlgorithmException exception) {
            throw new IllegalStateException("SHA-256 is unavailable", exception);
        }
    }

    public record SkillIdentity(String id, String name, String skillType) {
    }

    public record McpRequirementSource(String id, String name, List<String> toolAllowlist) {
    }

    public record SkillAssetSource(
            String resourceType,
            String relativePath,
            String content,
            String mediaType,
            int sizeBytes,
            String checksum,
            String objectKey) implements SkillAssetValue {
    }

    private record SkillAssetContent(
            String resourceType,
            String relativePath,
            String content,
            String mediaType,
            int sizeBytes,
            String checksum,
            String objectKey) implements SkillAssetValue {
    }

    private interface SkillAssetValue {

        String resourceType();

        String relativePath();

        String content();

        String mediaType();

        int sizeBytes();

        String checksum();

        String objectKey();
    }
}
