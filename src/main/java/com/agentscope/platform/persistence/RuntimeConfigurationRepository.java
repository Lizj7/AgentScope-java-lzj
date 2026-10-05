package com.agentscope.platform.persistence;

import com.agentscope.platform.runtime.RuntimeModels.AgentDefinition;
import com.agentscope.platform.runtime.RuntimeModels.McpBinding;
import com.agentscope.platform.runtime.RuntimeModels.SkillAsset;
import com.agentscope.platform.runtime.RuntimeModels.SkillPackage;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.node.ArrayNode;
import com.agentscope.platform.storage.SkillObjectStorage;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import org.springframework.dao.DataRetrievalFailureException;
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.stereotype.Repository;

@Repository
public class RuntimeConfigurationRepository {

    private static final String SELECT_AGENT = """
            SELECT id, name, system_prompt, model_name, temperature, max_iterations, status
            FROM pmg_agent
            WHERE id = :id
            """;

    private final NamedParameterJdbcTemplate jdbcTemplate;

    private final JsonColumnMapper jsonColumnMapper;

    private final SkillObjectStorage objectStorage;

    public RuntimeConfigurationRepository(
            NamedParameterJdbcTemplate jdbcTemplate,
            JsonColumnMapper jsonColumnMapper,
            SkillObjectStorage objectStorage) {
        this.jdbcTemplate = jdbcTemplate;
        this.jsonColumnMapper = jsonColumnMapper;
        this.objectStorage = objectStorage;
    }

    public Optional<AgentDefinition> findCurrentAgent(String agentId) {
        List<AgentRow> agents = jdbcTemplate.query(
                SELECT_AGENT,
                Map.of("id", agentId),
                RuntimeConfigurationRepository::mapAgent);
        if (agents.isEmpty()) {
            return Optional.empty();
        }
        AgentRow agent = agents.get(0);
        if (!"active".equals(agent.status())) {
            throw new DataRetrievalFailureException("Agent is not active");
        }
        List<SkillPackage> skills = loadCurrentSkills(agentId);
        List<McpBinding> mcps = loadCurrentMcps(agentId);
        return Optional.of(toDefinition(agent, skills, mcps));
    }

    public AgentDefinition findPinnedAgent(String agentId, JsonNode snapshot) {
        if (!(snapshot instanceof ArrayNode array)) {
            throw new DataRetrievalFailureException("Session binding snapshot is invalid");
        }
        List<String> versionIds = new ArrayList<>();
        List<String> serverIds = new ArrayList<>();
        Map<String, JsonNode> entries = new LinkedHashMap<>();
        JsonNode agentEntry = null;
        for (JsonNode item : array) {
            String type = item.path("type").asText();
            if ("agent".equals(type)) {
                if (agentEntry != null) {
                    throw new DataRetrievalFailureException(
                            "Session snapshot contains duplicate Agent configuration");
                }
                agentEntry = item;
            } else if ("skill".equals(type)) {
                String id = requiredText(item, "skill_version_id");
                versionIds.add(id);
                entries.put("skill:" + id, item);
            } else if ("mcp".equals(type)) {
                String id = requiredText(item, "mcp_server_id");
                serverIds.add(id);
                entries.put("mcp:" + id, item);
            }
        }
        rejectDuplicates(versionIds, "SKILL versions");
        rejectDuplicates(serverIds, "MCP servers");
        AgentRow agent = agentEntry == null
                ? loadLegacyPinnedAgent(agentId)
                : pinnedAgent(agentId, agentEntry);
        List<SkillPackage> skills = loadSkills(versionIds, entries, true);
        List<McpBinding> mcps = loadMcps(serverIds, entries);
        return toDefinition(agent, skills, mcps);
    }

    public List<SkillPackage> findPinnedSkills(String sessionId) {
        String sql = """
                SELECT agent_id, binding_snapshot_json
                FROM jng_agent_session
                WHERE id = :id
                """;
        return jdbcTemplate.query(
                        sql,
                        Map.of("id", sessionId),
                        (resultSet, rowNumber) -> findPinnedAgent(
                                resultSet.getString("agent_id"),
                                jsonColumnMapper.arrayNode(
                                        resultSet.getObject("binding_snapshot_json"))))
                .stream()
                .findFirst()
                .orElseThrow(() -> new DataRetrievalFailureException("Agent session not found"))
                .skills();
    }

    public List<Map<String, Object>> bindingSnapshot(AgentDefinition definition) {
        List<Map<String, Object>> snapshot = new ArrayList<>();
        Map<String, Object> agent = new LinkedHashMap<>();
        agent.put("type", "agent");
        agent.put("agent_id", definition.id());
        agent.put("name", definition.name());
        agent.put("system_prompt", definition.systemPrompt());
        agent.put("model_name", definition.modelName());
        agent.put("temperature", definition.temperature());
        agent.put("max_iterations", definition.maxIterations());
        snapshot.add(agent);
        for (SkillPackage skill : definition.skills()) {
            snapshot.add(Map.of(
                    "type", "skill",
                    "skill_id", skill.skillId(),
                    "skill_version_id", skill.versionId(),
                    "role", skill.role(),
                    "name", skill.name(),
                    "version_no", skill.versionNo()));
        }
        for (McpBinding mcp : definition.mcps()) {
            Map<String, Object> value = new LinkedHashMap<>();
            value.put("type", "mcp");
            value.put("mcp_server_id", mcp.serverId());
            value.put("name", mcp.name());
            value.put("transport", mcp.transport());
            value.put("tools", mcp.enabledTools());
            value.put("command", mcp.command());
            value.put("args", mcp.arguments());
            value.put("url", mcp.url());
            value.put("cwd", mcp.workingDirectory());
            value.put("env_refs", mcp.environmentReferences());
            value.put("header_env_refs", mcp.headerEnvironmentReferences());
            value.put("timeout_seconds", mcp.timeoutSeconds());
            snapshot.add(value);
        }
        return snapshot;
    }

    private AgentRow loadLegacyPinnedAgent(String agentId) {
        return jdbcTemplate.query(
                        SELECT_AGENT,
                        Map.of("id", agentId),
                        RuntimeConfigurationRepository::mapAgent)
                .stream()
                .findFirst()
                .orElseThrow(() -> new DataRetrievalFailureException(
                        "Pinned Agent no longer exists"));
    }

    private AgentRow pinnedAgent(String agentId, JsonNode value) {
        String snapshotAgentId = requiredText(value, "agent_id");
        if (!agentId.equals(snapshotAgentId)) {
            throw new DataRetrievalFailureException("Session Agent snapshot mismatch");
        }
        JsonNode temperature = value.path("temperature");
        int maxIterations = value.path("max_iterations").asInt();
        if (maxIterations <= 0) {
            throw new DataRetrievalFailureException(
                    "Session Agent snapshot has invalid max_iterations");
        }
        return new AgentRow(
                snapshotAgentId,
                requiredText(value, "name"),
                requiredText(value, "system_prompt"),
                requiredText(value, "model_name"),
                temperature.isMissingNode() || temperature.isNull()
                        ? null
                        : temperature.asDouble(),
                maxIterations,
                "active");
    }

    private List<SkillPackage> loadCurrentSkills(String agentId) {
        String sql = """
                SELECT binding.skill_version_id
                FROM pmg_agent_skill_binding binding
                WHERE binding.agent_id = :agentId AND binding.enabled = TRUE
                ORDER BY CASE binding.binding_role WHEN 'orchestrator' THEN 0 ELSE 1 END, binding.id
                """;
        List<String> ids = jdbcTemplate.queryForList(
                sql,
                Map.of("agentId", agentId),
                String.class);
        Map<String, JsonNode> entries = new LinkedHashMap<>();
        String roleSql = """
                SELECT skill_version_id, binding_role
                FROM pmg_agent_skill_binding
                WHERE agent_id = :agentId AND enabled = TRUE
                """;
        jdbcTemplate.query(roleSql, Map.of("agentId", agentId), resultSet -> {
            entries.put(
                    "skill:" + resultSet.getString("skill_version_id"),
                    jsonColumnMapper.objectNode(jsonColumnMapper.toJson(Map.of(
                            "role", resultSet.getString("binding_role")))));
        });
        return loadSkills(ids, entries, false);
    }

    private List<SkillPackage> loadSkills(
            List<String> versionIds,
            Map<String, JsonNode> entries, boolean pinned) {
        if (versionIds.isEmpty()) {
            return List.of();
        }
        String sql = """
                SELECT version.id, version.skill_id, version.version_no, version.markdown,
                       version.checksum, version.status, skill.name, skill.description,
                       skill.skill_type
                FROM pmg_skill_version version
                JOIN pmg_skill skill ON skill.id = version.skill_id
                WHERE version.id IN (:ids)
                """;
        Map<String, SkillRow> rows = new LinkedHashMap<>();
        jdbcTemplate.query(sql, new MapSqlParameterSource("ids", versionIds), resultSet -> {
            SkillRow row = new SkillRow(
                    resultSet.getString("id"),
                    resultSet.getString("skill_id"),
                    resultSet.getInt("version_no"),
                    resultSet.getString("name"),
                    resultSet.getString("description"),
                    resultSet.getString("skill_type"),
                    resultSet.getString("markdown"),
                    resultSet.getString("checksum"),
                    resultSet.getString("status"));
            rows.put(row.versionId(), row);
        });
        Map<String, List<SkillAsset>> assets = loadAssets(versionIds);
        List<SkillPackage> result = new ArrayList<>();
        for (String id : versionIds) {
            SkillRow row = rows.get(id);
            // Only an existing session snapshot may continue using a deleted immutable version.
            if (row == null || !("published".equals(row.status()) || pinned && "deleted".equals(row.status()))) {
                throw new DataRetrievalFailureException("Session SKILL version is unavailable: " + id);
            }
            JsonNode snapshot = entries.get("skill:" + id);
            String role = requiredText(snapshot, "role");
            if (!Set.of("orchestrator", "capability").contains(role)) {
                throw new DataRetrievalFailureException("Invalid session SKILL role: " + role);
            }
            if (snapshot.hasNonNull("skill_id")
                    && !row.skillId().equals(snapshot.path("skill_id").asText())) {
                throw new DataRetrievalFailureException("Session SKILL snapshot mismatch: " + id);
            }
            result.add(new SkillPackage(
                    row.skillId(), row.versionId(), row.versionNo(), row.name(), row.description(),
                    role, row.markdown(), row.checksum(), assets.getOrDefault(id, List.of())));
        }
        return List.copyOf(result);
    }

    private Map<String, List<SkillAsset>> loadAssets(List<String> versionIds) {
        String sql = """
                SELECT skill_version_id, relative_path, content, checksum, object_key, media_type
                FROM pmg_skill_asset
                WHERE skill_version_id IN (:ids)
                ORDER BY skill_version_id, relative_path
                """;
        Map<String, List<SkillAsset>> values = new LinkedHashMap<>();
        jdbcTemplate.query(sql, new MapSqlParameterSource("ids", versionIds), resultSet -> {
            SkillAsset asset = new SkillAsset(
                    resultSet.getString("relative_path"),
                    objectStorage.readBytes(resultSet.getString("content"),
                            resultSet.getString("object_key"), resultSet.getString("checksum")),
                    resultSet.getString("checksum"), resultSet.getString("media_type"));
            values.computeIfAbsent(resultSet.getString("skill_version_id"), ignored -> new ArrayList<>())
                    .add(asset);
        });
        return values;
    }

    private List<McpBinding> loadCurrentMcps(String agentId) {
        String sql = """
                SELECT binding.mcp_server_id, binding.tool_allowlist_json
                FROM pmg_agent_mcp_binding binding
                WHERE binding.agent_id = :agentId AND binding.enabled = TRUE
                ORDER BY binding.id
                """;
        List<String> ids = new ArrayList<>();
        Map<String, JsonNode> entries = new LinkedHashMap<>();
        jdbcTemplate.query(sql, Map.of("agentId", agentId), resultSet -> {
            String id = resultSet.getString("mcp_server_id");
            ids.add(id);
            entries.put(
                    "mcp:" + id,
                    jsonColumnMapper.objectNode(jsonColumnMapper.toJson(Map.of(
                            "tools",
                            jsonColumnMapper.stringList(resultSet.getObject("tool_allowlist_json"))))));
        });
        return loadMcps(ids, entries);
    }

    private List<McpBinding> loadMcps(
            List<String> serverIds,
            Map<String, JsonNode> entries) {
        if (serverIds.isEmpty()) {
            return List.of();
        }
        boolean fullyPinned = serverIds.stream()
                .map(id -> entries.get("mcp:" + id))
                .allMatch(value -> value != null && value.has("timeout_seconds"));
        if (fullyPinned) {
            return serverIds.stream().map(id -> pinnedMcp(id, entries.get("mcp:" + id))).toList();
        }
        String sql = """
                SELECT id, name, transport, command, args_json, url, cwd, env_refs_json,
                       header_env_refs_json, tool_allowlist_json, execution_timeout, status
                FROM pmg_mcp_server
                WHERE id IN (:ids)
                """;
        Map<String, McpBinding> values = new LinkedHashMap<>();
        jdbcTemplate.query(sql, new MapSqlParameterSource("ids", serverIds), resultSet -> {
            String id = resultSet.getString("id");
            if (!"active".equals(resultSet.getString("status"))) {
                throw new DataRetrievalFailureException("Pinned MCP server is not active: " + id);
            }
            List<String> serverTools = jsonColumnMapper.stringList(
                    resultSet.getObject("tool_allowlist_json"));
            List<String> bindingTools = stringList(entries.get("mcp:" + id).path("tools"));
            List<String> effectiveTools = effectiveAllowlist(serverTools, bindingTools);
            values.put(id, new McpBinding(
                    id,
                    resultSet.getString("name"),
                    resultSet.getString("transport"),
                    resultSet.getString("command"),
                    jsonColumnMapper.stringList(resultSet.getObject("args_json")),
                    resultSet.getString("url"),
                    resultSet.getString("cwd"),
                    jsonColumnMapper.stringMap(resultSet.getObject("env_refs_json")),
                    jsonColumnMapper.stringMap(resultSet.getObject("header_env_refs_json")),
                    effectiveTools,
                    resultSet.getDouble("execution_timeout")));
        });
        List<McpBinding> ordered = new ArrayList<>();
        for (String id : serverIds) {
            McpBinding value = values.get(id);
            if (value == null) {
                throw new DataRetrievalFailureException("Session MCP server is unavailable: " + id);
            }
            ordered.add(value);
        }
        return List.copyOf(ordered);
    }

    private McpBinding pinnedMcp(String serverId, JsonNode value) {
        return new McpBinding(
                serverId,
                requiredText(value, "name"),
                requiredText(value, "transport"),
                nullableText(value, "command"),
                stringList(value.path("args")),
                nullableText(value, "url"),
                nullableText(value, "cwd"),
                stringMap(value.path("env_refs")),
                stringMap(value.path("header_env_refs")),
                stringList(value.path("tools")),
                value.path("timeout_seconds").asDouble(30.0));
    }

    private List<String> effectiveAllowlist(List<String> serverTools, List<String> bindingTools) {
        if (bindingTools.isEmpty()) {
            return List.copyOf(serverTools);
        }
        Set<String> server = new LinkedHashSet<>(serverTools);
        return bindingTools.stream().filter(server::contains).distinct().toList();
    }

    private List<String> stringList(JsonNode node) {
        if (node == null || !node.isArray()) {
            return List.of();
        }
        List<String> result = new ArrayList<>();
        node.forEach(item -> result.add(item.asText()));
        return result;
    }

    private Map<String, String> stringMap(JsonNode node) {
        if (node == null || !node.isObject()) {
            return Map.of();
        }
        Map<String, String> result = new LinkedHashMap<>();
        node.fields().forEachRemaining(entry -> result.put(entry.getKey(), entry.getValue().asText()));
        return Map.copyOf(result);
    }

    private String nullableText(JsonNode node, String name) {
        JsonNode value = node.path(name);
        return value.isMissingNode() || value.isNull() ? null : value.asText();
    }

    private String requiredText(JsonNode node, String name) {
        if (node == null || !node.hasNonNull(name) || node.path(name).asText().isBlank()) {
            throw new DataRetrievalFailureException("Session snapshot is missing " + name);
        }
        return node.path(name).asText();
    }

    private void rejectDuplicates(List<String> ids, String label) {
        if (new HashSet<>(ids).size() != ids.size()) {
            throw new DataRetrievalFailureException("Session snapshot contains duplicate " + label);
        }
    }

    private AgentDefinition toDefinition(
            AgentRow agent,
            List<SkillPackage> skills,
            List<McpBinding> mcps) {
        long orchestrators = skills.stream().filter(skill -> "orchestrator".equals(skill.role())).count();
        if (orchestrators != 1) {
            throw new DataRetrievalFailureException("Agent requires exactly one orchestrator SKILL");
        }
        return new AgentDefinition(
                agent.id(), agent.name(), agent.systemPrompt(), agent.modelName(), agent.temperature(),
                agent.maxIterations(), List.copyOf(skills), List.copyOf(mcps));
    }

    private static AgentRow mapAgent(ResultSet resultSet, int rowNumber) throws SQLException {
        return new AgentRow(
                resultSet.getString("id"),
                resultSet.getString("name"),
                resultSet.getString("system_prompt"),
                resultSet.getString("model_name"),
                resultSet.getObject("temperature", Double.class),
                resultSet.getInt("max_iterations"),
                resultSet.getString("status"));
    }

    private record AgentRow(
            String id,
            String name,
            String systemPrompt,
            String modelName,
            Double temperature,
            int maxIterations,
            String status) {
    }

    private record SkillRow(
            String versionId,
            String skillId,
            int versionNo,
            String name,
            String description,
            String skillType,
            String markdown,
            String checksum,
            String status) {
    }
}
