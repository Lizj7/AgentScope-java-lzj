package com.agentscope.platform.persistence;

import com.agentscope.platform.api.dto.AgentViews.AgentBindingView;
import com.agentscope.platform.api.dto.AgentViews.AgentMcpBindingView;
import com.agentscope.platform.api.dto.AgentViews.AgentView;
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
public class AgentQueryRepository {

    private static final String SELECT_AGENTS = """
            SELECT id, name, description, system_prompt, model_provider, model_name,
                   temperature, max_iterations, status, created_at, updated_at
            FROM pmg_agent
            ORDER BY updated_at DESC
            """;

    private static final String SELECT_AGENT = """
            SELECT id, name, description, system_prompt, model_provider, model_name,
                   temperature, max_iterations, status, created_at, updated_at
            FROM pmg_agent
            WHERE id = :id
            """;

    private final NamedParameterJdbcTemplate jdbcTemplate;

    private final JsonColumnMapper jsonColumnMapper;

    public AgentQueryRepository(
            NamedParameterJdbcTemplate jdbcTemplate,
            JsonColumnMapper jsonColumnMapper) {
        this.jdbcTemplate = jdbcTemplate;
        this.jsonColumnMapper = jsonColumnMapper;
    }

    public List<AgentView> findAll() {
        List<AgentRow> rows = jdbcTemplate.query(SELECT_AGENTS, AgentQueryRepository::mapAgentRow);
        return loadAggregates(rows);
    }

    public Optional<AgentView> findById(String agentId) {
        List<AgentRow> rows = jdbcTemplate.query(
                SELECT_AGENT,
                Map.of("id", agentId),
                AgentQueryRepository::mapAgentRow);
        return loadAggregates(rows).stream().findFirst();
    }

    private List<AgentView> loadAggregates(List<AgentRow> rows) {
        if (rows.isEmpty()) {
            return List.of();
        }
        List<String> agentIds = rows.stream().map(AgentRow::id).toList();
        Map<String, List<AgentBindingView>> bindings = loadSkillBindings(agentIds);
        Map<String, List<AgentMcpBindingView>> mcpBindings = loadMcpBindings(agentIds);
        return rows.stream()
                .map(row -> new AgentView(
                        row.id(),
                        row.name(),
                        row.description(),
                        row.systemPrompt(),
                        row.modelProvider(),
                        row.modelName(),
                        row.temperature(),
                        row.maxIterations(),
                        row.status(),
                        row.createdAt(),
                        row.updatedAt(),
                        bindings.getOrDefault(row.id(), List.of()),
                        mcpBindings.getOrDefault(row.id(), List.of())))
                .toList();
    }

    private Map<String, List<AgentBindingView>> loadSkillBindings(List<String> agentIds) {
        String sql = """
                SELECT binding.agent_id, binding.id, binding.skill_id, binding.skill_version_id,
                       binding.enabled, binding.binding_role, skill.skill_type,
                       skill.name AS skill_name, skill.display_name AS skill_display_name,
                       version.version_no
                FROM pmg_agent_skill_binding binding
                JOIN pmg_skill skill ON skill.id = binding.skill_id
                JOIN pmg_skill_version version ON version.id = binding.skill_version_id
                WHERE binding.agent_id IN (:agentIds)
                ORDER BY binding.agent_id, binding.binding_role DESC, skill.name
                """;
        Map<String, List<AgentBindingView>> result = new LinkedHashMap<>();
        jdbcTemplate.query(sql, new MapSqlParameterSource("agentIds", agentIds), resultSet -> {
            AgentBindingView binding = new AgentBindingView(
                    resultSet.getString("id"),
                    resultSet.getString("skill_id"),
                    resultSet.getString("skill_version_id"),
                    resultSet.getBoolean("enabled"),
                    resultSet.getString("binding_role"),
                    resultSet.getString("skill_type"),
                    resultSet.getString("skill_name"),
                    resultSet.getString("skill_display_name"),
                    resultSet.getInt("version_no"));
            result.computeIfAbsent(resultSet.getString("agent_id"), ignored -> new ArrayList<>())
                    .add(binding);
        });
        return result;
    }

    private Map<String, List<AgentMcpBindingView>> loadMcpBindings(List<String> agentIds) {
        String sql = """
                SELECT binding.agent_id, binding.id, binding.mcp_server_id, binding.enabled,
                       binding.tool_allowlist_json, server.name AS mcp_server_name,
                       server.display_name AS mcp_server_display_name, server.transport
                FROM pmg_agent_mcp_binding binding
                JOIN pmg_mcp_server server ON server.id = binding.mcp_server_id
                WHERE binding.agent_id IN (:agentIds)
                ORDER BY binding.agent_id, server.name
                """;
        Map<String, List<AgentMcpBindingView>> result = new LinkedHashMap<>();
        jdbcTemplate.query(sql, new MapSqlParameterSource("agentIds", agentIds), resultSet -> {
            AgentMcpBindingView binding = new AgentMcpBindingView(
                    resultSet.getString("id"),
                    resultSet.getString("mcp_server_id"),
                    resultSet.getString("mcp_server_name"),
                    resultSet.getString("mcp_server_display_name"),
                    resultSet.getString("transport"),
                    resultSet.getBoolean("enabled"),
                    jsonColumnMapper.stringList(resultSet.getObject("tool_allowlist_json")));
            result.computeIfAbsent(resultSet.getString("agent_id"), ignored -> new ArrayList<>())
                    .add(binding);
        });
        return result;
    }

    private static AgentRow mapAgentRow(ResultSet resultSet, int rowNumber) throws SQLException {
        java.sql.Timestamp createdAt = resultSet.getTimestamp("created_at");
        java.sql.Timestamp updatedAt = resultSet.getTimestamp("updated_at");
        return new AgentRow(
                resultSet.getString("id"),
                resultSet.getString("name"),
                resultSet.getString("description"),
                resultSet.getString("system_prompt"),
                resultSet.getString("model_provider"),
                resultSet.getString("model_name"),
                resultSet.getObject("temperature", Double.class),
                resultSet.getInt("max_iterations"),
                resultSet.getString("status"),
                createdAt == null ? null : createdAt.toLocalDateTime(),
                updatedAt == null ? null : updatedAt.toLocalDateTime());
    }

    private record AgentRow(
            String id,
            String name,
            String description,
            String systemPrompt,
            String modelProvider,
            String modelName,
            Double temperature,
            int maxIterations,
            String status,
            LocalDateTime createdAt,
            LocalDateTime updatedAt) {
    }
}
