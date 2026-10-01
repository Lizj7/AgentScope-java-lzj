package com.agentscope.platform.persistence;

import com.agentscope.platform.api.dto.McpServerView;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

@Repository
public class McpServerQueryRepository {

    private static final String SELECT_SERVERS = """
            SELECT id, name, display_name, description, transport, command, args_json,
                   url, cwd, env_refs_json, header_env_refs_json, tool_allowlist_json,
                   execution_timeout, status, created_at, updated_at
            FROM pmg_mcp_server
            ORDER BY updated_at DESC
            """;

    private static final String SELECT_SERVER = """
            SELECT id, name, display_name, description, transport, command, args_json,
                   url, cwd, env_refs_json, header_env_refs_json, tool_allowlist_json,
                   execution_timeout, status, created_at, updated_at
            FROM pmg_mcp_server
            WHERE id = ?
            """;

    private final JdbcTemplate jdbcTemplate;

    private final JsonColumnMapper jsonColumnMapper;

    public McpServerQueryRepository(JdbcTemplate jdbcTemplate, JsonColumnMapper jsonColumnMapper) {
        this.jdbcTemplate = jdbcTemplate;
        this.jsonColumnMapper = jsonColumnMapper;
    }

    public List<McpServerView> findAll() {
        return jdbcTemplate.query(SELECT_SERVERS, this::mapServer);
    }

    public Optional<McpServerView> findById(String serverId) {
        return jdbcTemplate.query(SELECT_SERVER, this::mapServer, serverId)
                .stream()
                .findFirst();
    }

    private McpServerView mapServer(ResultSet resultSet, int rowNumber) throws SQLException {
        return new McpServerView(
                resultSet.getString("id"),
                resultSet.getString("name"),
                resultSet.getString("display_name"),
                resultSet.getString("description"),
                resultSet.getString("transport"),
                resultSet.getString("command"),
                jsonColumnMapper.stringList(resultSet.getObject("args_json")),
                resultSet.getString("url"),
                resultSet.getString("cwd"),
                jsonColumnMapper.stringMap(resultSet.getObject("env_refs_json")),
                jsonColumnMapper.stringMap(resultSet.getObject("header_env_refs_json")),
                jsonColumnMapper.stringList(resultSet.getObject("tool_allowlist_json")),
                resultSet.getDouble("execution_timeout"),
                resultSet.getString("status"),
                localDateTime(resultSet, "created_at"),
                localDateTime(resultSet, "updated_at"));
    }

    private static LocalDateTime localDateTime(ResultSet resultSet, String column) throws SQLException {
        java.sql.Timestamp timestamp = resultSet.getTimestamp(column);
        return timestamp == null ? null : timestamp.toLocalDateTime();
    }
}
