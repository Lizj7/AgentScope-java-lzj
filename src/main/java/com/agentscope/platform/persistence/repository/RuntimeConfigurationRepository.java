package com.agentscope.platform.persistence.repository;

import com.agentscope.platform.common.constant.ErrorMessages;
import com.agentscope.platform.common.constant.RecordStatus;
import com.agentscope.platform.common.constant.RuntimeLimits;
import com.agentscope.platform.common.constant.SkillTypes;
import com.agentscope.platform.persistence.entity.PmgAgentEntity;
import com.agentscope.platform.persistence.mapper.JngAgentSessionMapper;
import com.agentscope.platform.persistence.mapper.PmgAgentMapper;
import com.agentscope.platform.persistence.mapper.PmgAgentMcpBindingMapper;
import com.agentscope.platform.persistence.mapper.PmgAgentSkillBindingMapper;
import com.agentscope.platform.persistence.mapper.PmgMcpServerMapper;
import com.agentscope.platform.persistence.mapper.PmgSkillAssetMapper;
import com.agentscope.platform.persistence.mapper.PmgSkillVersionMapper;
import com.agentscope.platform.persistence.support.JsonColumnMapper;
import com.agentscope.platform.persistence.support.QueryParameters;
import com.agentscope.platform.runtime.RuntimeModels.AgentDefinition;
import com.agentscope.platform.runtime.RuntimeModels.McpBinding;
import com.agentscope.platform.runtime.RuntimeModels.SkillAsset;
import com.agentscope.platform.runtime.RuntimeModels.SkillPackage;
import com.agentscope.platform.storage.SkillObjectStorage;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.node.ArrayNode;

import org.springframework.dao.DataRetrievalFailureException;
import org.springframework.stereotype.Repository;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

/** RuntimeConfigurationRepository 持久层聚合适配器，协调 Mapper 结果与业务对象转换。 */
@Repository
@lombok.RequiredArgsConstructor
public class RuntimeConfigurationRepository {

    private final PmgAgentMapper pmgAgentMapper;

    private final JngAgentSessionMapper jngAgentSessionMapper;

    private final PmgAgentSkillBindingMapper pmgAgentSkillBindingMapper;

    private final PmgSkillVersionMapper pmgSkillVersionMapper;

    private final PmgSkillAssetMapper pmgSkillAssetMapper;

    private final PmgAgentMcpBindingMapper pmgAgentMcpBindingMapper;

    private final PmgMcpServerMapper pmgMcpServerMapper;

    private final JsonColumnMapper jsonColumnMapper;

    private final SkillObjectStorage objectStorage;

    /** 查询并返回匹配的业务数据。 */
    public Optional<AgentDefinition> findCurrentAgent(String agentId) {
        List<AgentRow> agents =
                pmgAgentMapper.findCurrentAgent(Map.of("id", agentId)).stream()
                        .map(RuntimeConfigurationRepository::mapAgent)
                        .toList();
        if (agents.isEmpty()) {
            return Optional.empty();
        }
        AgentRow agent = agents.get(0);
        if (!RecordStatus.ACTIVE.equals(agent.status())) {
            throw new DataRetrievalFailureException(ErrorMessages.AGENT_IS_NOT_ACTIVE);
        }
        List<SkillPackage> skills = loadCurrentSkills(agentId);
        List<McpBinding> mcps = loadCurrentMcps(agentId);
        return Optional.of(toDefinition(agent, skills, mcps));
    }

    /** 查询并返回匹配的业务数据。 */
    public AgentDefinition findPinnedAgent(String agentId, JsonNode snapshot) {
        if (!(snapshot instanceof ArrayNode array)) {
            throw new DataRetrievalFailureException(
                    ErrorMessages.SESSION_BINDING_SNAPSHOT_IS_INVALID);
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
                            ErrorMessages.SESSION_SNAPSHOT_CONTAINS_DUPLICATE_AGENT_CONFIGURATION);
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
        AgentRow agent =
                agentEntry == null
                        ? loadLegacyPinnedAgent(agentId)
                        : pinnedAgent(agentId, agentEntry);
        List<SkillPackage> skills = loadSkills(versionIds, entries, true);
        List<McpBinding> mcps = loadMcps(serverIds, entries);
        return toDefinition(agent, skills, mcps);
    }

    /** 查询并返回匹配的业务数据。 */
    public List<SkillPackage> findPinnedSkills(String sessionId) {

        return jngAgentSessionMapper.findPinnedSkills(Map.of("id", sessionId)).stream()
                .map(
                        data ->
                                findPinnedAgent(
                                        data.getAgentId(),
                                        jsonColumnMapper.arrayNode(data.getBindingSnapshotJson())))
                .toList()
                .stream()
                .findFirst()
                .orElseThrow(
                        () ->
                                new DataRetrievalFailureException(
                                        ErrorMessages.AGENT_SESSION_NOT_FOUND))
                .skills();
    }

    /** 处理 bindingSnapshot 对应的业务逻辑。 */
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
            snapshot.add(
                    Map.of(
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

    /** 加载持久化数据并整理为业务对象。 */
    private AgentRow loadLegacyPinnedAgent(String agentId) {
        return pmgAgentMapper.loadLegacyPinnedAgent(Map.of("id", agentId)).stream()
                .map(RuntimeConfigurationRepository::mapAgent)
                .toList()
                .stream()
                .findFirst()
                .orElseThrow(
                        () -> new DataRetrievalFailureException("Pinned Agent no longer exists"));
    }

    /** 处理 pinnedAgent 对应的业务逻辑。 */
    private AgentRow pinnedAgent(String agentId, JsonNode value) {
        String snapshotAgentId = requiredText(value, "agent_id");
        if (!agentId.equals(snapshotAgentId)) {
            throw new DataRetrievalFailureException(ErrorMessages.SESSION_AGENT_SNAPSHOT_MISMATCH);
        }
        JsonNode temperature = value.path("temperature");
        int maxIterations = value.path("max_iterations").asInt();
        if (maxIterations <= 0) {
            throw new DataRetrievalFailureException(
                    ErrorMessages.SESSION_AGENT_SNAPSHOT_HAS_INVALID_MAX_ITERATIONS);
        }
        return new AgentRow(
                snapshotAgentId,
                requiredText(value, "name"),
                requiredText(value, "system_prompt"),
                requiredText(value, "model_name"),
                temperature.isMissingNode() || temperature.isNull() ? null : temperature.asDouble(),
                maxIterations,
                RecordStatus.ACTIVE);
    }

    /** 加载持久化数据并整理为业务对象。 */
    private List<SkillPackage> loadCurrentSkills(String agentId) {

        List<String> ids =
                pmgAgentSkillBindingMapper.loadBoundSkillVersionIds(Map.of("agentId", agentId));
        Map<String, JsonNode> entries = new LinkedHashMap<>();

        pmgAgentSkillBindingMapper
                .loadSkillBindingRoles(Map.of("agentId", agentId))
                .forEach(
                        data -> {
                            entries.put(
                                    "skill:" + data.getSkillVersionId(),
                                    jsonColumnMapper.objectNode(
                                            jsonColumnMapper.toJson(
                                                    Map.of("role", data.getBindingRole()))));
                        });
        return loadSkills(ids, entries, false);
    }

    /** 加载持久化数据并整理为业务对象。 */
    private List<SkillPackage> loadSkills(
            List<String> versionIds, Map<String, JsonNode> entries, boolean pinned) {
        if (versionIds.isEmpty()) {
            return List.of();
        }

        Map<String, SkillRow> rows = new LinkedHashMap<>();
        pmgSkillVersionMapper
                .loadSkills(new QueryParameters("ids", versionIds))
                .forEach(
                        data -> {
                            SkillRow row =
                                    new SkillRow(
                                            data.getId(),
                                            data.getSkillId(),
                                            data.getVersionNo(),
                                            data.getName(),
                                            data.getDescription(),
                                            data.getSkillType(),
                                            data.getMarkdown(),
                                            data.getChecksum(),
                                            data.getStatus());
                            rows.put(row.versionId(), row);
                        });
        Map<String, List<SkillAsset>> assets = loadAssets(versionIds);
        List<SkillPackage> result = new ArrayList<>();
        for (String id : versionIds) {
            SkillRow row = rows.get(id);
            // Only an existing session snapshot may continue using a deleted immutable version.
            if (row == null
                    || !(RecordStatus.PUBLISHED.equals(row.status())
                            || pinned && RecordStatus.DELETED.equals(row.status()))) {
                throw new DataRetrievalFailureException(
                        ErrorMessages.SESSION_SKILL_VERSION_IS_UNAVAILABLE + id);
            }
            JsonNode snapshot = entries.get("skill:" + id);
            String role = requiredText(snapshot, "role");
            if (!Set.of(SkillTypes.ORCHESTRATOR, SkillTypes.CAPABILITY).contains(role)) {
                throw new DataRetrievalFailureException(
                        ErrorMessages.INVALID_SESSION_SKILL_ROLE + role);
            }
            if (snapshot.hasNonNull("skill_id")
                    && !row.skillId().equals(snapshot.path("skill_id").asText())) {
                throw new DataRetrievalFailureException(
                        ErrorMessages.SESSION_SKILL_SNAPSHOT_MISMATCH + id);
            }
            result.add(
                    new SkillPackage(
                            row.skillId(),
                            row.versionId(),
                            row.versionNo(),
                            row.name(),
                            row.description(),
                            role,
                            row.markdown(),
                            row.checksum(),
                            assets.getOrDefault(id, List.of())));
        }
        return List.copyOf(result);
    }

    /** 加载持久化数据并整理为业务对象。 */
    private Map<String, List<SkillAsset>> loadAssets(List<String> versionIds) {

        Map<String, List<SkillAsset>> values = new LinkedHashMap<>();
        pmgSkillAssetMapper
                .loadPinnedAssets(new QueryParameters("ids", versionIds))
                .forEach(
                        data -> {
                            SkillAsset asset =
                                    new SkillAsset(
                                            data.getRelativePath(),
                                            objectStorage.readBytes(
                                                    data.getContent(),
                                                    data.getObjectKey(),
                                                    data.getChecksum()),
                                            data.getChecksum(),
                                            data.getMediaType());
                            values.computeIfAbsent(
                                            data.getSkillVersionId(), ignored -> new ArrayList<>())
                                    .add(asset);
                        });
        return values;
    }

    /** 加载持久化数据并整理为业务对象。 */
    private List<McpBinding> loadCurrentMcps(String agentId) {

        List<String> ids = new ArrayList<>();
        Map<String, JsonNode> entries = new LinkedHashMap<>();
        pmgAgentMcpBindingMapper
                .loadCurrentMcps(Map.of("agentId", agentId))
                .forEach(
                        data -> {
                            String id = data.getMcpServerId();
                            ids.add(id);
                            entries.put(
                                    "mcp:" + id,
                                    jsonColumnMapper.objectNode(
                                            jsonColumnMapper.toJson(
                                                    Map.of(
                                                            "tools",
                                                            jsonColumnMapper.stringList(
                                                                    data
                                                                            .getToolAllowlistJson())))));
                        });
        return loadMcps(ids, entries);
    }

    /** 加载持久化数据并整理为业务对象。 */
    private List<McpBinding> loadMcps(List<String> serverIds, Map<String, JsonNode> entries) {
        if (serverIds.isEmpty()) {
            return List.of();
        }
        boolean fullyPinned =
                serverIds.stream()
                        .map(id -> entries.get("mcp:" + id))
                        .allMatch(value -> value != null && value.has("timeout_seconds"));
        if (fullyPinned) {
            return serverIds.stream().map(id -> pinnedMcp(id, entries.get("mcp:" + id))).toList();
        }

        Map<String, McpBinding> values = new LinkedHashMap<>();
        pmgMcpServerMapper
                .loadMcps(new QueryParameters("ids", serverIds))
                .forEach(
                        data -> {
                            String id = data.getId();
                            if (!RecordStatus.ACTIVE.equals(data.getStatus())) {
                                throw new DataRetrievalFailureException(
                                        ErrorMessages.PINNED_MCP_SERVER_IS_NOT_ACTIVE + id);
                            }
                            List<String> serverTools =
                                    jsonColumnMapper.stringList(data.getToolAllowlistJson());
                            List<String> bindingTools =
                                    stringList(entries.get("mcp:" + id).path("tools"));
                            List<String> effectiveTools =
                                    effectiveAllowlist(serverTools, bindingTools);
                            values.put(
                                    id,
                                    new McpBinding(
                                            id,
                                            data.getName(),
                                            data.getTransport(),
                                            data.getCommand(),
                                            jsonColumnMapper.stringList(data.getArgsJson()),
                                            data.getUrl(),
                                            data.getCwd(),
                                            jsonColumnMapper.stringMap(data.getEnvRefsJson()),
                                            jsonColumnMapper.stringMap(data.getHeaderEnvRefsJson()),
                                            effectiveTools,
                                            data.getExecutionTimeout()));
                        });
        List<McpBinding> ordered = new ArrayList<>();
        for (String id : serverIds) {
            McpBinding value = values.get(id);
            if (value == null) {
                throw new DataRetrievalFailureException(
                        ErrorMessages.SESSION_MCP_SERVER_IS_UNAVAILABLE + id);
            }
            ordered.add(value);
        }
        return List.copyOf(ordered);
    }

    /** 处理 pinnedMcp 对应的业务逻辑。 */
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
                value.path("timeout_seconds").asDouble(RuntimeLimits.DEFAULT_TOOL_TIMEOUT_SECONDS));
    }

    /** 处理 effectiveAllowlist 对应的业务逻辑。 */
    private List<String> effectiveAllowlist(List<String> serverTools, List<String> bindingTools) {
        if (bindingTools.isEmpty()) {
            return List.copyOf(serverTools);
        }
        Set<String> server = new LinkedHashSet<>(serverTools);
        return bindingTools.stream().filter(server::contains).distinct().toList();
    }

    /** 处理 stringList 对应的业务逻辑。 */
    private List<String> stringList(JsonNode node) {
        if (node == null || !node.isArray()) {
            return List.of();
        }
        List<String> result = new ArrayList<>();
        node.forEach(item -> result.add(item.asText()));
        return result;
    }

    /** 处理 stringMap 对应的业务逻辑。 */
    private Map<String, String> stringMap(JsonNode node) {
        if (node == null || !node.isObject()) {
            return Map.of();
        }
        Map<String, String> result = new LinkedHashMap<>();
        node.fields()
                .forEachRemaining(entry -> result.put(entry.getKey(), entry.getValue().asText()));
        return Map.copyOf(result);
    }

    /** 处理 nullableText 对应的业务逻辑。 */
    private String nullableText(JsonNode node, String name) {
        JsonNode value = node.path(name);
        return value.isMissingNode() || value.isNull() ? null : value.asText();
    }

    /** 处理 requiredText 对应的业务逻辑。 */
    private String requiredText(JsonNode node, String name) {
        if (node == null || !node.hasNonNull(name) || node.path(name).asText().isBlank()) {
            throw new DataRetrievalFailureException(
                    ErrorMessages.SESSION_SNAPSHOT_IS_MISSING + name);
        }
        return node.path(name).asText();
    }

    /** 处理 rejectDuplicates 对应的业务逻辑。 */
    private void rejectDuplicates(List<String> ids, String label) {
        if (new HashSet<>(ids).size() != ids.size()) {
            throw new DataRetrievalFailureException(
                    ErrorMessages.SESSION_SNAPSHOT_CONTAINS_DUPLICATE + label);
        }
    }

    /** 转换为目标业务数据格式。 */
    private AgentDefinition toDefinition(
            AgentRow agent, List<SkillPackage> skills, List<McpBinding> mcps) {
        long orchestrators =
                skills.stream()
                        .filter(skill -> SkillTypes.ORCHESTRATOR.equals(skill.role()))
                        .count();
        if (orchestrators != 1) {
            throw new DataRetrievalFailureException(
                    ErrorMessages.AGENT_REQUIRES_EXACTLY_ONE_ORCHESTRATOR_SKILL);
        }
        return new AgentDefinition(
                agent.id(),
                agent.name(),
                agent.systemPrompt(),
                agent.modelName(),
                agent.temperature(),
                agent.maxIterations(),
                List.copyOf(skills),
                List.copyOf(mcps));
    }

    /** 将类型化持久对象转换为业务视图。 */
    private static AgentRow mapAgent(PmgAgentEntity data) {
        return new AgentRow(
                data.getId(),
                data.getName(),
                data.getSystemPrompt(),
                data.getModelName(),
                data.getTemperature(),
                data.getMaxIterations(),
                data.getStatus());
    }

    /** AgentRow 类型，封装当前模块的数据与行为。 */
    private record AgentRow(
            String id,
            String name,
            String systemPrompt,
            String modelName,
            Double temperature,
            int maxIterations,
            String status) {}

    /** SkillRow 类型，封装当前模块的数据与行为。 */
    private record SkillRow(
            String versionId,
            String skillId,
            int versionNo,
            String name,
            String description,
            String skillType,
            String markdown,
            String checksum,
            String status) {}
}
