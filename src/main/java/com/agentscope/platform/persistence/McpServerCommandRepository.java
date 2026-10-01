package com.agentscope.platform.persistence;

import com.agentscope.platform.api.dto.McpServerInput;
import java.util.Map;
import java.util.UUID;
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.stereotype.Repository;

@Repository
public class McpServerCommandRepository {

    private final NamedParameterJdbcTemplate jdbcTemplate;

    private final JsonColumnMapper jsonColumnMapper;

    public McpServerCommandRepository(
            NamedParameterJdbcTemplate jdbcTemplate,
            JsonColumnMapper jsonColumnMapper) {
        this.jdbcTemplate = jdbcTemplate;
        this.jsonColumnMapper = jsonColumnMapper;
    }

    public String insert(McpServerInput input) {
        String id = UUID.randomUUID().toString();
        String sql = """
                INSERT INTO pmg_mcp_server (
                    id, name, display_name, description, transport, command, args_json,
                    url, cwd, env_refs_json, header_env_refs_json, tool_allowlist_json,
                    execution_timeout, status
                ) VALUES (
                    :id, :name, :displayName, :description, :transport, :command, :argsJson,
                    :url, :cwd, :envRefsJson, :headerEnvRefsJson, :toolAllowlistJson,
                    :executionTimeout, :status
                )
                """;
        MapSqlParameterSource parameters = parameters(input).addValue("id", id);
        jdbcTemplate.update(sql, parameters);
        return id;
    }

    public boolean update(String serverId, McpServerInput input) {
        String sql = """
                UPDATE pmg_mcp_server
                SET name = :name,
                    display_name = :displayName,
                    description = :description,
                    transport = :transport,
                    command = :command,
                    args_json = :argsJson,
                    url = :url,
                    cwd = :cwd,
                    env_refs_json = :envRefsJson,
                    header_env_refs_json = :headerEnvRefsJson,
                    tool_allowlist_json = :toolAllowlistJson,
                    execution_timeout = :executionTimeout,
                    status = :status,
                    updated_at = CURRENT_TIMESTAMP
                WHERE id = :id
                """;
        return jdbcTemplate.update(sql, parameters(input).addValue("id", serverId)) == 1;
    }

    private MapSqlParameterSource parameters(McpServerInput input) {
        return new MapSqlParameterSource(Map.ofEntries(
                Map.entry("name", input.name()),
                Map.entry("displayName", input.displayName()),
                Map.entry("description", input.description()),
                Map.entry("transport", input.transport()),
                Map.entry("argsJson", jsonColumnMapper.toJson(input.argsJson())),
                Map.entry("envRefsJson", jsonColumnMapper.toJson(input.envRefsJson())),
                Map.entry(
                        "headerEnvRefsJson",
                        jsonColumnMapper.toJson(input.headerEnvRefsJson())),
                Map.entry(
                        "toolAllowlistJson",
                        jsonColumnMapper.toJson(input.toolAllowlistJson())),
                Map.entry("executionTimeout", input.executionTimeout()),
                Map.entry("status", input.status())))
                .addValue("command", input.command())
                .addValue("url", input.url())
                .addValue("cwd", input.cwd());
    }
}
