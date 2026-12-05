package com.hzbank.risk.newsagent.repository.platform;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.hzbank.risk.newsagent.common.platform.constant.RecordStatus;
import com.hzbank.risk.newsagent.common.platform.constant.SkillTypes;
import com.hzbank.risk.newsagent.config.platform.PlatformProperties;
import com.hzbank.risk.newsagent.dto.platform.AgentRequests.AgentConfigurationInput;
import com.hzbank.risk.newsagent.entity.platform.PmgAgentEntity;
import com.hzbank.risk.newsagent.entity.platform.PmgAgentMcpBindingEntity;
import com.hzbank.risk.newsagent.entity.platform.PmgAgentSkillBindingEntity;
import com.hzbank.risk.newsagent.entity.platform.PmgMcpServerEntity;
import com.hzbank.risk.newsagent.mapper.platform.PmgAgentMapper;
import com.hzbank.risk.newsagent.mapper.platform.PmgAgentMcpBindingMapper;
import com.hzbank.risk.newsagent.mapper.platform.PmgAgentSkillBindingMapper;
import com.hzbank.risk.newsagent.mapper.platform.PmgMcpServerMapper;
import com.hzbank.risk.newsagent.mapper.platform.PmgSkillMapper;
import com.hzbank.risk.newsagent.mapper.platform.PmgSkillMcpRequirementMapper;
import com.hzbank.risk.newsagent.mapper.platform.PmgSkillVersionMapper;
import com.hzbank.risk.newsagent.mapper.platform.support.JsonColumnMapper;

import com.hzbank.risk.newsagent.util.IdGenerator;
import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;

/** 智能体配置写操作仓储（简单单表读写使用 MyBatis-Plus Wrapper）。 */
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

    /** 锁定所属 SKILL 并批量查询待绑定的未删除 SKILL 版本信息。 */
    public List<SkillVersionBinding> findSkillVersions(List<String> versionIds) {
        if (versionIds.isEmpty()) {
            return List.of();
        }
        pmgSkillMapper.lockSkillParentsByVersionIds(versionIds);
        return pmgSkillVersionMapper.findSkillVersionsByIds(versionIds).stream()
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

    /** 批量查询待绑定的 MCP 服务配置与白名单。 */
    public List<McpServerBinding> findMcpServers(List<String> serverIds) {
        if (serverIds.isEmpty()) {
            return List.of();
        }
        return pmgMcpServerMapper
                .selectList(
                        new LambdaQueryWrapper<PmgMcpServerEntity>()
                                .select(
                                        PmgMcpServerEntity::getId,
                                        PmgMcpServerEntity::getName,
                                        PmgMcpServerEntity::getStatus,
                                        PmgMcpServerEntity::getToolAllowlistJson)
                                .in(PmgMcpServerEntity::getId, serverIds))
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

    /** 批量查询 SKILL 必需的 MCP 依赖服务与工具清单。 */
    public List<SkillMcpRequirement> findRequiredMcpDependencies(List<String> skillIds) {
        if (skillIds.isEmpty()) {
            return List.of();
        }
        return pmgSkillMcpRequirementMapper
                .findRequiredMcpDependenciesBySkillIds(skillIds)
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

    /** 按智能体 ID 加行锁校验存在性。 */
    public boolean lockAgent(String agentId) {
        return !pmgAgentMapper.lockAgentById(agentId).isEmpty();
    }

    /** 创建新的智能体记录并返回生成的业务主键。 */
    public String insertAgent(AgentConfigurationInput input, String operNo, String roleNo) {
        String id = IdGenerator.agentId();
        PmgAgentEntity entity = new PmgAgentEntity();
        entity.setId(id);
        entity.setName(input.name());
        entity.setDescription(input.description());
        entity.setSystemPrompt(input.systemPrompt());
        entity.setModelProvider(properties.getLlmFormat());
        entity.setModelName(resolveModelName(input));
        entity.setTemperature(input.temperature());
        entity.setMaxIterations(input.maxIterations());
        entity.setStatus(RecordStatus.ACTIVE);
        entity.setOperNo(operNo);
        entity.setRoleNo(roleNo);
        pmgAgentMapper.insert(entity);
        return id;
    }

    /** 更新智能体基础配置（不修改创建人/角色审计字段）。 */
    public void updateAgent(String agentId, AgentConfigurationInput input) {
        pmgAgentMapper.update(
                null,
                new LambdaUpdateWrapper<PmgAgentEntity>()
                        .set(PmgAgentEntity::getName, input.name())
                        .set(PmgAgentEntity::getDescription, input.description())
                        .set(PmgAgentEntity::getSystemPrompt, input.systemPrompt())
                        .set(PmgAgentEntity::getModelName, resolveModelName(input))
                        .set(PmgAgentEntity::getModelProvider, properties.getLlmFormat())
                        .set(PmgAgentEntity::getTemperature, input.temperature())
                        .set(PmgAgentEntity::getMaxIterations, input.maxIterations())
                        .set(PmgAgentEntity::getUpdatedAt, LocalDateTime.now())
                        .eq(PmgAgentEntity::getId, agentId));
    }

    /** 全量替换智能体的 SKILL 绑定与 MCP 绑定关系。 */
    public void replaceBindings(
            String agentId,
            String orchestratorVersionId,
            List<SkillVersionBinding> versions,
            List<McpServerBinding> servers) {
        pmgAgentSkillBindingMapper.delete(
                new LambdaQueryWrapper<PmgAgentSkillBindingEntity>()
                        .eq(PmgAgentSkillBindingEntity::getAgentId, agentId));
        pmgAgentMcpBindingMapper.delete(
                new LambdaQueryWrapper<PmgAgentMcpBindingEntity>()
                        .eq(PmgAgentMcpBindingEntity::getAgentId, agentId));

        for (SkillVersionBinding version : versions) {
            PmgAgentSkillBindingEntity binding = new PmgAgentSkillBindingEntity();
            binding.setId(IdGenerator.bindingId());
            binding.setAgentId(agentId);
            binding.setSkillId(version.skillId());
            binding.setSkillVersionId(version.id());
            binding.setEnabled(Boolean.TRUE);
            binding.setBindingRole(
                    version.id().equals(orchestratorVersionId)
                            ? SkillTypes.ORCHESTRATOR
                            : SkillTypes.CAPABILITY);
            pmgAgentSkillBindingMapper.insert(binding);
        }

        for (McpServerBinding server : servers) {
            PmgAgentMcpBindingEntity binding = new PmgAgentMcpBindingEntity();
            binding.setId(IdGenerator.bindingId());
            binding.setAgentId(agentId);
            binding.setMcpServerId(server.id());
            binding.setEnabled(Boolean.TRUE);
            binding.setToolAllowlistJson(jsonColumnMapper.toJson(server.toolAllowlist()));
            pmgAgentMcpBindingMapper.insert(binding);
        }
    }

    private String resolveModelName(AgentConfigurationInput input) {
        return input.modelName().isBlank() ? properties.getLlmModel() : input.modelName();
    }

    public record SkillVersionBinding(
            String id, String skillId, String skillName, String skillType, int versionNumber) {}

    public record McpServerBinding(
            String id, String name, String status, List<String> toolAllowlist) {}

    public record SkillMcpRequirement(
            String skillId, String mcpServerId, String mcpServerName, List<String> requiredTools) {}
}
