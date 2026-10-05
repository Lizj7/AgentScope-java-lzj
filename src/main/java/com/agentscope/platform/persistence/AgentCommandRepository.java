package com.agentscope.platform.persistence;

import com.agentscope.platform.api.dto.AgentRequests.AgentConfigurationInput;
import com.agentscope.platform.config.PlatformProperties;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.stereotype.Repository;

@Repository
public class AgentCommandRepository {

    private final NamedParameterJdbcTemplate jdbcTemplate;

    private final JsonColumnMapper jsonColumnMapper;

    private final PlatformProperties properties;

    public AgentCommandRepository(
            NamedParameterJdbcTemplate jdbcTemplate,
            JsonColumnMapper jsonColumnMapper,
            PlatformProperties properties) {
        this.jdbcTemplate = jdbcTemplate;
        this.jsonColumnMapper = jsonColumnMapper;
        this.properties = properties;
    }

    public List<SkillVersionBinding> findSkillVersions(List<String> versionIds) {
        if (versionIds.isEmpty()) {
            return List.of();
        }
        // Binding and deletion serialize on the parent SKILL to avoid dangling references.
        jdbcTemplate.queryForList("""
                SELECT id FROM pmg_skill
                WHERE id IN (SELECT skill_id FROM pmg_skill_version WHERE id IN (:versionIds))
                ORDER BY id FOR UPDATE
                """, new MapSqlParameterSource("versionIds", versionIds), String.class);
        String sql = """
                SELECT version.id, version.skill_id, version.version_no,
                       skill.name AS skill_name, skill.skill_type
                FROM pmg_skill_version version
                JOIN pmg_skill skill ON skill.id = version.skill_id
                WHERE version.id IN (:versionIds) AND version.status <> 'deleted' AND skill.status <> 'deleted'
                """;
        return jdbcTemplate.query(
                sql,
                new MapSqlParameterSource("versionIds", versionIds),
                (resultSet, rowNumber) -> new SkillVersionBinding(
                        resultSet.getString("id"),
                        resultSet.getString("skill_id"),
                        resultSet.getString("skill_name"),
                        resultSet.getString("skill_type"),
                        resultSet.getInt("version_no")));
    }

    public List<McpServerBinding> findMcpServers(List<String> serverIds) {
        if (serverIds.isEmpty()) {
            return List.of();
        }
        String sql = """
                SELECT id, name, status, tool_allowlist_json
                FROM pmg_mcp_server
                WHERE id IN (:serverIds)
                """;
        return jdbcTemplate.query(
                sql,
                new MapSqlParameterSource("serverIds", serverIds),
                (resultSet, rowNumber) -> new McpServerBinding(
                        resultSet.getString("id"),
                        resultSet.getString("name"),
                        resultSet.getString("status"),
                        jsonColumnMapper.stringList(
                                resultSet.getObject("tool_allowlist_json"))));
    }

    public List<SkillMcpRequirement> findRequiredMcpDependencies(List<String> skillIds) {
        if (skillIds.isEmpty()) {
            return List.of();
        }
        String sql = """
                SELECT requirement.skill_id, requirement.mcp_server_id,
                       requirement.required_tools_json, server.name AS mcp_server_name
                FROM pmg_skill_mcp_requirement requirement
                JOIN pmg_mcp_server server ON server.id = requirement.mcp_server_id
                WHERE requirement.skill_id IN (:skillIds)
                  AND requirement.required = TRUE
                """;
        return jdbcTemplate.query(
                sql,
                new MapSqlParameterSource("skillIds", skillIds),
                (resultSet, rowNumber) -> new SkillMcpRequirement(
                        resultSet.getString("skill_id"),
                        resultSet.getString("mcp_server_id"),
                        resultSet.getString("mcp_server_name"),
                        jsonColumnMapper.stringList(
                                resultSet.getObject("required_tools_json"))));
    }

    public boolean lockAgent(String agentId) {
        String sql = "SELECT id FROM pmg_agent WHERE id = :id FOR UPDATE";
        return !jdbcTemplate.query(
                        sql,
                        Map.of("id", agentId),
                        (resultSet, rowNumber) -> resultSet.getString("id"))
                .isEmpty();
    }

    public String insertAgent(AgentConfigurationInput input) {
        String id = UUID.randomUUID().toString();
        String sql = """
                INSERT INTO pmg_agent (
                    id, name, description, system_prompt, model_provider, model_name,
                    temperature, max_iterations, status
                ) VALUES (
                    :id, :name, :description, :systemPrompt, :modelProvider, :modelName,
                    :temperature, :maxIterations, 'active'
                )
                """;
        jdbcTemplate.update(sql, agentParameters(id, input));
        return id;
    }

    public void updateAgent(String agentId, AgentConfigurationInput input) {
        String sql = """
                UPDATE pmg_agent
                SET name = :name,
                    description = :description,
                    system_prompt = :systemPrompt,
                    model_name = :modelName,
                    model_provider = :modelProvider,
                    temperature = :temperature,
                    max_iterations = :maxIterations,
                    updated_at = CURRENT_TIMESTAMP
                WHERE id = :id
                """;
        jdbcTemplate.update(sql, agentParameters(agentId, input));
    }

    public void replaceBindings(
            String agentId,
            String orchestratorVersionId,
            List<SkillVersionBinding> versions,
            List<McpServerBinding> servers) {
        jdbcTemplate.update(
                "DELETE FROM pmg_agent_skill_binding WHERE agent_id = :agentId",
                Map.of("agentId", agentId));
        jdbcTemplate.update(
                "DELETE FROM pmg_agent_mcp_binding WHERE agent_id = :agentId",
                Map.of("agentId", agentId));
        String skillSql = """
                INSERT INTO pmg_agent_skill_binding (
                    id, agent_id, skill_id, skill_version_id, enabled, binding_role
                ) VALUES (
                    :id, :agentId, :skillId, :versionId, TRUE, :bindingRole
                )
                """;
        for (SkillVersionBinding version : versions) {
            jdbcTemplate.update(skillSql, new MapSqlParameterSource()
                    .addValue("id", UUID.randomUUID().toString())
                    .addValue("agentId", agentId)
                    .addValue("skillId", version.skillId())
                    .addValue("versionId", version.id())
                    .addValue(
                            "bindingRole",
                            version.id().equals(orchestratorVersionId)
                                    ? "orchestrator" : "capability"));
        }
        String mcpSql = """
                INSERT INTO pmg_agent_mcp_binding (
                    id, agent_id, mcp_server_id, enabled, tool_allowlist_json
                ) VALUES (
                    :id, :agentId, :serverId, TRUE, :toolAllowlist
                )
                """;
        for (McpServerBinding server : servers) {
            jdbcTemplate.update(mcpSql, new MapSqlParameterSource()
                    .addValue("id", UUID.randomUUID().toString())
                    .addValue("agentId", agentId)
                    .addValue("serverId", server.id())
                    .addValue(
                            "toolAllowlist",
                            jsonColumnMapper.toJson(server.toolAllowlist())));
        }
    }

    private MapSqlParameterSource agentParameters(
            String agentId,
            AgentConfigurationInput input) {
        return new MapSqlParameterSource()
                .addValue("id", agentId)
                .addValue("name", input.name())
                .addValue("description", input.description())
                .addValue("systemPrompt", input.systemPrompt())
                .addValue("modelName", input.modelName().isBlank() ? properties.getLlmModel() : input.modelName())
                .addValue("modelProvider", properties.getLlmFormat())
                .addValue("temperature", input.temperature())
                .addValue("maxIterations", input.maxIterations());
    }

    public record SkillVersionBinding(
            String id,
            String skillId,
            String skillName,
            String skillType,
            int versionNumber) {
    }

    public record McpServerBinding(
            String id,
            String name,
            String status,
            List<String> toolAllowlist) {
    }

    public record SkillMcpRequirement(
            String skillId,
            String mcpServerId,
            String mcpServerName,
            List<String> requiredTools) {
    }
}
