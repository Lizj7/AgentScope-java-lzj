package com.hzbank.risk.newsagent.repository.platform;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.hzbank.risk.newsagent.common.platform.constant.ErrorMessages;
import com.hzbank.risk.newsagent.common.platform.constant.RecordStatus;
import com.hzbank.risk.newsagent.common.platform.constant.RuntimeLimits;
import com.hzbank.risk.newsagent.common.platform.constant.SkillTypes;
import com.hzbank.risk.newsagent.entity.platform.JngAgentSessionEntity;
import com.hzbank.risk.newsagent.entity.platform.PmgAgentEntity;
import com.hzbank.risk.newsagent.entity.platform.PmgAgentMcpBindingEntity;
import com.hzbank.risk.newsagent.entity.platform.PmgAgentSkillBindingEntity;
import com.hzbank.risk.newsagent.entity.platform.PmgMcpServerEntity;
import com.hzbank.risk.newsagent.entity.platform.PmgSkillAssetEntity;
import com.hzbank.risk.newsagent.mapper.platform.JngAgentSessionMapper;
import com.hzbank.risk.newsagent.mapper.platform.PmgAgentMapper;
import com.hzbank.risk.newsagent.mapper.platform.PmgAgentMcpBindingMapper;
import com.hzbank.risk.newsagent.mapper.platform.PmgAgentSkillBindingMapper;
import com.hzbank.risk.newsagent.mapper.platform.PmgMcpServerMapper;
import com.hzbank.risk.newsagent.mapper.platform.PmgSkillAssetMapper;
import com.hzbank.risk.newsagent.mapper.platform.PmgSkillVersionMapper;
import com.hzbank.risk.newsagent.mapper.platform.projection.PinnedSkillProjection;
import com.hzbank.risk.newsagent.mapper.platform.support.JsonColumnMapper;
import com.hzbank.risk.newsagent.runtime.RuntimeModels.AgentDefinition;
import com.hzbank.risk.newsagent.runtime.RuntimeModels.McpBinding;
import com.hzbank.risk.newsagent.runtime.RuntimeModels.SkillAsset;
import com.hzbank.risk.newsagent.runtime.RuntimeModels.SkillPackage;
import com.hzbank.risk.newsagent.storage.SkillObjectStorage;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.node.ArrayNode;

import org.springframework.dao.DataRetrievalFailureException;
import org.springframework.stereotype.Repository;

import java.util.ArrayList;
import java.util.HashMap;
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

    /** 总控画像请求级缓存（仅在 {@link #openOrchestratorProfileScope()} 作用域内生效）。 */
    private static final ThreadLocal<Map<String, Optional<AgentOrchestratorProfile>>>
            REQUEST_PROFILE_CACHE = new ThreadLocal<>();

    /** 总控画像请求级缓存作用域，关闭时清理当前线程缓存。 */
    public static final class OrchestratorProfileScope implements AutoCloseable {

        private final boolean owner;

        /** 创建作用域实例，仅最外层作用域在关闭时清理线程缓存。 */
        private OrchestratorProfileScope(boolean owner) {
            this.owner = owner;
        }

        /** 最外层作用域关闭时移除当前线程缓存。 */
        @Override
        public void close() {
            if (owner) {
                REQUEST_PROFILE_CACHE.remove();
            }
        }
    }

    /** 查询当前活跃智能体的完整运行时定义。 */
    public Optional<AgentDefinition> findCurrentAgent(String agentId) {
        PmgAgentEntity entity = pmgAgentMapper.selectById(agentId);
        if (entity == null) {
            return Optional.empty();
        }
        AgentRow agent = mapAgent(entity);
        if (!RecordStatus.ACTIVE.equals(agent.status())) {
            throw new DataRetrievalFailureException(ErrorMessages.AGENT_IS_NOT_ACTIVE);
        }
        List<SkillPackage> skills = loadCurrentSkills(agentId);
        List<McpBinding> mcps = loadCurrentMcps(agentId);
        return Optional.of(toDefinition(agent, skills, mcps));
    }

    /**
     * 轻量查询活跃智能体的基础说明与总控 orchestrator SKILL 元数据（不加载附件资产与 MCP 绑定），
     * 供入口前置准入门禁与上下文隔离策略复用。
     */
    public Optional<AgentOrchestratorProfile> findOrchestratorProfile(String agentId) {
        if (agentId == null || agentId.isBlank()) {
            return Optional.empty();
        }
        Map<String, Optional<AgentOrchestratorProfile>> requestCache =
                REQUEST_PROFILE_CACHE.get();
        if (requestCache == null) {
            return loadOrchestratorProfile(agentId);
        }
        // 同一请求作用域内（门禁判定与任务输入构造）复用首次查询结果，避免重复查库
        Optional<AgentOrchestratorProfile> cached = requestCache.get(agentId);
        if (cached != null) {
            return cached;
        }
        Optional<AgentOrchestratorProfile> loaded = loadOrchestratorProfile(agentId);
        requestCache.put(agentId, loaded);
        return loaded;
    }

    /**
     * 开启当前线程的总控画像请求级缓存作用域，须配合 try-with-resources 使用并在请求结束时关闭；
     * 嵌套开启时仅最外层作用域负责清理，避免线程池复用线程时残留缓存。
     */
    public static OrchestratorProfileScope openOrchestratorProfileScope() {
        if (REQUEST_PROFILE_CACHE.get() != null) {
            return new OrchestratorProfileScope(false);
        }
        REQUEST_PROFILE_CACHE.set(new HashMap<>());
        return new OrchestratorProfileScope(true);
    }

    /** 实际查库加载活跃智能体的总控 orchestrator SKILL 画像（三次轻量查询）。 */
    private Optional<AgentOrchestratorProfile> loadOrchestratorProfile(String agentId) {
        PmgAgentEntity entity = pmgAgentMapper.selectById(agentId);
        if (entity == null || !RecordStatus.ACTIVE.equals(entity.getStatus())) {
            return Optional.empty();
        }
        PmgAgentSkillBindingEntity binding =
                pmgAgentSkillBindingMapper.selectOne(
                        new LambdaQueryWrapper<PmgAgentSkillBindingEntity>()
                                .select(PmgAgentSkillBindingEntity::getSkillVersionId)
                                .eq(PmgAgentSkillBindingEntity::getAgentId, agentId)
                                .eq(
                                        PmgAgentSkillBindingEntity::getBindingRole,
                                        SkillTypes.ORCHESTRATOR)
                                .eq(PmgAgentSkillBindingEntity::getEnabled, Boolean.TRUE)
                                .last("LIMIT 1"));
        if (binding == null
                || binding.getSkillVersionId() == null
                || binding.getSkillVersionId().isBlank()) {
            return Optional.empty();
        }
        List<PinnedSkillProjection> rows =
                pmgSkillVersionMapper.loadPinnedSkillsByVersionIds(
                        List.of(binding.getSkillVersionId()));
        if (rows == null || rows.isEmpty()) {
            return Optional.empty();
        }
        PinnedSkillProjection skill = rows.get(0);
        if (skill == null || !RecordStatus.PUBLISHED.equals(skill.getStatus())) {
            return Optional.empty();
        }
        return Optional.of(
                new AgentOrchestratorProfile(
                        entity.getId(),
                        entity.getName(),
                        entity.getDescription(),
                        skill.getName(),
                        skill.getDescription(),
                        skill.getMarkdown()));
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

    /** 查询历史会话快照中固定的 SKILL 包列表。 */
    public List<SkillPackage> findPinnedSkills(String sessionId) {
        JngAgentSessionEntity entity =
                jngAgentSessionMapper.selectOne(
                        new LambdaQueryWrapper<JngAgentSessionEntity>()
                                .select(
                                        JngAgentSessionEntity::getAgentId,
                                        JngAgentSessionEntity::getBindingSnapshotJson)
                                .eq(JngAgentSessionEntity::getId, sessionId));
        if (entity == null) {
            throw new DataRetrievalFailureException(ErrorMessages.AGENT_SESSION_NOT_FOUND);
        }
        return findPinnedAgent(
                        entity.getAgentId(),
                        jsonColumnMapper.arrayNode(entity.getBindingSnapshotJson()))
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

    /** 加载旧版未固化 agent 配置快照时的智能体基础信息。 */
    private AgentRow loadLegacyPinnedAgent(String agentId) {
        PmgAgentEntity entity = pmgAgentMapper.selectById(agentId);
        if (entity == null) {
            throw new DataRetrievalFailureException("Pinned Agent no longer exists");
        }
        return mapAgent(entity);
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

    /** 加载智能体当前绑定的全部 SKILL 包。 */
    private List<SkillPackage> loadCurrentSkills(String agentId) {
        List<String> ids = pmgAgentSkillBindingMapper.loadBoundSkillVersionIds(agentId);
        Map<String, JsonNode> entries = new LinkedHashMap<>();

        pmgAgentSkillBindingMapper
                .selectList(
                        new LambdaQueryWrapper<PmgAgentSkillBindingEntity>()
                                .select(
                                        PmgAgentSkillBindingEntity::getSkillVersionId,
                                        PmgAgentSkillBindingEntity::getBindingRole)
                                .eq(PmgAgentSkillBindingEntity::getAgentId, agentId)
                                .eq(PmgAgentSkillBindingEntity::getEnabled, Boolean.TRUE))
                .forEach(
                        data ->
                                entries.put(
                                        "skill:" + data.getSkillVersionId(),
                                        jsonColumnMapper.objectNode(
                                                jsonColumnMapper.toJson(
                                                        Map.of("role", data.getBindingRole())))));
        return loadSkills(ids, entries, false);
    }

    /** 加载指定版本集合对应的 SKILL 包与附件资产。 */
    private List<SkillPackage> loadSkills(
            List<String> versionIds, Map<String, JsonNode> entries, boolean pinned) {
        if (versionIds.isEmpty()) {
            return List.of();
        }

        Map<String, SkillRow> rows = new LinkedHashMap<>();
        pmgSkillVersionMapper
                .loadPinnedSkillsByVersionIds(versionIds)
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

    /** 批量加载 SKILL 版本的附件资产。 */
    private Map<String, List<SkillAsset>> loadAssets(List<String> versionIds) {
        Map<String, List<SkillAsset>> values = new LinkedHashMap<>();
        pmgSkillAssetMapper
                .selectList(
                        new LambdaQueryWrapper<PmgSkillAssetEntity>()
                                .select(
                                        PmgSkillAssetEntity::getSkillVersionId,
                                        PmgSkillAssetEntity::getRelativePath,
                                        PmgSkillAssetEntity::getContent,
                                        PmgSkillAssetEntity::getChecksum,
                                        PmgSkillAssetEntity::getObjectKey,
                                        PmgSkillAssetEntity::getMediaType)
                                .in(PmgSkillAssetEntity::getSkillVersionId, versionIds)
                                .orderByAsc(PmgSkillAssetEntity::getSkillVersionId)
                                .orderByAsc(PmgSkillAssetEntity::getRelativePath))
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

    /** 加载智能体当前绑定的 MCP 服务列表。 */
    private List<McpBinding> loadCurrentMcps(String agentId) {
        List<String> ids = new ArrayList<>();
        Map<String, JsonNode> entries = new LinkedHashMap<>();
        pmgAgentMcpBindingMapper
                .selectList(
                        new LambdaQueryWrapper<PmgAgentMcpBindingEntity>()
                                .select(
                                        PmgAgentMcpBindingEntity::getMcpServerId,
                                        PmgAgentMcpBindingEntity::getToolAllowlistJson)
                                .eq(PmgAgentMcpBindingEntity::getAgentId, agentId)
                                .eq(PmgAgentMcpBindingEntity::getEnabled, Boolean.TRUE)
                                .orderByAsc(PmgAgentMcpBindingEntity::getId))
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

    /** 加载指定 MCP 服务 ID 列表对应的运行时绑定配置。 */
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
                .selectList(
                        new LambdaQueryWrapper<PmgMcpServerEntity>()
                                .in(PmgMcpServerEntity::getId, serverIds))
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

    /** 智能体基础说明与总控 SKILL 轻量摘要（供入口准入门禁与上下文隔离判定复用）。 */
    public record AgentOrchestratorProfile(
            String agentId,
            String agentName,
            String agentDescription,
            String orchestratorSkillName,
            String orchestratorSkillDescription,
            String orchestratorMarkdown) {}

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
