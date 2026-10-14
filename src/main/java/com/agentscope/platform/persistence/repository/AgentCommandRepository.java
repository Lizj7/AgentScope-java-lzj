package com.agentscope.platform.persistence.repository;

import com.agentscope.platform.common.constant.SkillTypes;
import com.agentscope.platform.config.PlatformProperties;
import com.agentscope.platform.dto.AgentRequests.AgentConfigurationInput;
import com.agentscope.platform.persistence.mapper.PmgAgentMapper;
import com.agentscope.platform.persistence.mapper.PmgAgentMcpBindingMapper;
import com.agentscope.platform.persistence.mapper.PmgAgentSkillBindingMapper;
import com.agentscope.platform.persistence.mapper.PmgMcpServerMapper;
import com.agentscope.platform.persistence.mapper.PmgSkillMapper;
import com.agentscope.platform.persistence.mapper.PmgSkillMcpRequirementMapper;
import com.agentscope.platform.persistence.mapper.PmgSkillVersionMapper;
import com.agentscope.platform.persistence.support.JsonColumnMapper;
import com.agentscope.platform.persistence.support.QueryParameters;

import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Map;
import java.util.UUID;

/** AgentCommandRepository 持久层聚合适配器，协调 Mapper 结果与业务对象转换。 */
@Repository
@lombok.RequiredArgsConstructor
public class AgentCommandRepository {

    private final PmgSkillMapper pmgSkillMapper;

    private final PmgSkillVersionMapper pmgSkillVersionMapper;

    private final PmgMcpServerMapper pmgMcpServerMapper;

    private final PmgSkillMcpRequirementMapper pmgSkillMcpRequirementMapper;

    private final PmgAgentMapper pmgAgentMapper;

    private final PmgAgentSkillBindingMapper pmgAgentSkillBindingMapper;

    private final PmgAgentMcpBindingMapper pmgAgentMcpBindingMapper;

    private final JsonColumnMapper jsonColumnMapper;

    private final PlatformProperties properties;

    /** 查询并返回匹配的业务数据。 */
    public List<SkillVersionBinding> findSkillVersions(List<String> versionIds) {
        if (versionIds.isEmpty()) {
            return List.of();
        }
        // Binding and deletion serialize on the parent SKILL to avoid dangling references.
        pmgSkillMapper.lockSkillParents(new QueryParameters("versionIds", versionIds));

        return pmgSkillVersionMapper
                .findSkillVersions(new QueryParameters("versionIds", versionIds))
                .stream()
                .map(
                        data ->
                                new SkillVersionBinding(
                                        data.getId(),
                                        data.getSkillId(),
                                        data.getSkillName(),
                                        data.getSkillType(),
                                        data.getVersionNo()))
                .toList();
    }

    /** 查询并返回匹配的业务数据。 */
    public List<McpServerBinding> findMcpServers(List<String> serverIds) {
        if (serverIds.isEmpty()) {
            return List.of();
        }

        return pmgMcpServerMapper
                .findBindingServers(new QueryParameters("serverIds", serverIds))
                .stream()
                .map(
                        data ->
                                new McpServerBinding(
                                        data.getId(),
                                        data.getName(),
                                        data.getStatus(),
                                        jsonColumnMapper.stringList(data.getToolAllowlistJson())))
                .toList();
    }

    /** 查询并返回匹配的业务数据。 */
    public List<SkillMcpRequirement> findRequiredMcpDependencies(List<String> skillIds) {
        if (skillIds.isEmpty()) {
            return List.of();
        }

        return pmgSkillMcpRequirementMapper
                .findRequiredMcpDependencies(new QueryParameters("skillIds", skillIds))
                .stream()
                .map(
                        data ->
                                new SkillMcpRequirement(
                                        data.getSkillId(),
                                        data.getMcpServerId(),
                                        data.getMcpServerName(),
                                        jsonColumnMapper.stringList(data.getRequiredToolsJson())))
                .toList();
    }

    /** 锁定目标记录，保证后续变更的一致性。 */
    public boolean lockAgent(String agentId) {

        return !pmgAgentMapper.lockAgent(Map.of("id", agentId)).stream()
                .map(data -> data.getId())
                .toList()
                .isEmpty();
    }

    /** 写入业务记录并保留历史数据。 */
    public String insertAgent(AgentConfigurationInput input) {
        String id = UUID.randomUUID().toString();

        pmgAgentMapper.insertAgent(agentParameters(id, input));
        return id;
    }

    /** 更新目标记录的业务状态。 */
    public void updateAgent(String agentId, AgentConfigurationInput input) {

        pmgAgentMapper.updateAgent(agentParameters(agentId, input));
    }

    /** 处理 replaceBindings 对应的业务逻辑。 */
    public void replaceBindings(
            String agentId,
            String orchestratorVersionId,
            List<SkillVersionBinding> versions,
            List<McpServerBinding> servers) {
        pmgAgentSkillBindingMapper.deleteSkillBindings(Map.of("agentId", agentId));
        pmgAgentMcpBindingMapper.deleteMcpBindings(Map.of("agentId", agentId));

        for (SkillVersionBinding version : versions) {
            pmgAgentSkillBindingMapper.insertSkillBinding(
                    new QueryParameters()
                            .addValue("id", UUID.randomUUID().toString())
                            .addValue("agentId", agentId)
                            .addValue("skillId", version.skillId())
                            .addValue("versionId", version.id())
                            .addValue(
                                    "bindingRole",
                                    version.id().equals(orchestratorVersionId)
                                            ? SkillTypes.ORCHESTRATOR
                                            : SkillTypes.CAPABILITY));
        }

        for (McpServerBinding server : servers) {
            pmgAgentMcpBindingMapper.insertMcpBinding(
                    new QueryParameters()
                            .addValue("id", UUID.randomUUID().toString())
                            .addValue("agentId", agentId)
                            .addValue("serverId", server.id())
                            .addValue(
                                    "toolAllowlist",
                                    jsonColumnMapper.toJson(server.toolAllowlist())));
        }
    }

    /** 处理 agentParameters 对应的业务逻辑。 */
    private QueryParameters agentParameters(String agentId, AgentConfigurationInput input) {
        return new QueryParameters()
                .addValue("id", agentId)
                .addValue("name", input.name())
                .addValue("description", input.description())
                .addValue("systemPrompt", input.systemPrompt())
                .addValue(
                        "modelName",
                        input.modelName().isBlank() ? properties.getLlmModel() : input.modelName())
                .addValue("modelProvider", properties.getLlmFormat())
                .addValue("temperature", input.temperature())
                .addValue("maxIterations", input.maxIterations());
    }

    /** SkillVersionBinding 类型，封装当前模块的数据与行为。 */
    public record SkillVersionBinding(
            String id, String skillId, String skillName, String skillType, int versionNumber) {}

    /** McpServerBinding 类型，封装当前模块的数据与行为。 */
    public record McpServerBinding(
            String id, String name, String status, List<String> toolAllowlist) {}

    /** SkillMcpRequirement 类型，封装当前模块的数据与行为。 */
    public record SkillMcpRequirement(
            String skillId, String mcpServerId, String mcpServerName, List<String> requiredTools) {}
}
