package com.agentscope.platform.persistence;

import com.agentscope.platform.api.dto.SkillViews.SkillAssetView;
import com.agentscope.platform.api.dto.SkillViews.SkillMcpRequirementView;
import com.agentscope.platform.api.dto.SkillViews.SkillVersionView;
import com.agentscope.platform.api.dto.SkillViews.SkillView;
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
public class SkillQueryRepository {

    private static final String SELECT_SKILLS = """
            SELECT id, name, display_name, description, skill_type, status,
                   latest_version_id, created_at, updated_at
            FROM pmg_skill
            WHERE status <> 'deleted'
            ORDER BY updated_at DESC
            """;

    private static final String SELECT_SKILL = """
            SELECT id, name, display_name, description, skill_type, status,
                   latest_version_id, created_at, updated_at
            FROM pmg_skill
            WHERE id = :id AND status <> 'deleted'
            """;

    private final NamedParameterJdbcTemplate jdbcTemplate;

    private final JsonColumnMapper jsonColumnMapper;

    public SkillQueryRepository(
            NamedParameterJdbcTemplate jdbcTemplate,
            JsonColumnMapper jsonColumnMapper) {
        this.jdbcTemplate = jdbcTemplate;
        this.jsonColumnMapper = jsonColumnMapper;
    }

    public List<SkillView> findAll() {
        List<SkillRow> rows = jdbcTemplate.query(SELECT_SKILLS, SkillQueryRepository::mapSkillRow);
        return loadAggregates(rows);
    }

    public Optional<SkillView> findById(String skillId) {
        List<SkillRow> rows = jdbcTemplate.query(
                SELECT_SKILL,
                Map.of("id", skillId),
                SkillQueryRepository::mapSkillRow);
        return loadAggregates(rows).stream().findFirst();
    }

    private List<SkillView> loadAggregates(List<SkillRow> rows) {
        if (rows.isEmpty()) {
            return List.of();
        }
        List<String> skillIds = rows.stream().map(SkillRow::id).toList();
        Map<String, List<SkillVersionRow>> versionsBySkill = loadVersions(skillIds);
        List<String> versionIds = versionsBySkill.values().stream()
                .flatMap(List::stream)
                .map(SkillVersionRow::id)
                .toList();
        Map<String, List<SkillAssetView>> assetsByVersion = loadAssets(versionIds);
        Map<String, List<SkillMcpRequirementView>> requirementsBySkill = loadRequirements(skillIds);
        return rows.stream()
                .map(row -> toView(
                        row,
                        versionsBySkill.getOrDefault(row.id(), List.of()),
                        assetsByVersion,
                        requirementsBySkill.getOrDefault(row.id(), List.of())))
                .toList();
    }

    private Map<String, List<SkillVersionRow>> loadVersions(List<String> skillIds) {
        String sql = """
                SELECT id, skill_id, version_no, markdown, checksum, status, change_note, created_at
                FROM pmg_skill_version
                WHERE skill_id IN (:skillIds) AND status <> 'deleted'
                ORDER BY skill_id, version_no
                """;
        Map<String, List<SkillVersionRow>> result = new LinkedHashMap<>();
        jdbcTemplate.query(sql, new MapSqlParameterSource("skillIds", skillIds), resultSet -> {
            SkillVersionRow row = new SkillVersionRow(
                    resultSet.getString("id"),
                    resultSet.getString("skill_id"),
                    resultSet.getInt("version_no"),
                    resultSet.getString("markdown"),
                    resultSet.getString("checksum"),
                    resultSet.getString("status"),
                    resultSet.getString("change_note"),
                    localDateTime(resultSet, "created_at"));
            result.computeIfAbsent(row.skillId(), ignored -> new ArrayList<>()).add(row);
        });
        return result;
    }

    private Map<String, List<SkillAssetView>> loadAssets(List<String> versionIds) {
        if (versionIds.isEmpty()) {
            return Map.of();
        }
        String sql = """
                SELECT id, skill_version_id, resource_type, relative_path,
                       media_type, size_bytes, checksum
                FROM pmg_skill_asset
                WHERE skill_version_id IN (:versionIds)
                ORDER BY skill_version_id, relative_path
                """;
        Map<String, List<SkillAssetView>> result = new LinkedHashMap<>();
        jdbcTemplate.query(sql, new MapSqlParameterSource("versionIds", versionIds), resultSet -> {
            SkillAssetView asset = new SkillAssetView(
                    resultSet.getString("id"),
                    resultSet.getString("resource_type"),
                    resultSet.getString("relative_path"),
                    resultSet.getString("media_type"),
                    resultSet.getInt("size_bytes"),
                    resultSet.getString("checksum"));
            result.computeIfAbsent(resultSet.getString("skill_version_id"), ignored -> new ArrayList<>())
                    .add(asset);
        });
        return result;
    }

    private Map<String, List<SkillMcpRequirementView>> loadRequirements(List<String> skillIds) {
        String sql = """
                SELECT requirement.id, requirement.skill_id, requirement.mcp_server_id,
                       requirement.required_tools_json, requirement.required,
                       server.name AS mcp_server_name,
                       server.display_name AS mcp_server_display_name
                FROM pmg_skill_mcp_requirement requirement
                JOIN pmg_mcp_server server ON server.id = requirement.mcp_server_id
                WHERE requirement.skill_id IN (:skillIds)
                ORDER BY requirement.skill_id, server.name
                """;
        Map<String, List<SkillMcpRequirementView>> result = new LinkedHashMap<>();
        jdbcTemplate.query(sql, new MapSqlParameterSource("skillIds", skillIds), resultSet -> {
            SkillMcpRequirementView requirement = new SkillMcpRequirementView(
                    resultSet.getString("id"),
                    resultSet.getString("mcp_server_id"),
                    resultSet.getString("mcp_server_name"),
                    resultSet.getString("mcp_server_display_name"),
                    jsonColumnMapper.stringList(resultSet.getObject("required_tools_json")),
                    resultSet.getBoolean("required"));
            result.computeIfAbsent(resultSet.getString("skill_id"), ignored -> new ArrayList<>())
                    .add(requirement);
        });
        return result;
    }

    private SkillView toView(
            SkillRow row,
            List<SkillVersionRow> versionRows,
            Map<String, List<SkillAssetView>> assetsByVersion,
            List<SkillMcpRequirementView> requirements) {
        List<SkillVersionView> versions = versionRows.stream()
                .map(version -> new SkillVersionView(
                        version.id(),
                        version.skillId(),
                        version.versionNo(),
                        version.markdown(),
                        version.checksum(),
                        version.status(),
                        version.changeNote(),
                        version.createdAt(),
                        assetsByVersion.getOrDefault(version.id(), List.of())))
                .toList();
        return new SkillView(
                row.id(),
                row.name(),
                row.displayName(),
                row.description(),
                row.skillType(),
                row.status(),
                row.latestVersionId(),
                row.createdAt(),
                row.updatedAt(),
                versions,
                requirements);
    }

    private static SkillRow mapSkillRow(ResultSet resultSet, int rowNumber) throws SQLException {
        return new SkillRow(
                resultSet.getString("id"),
                resultSet.getString("name"),
                resultSet.getString("display_name"),
                resultSet.getString("description"),
                resultSet.getString("skill_type"),
                resultSet.getString("status"),
                resultSet.getString("latest_version_id"),
                localDateTime(resultSet, "created_at"),
                localDateTime(resultSet, "updated_at"));
    }

    private static LocalDateTime localDateTime(ResultSet resultSet, String column) throws SQLException {
        java.sql.Timestamp timestamp = resultSet.getTimestamp(column);
        return timestamp == null ? null : timestamp.toLocalDateTime();
    }

    private record SkillRow(
            String id,
            String name,
            String displayName,
            String description,
            String skillType,
            String status,
            String latestVersionId,
            LocalDateTime createdAt,
            LocalDateTime updatedAt) {
    }

    private record SkillVersionRow(
            String id,
            String skillId,
            int versionNo,
            String markdown,
            String checksum,
            String status,
            String changeNote,
            LocalDateTime createdAt) {
    }
}
