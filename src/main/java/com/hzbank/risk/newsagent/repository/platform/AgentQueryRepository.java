package com.hzbank.risk.newsagent.repository.platform;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.hzbank.risk.newsagent.common.platform.constant.RecordStatus;
import com.hzbank.risk.newsagent.dto.platform.AgentViews.AgentBindingView;
import com.hzbank.risk.newsagent.dto.platform.AgentViews.AgentMcpBindingView;
import com.hzbank.risk.newsagent.dto.platform.AgentViews.AgentView;
import com.hzbank.risk.newsagent.entity.platform.PmgAgentEntity;
import com.hzbank.risk.newsagent.mapper.platform.PmgAgentMapper;
import com.hzbank.risk.newsagent.mapper.platform.PmgAgentMcpBindingMapper;
import com.hzbank.risk.newsagent.mapper.platform.PmgAgentSkillBindingMapper;
import com.hzbank.risk.newsagent.mapper.platform.support.JsonColumnMapper;

import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/** 智能体配置读操作仓储（简单查询使用 MyBatis-Plus Wrapper，跨表绑定使用强类型 XML）。 */
@Repository
@lombok.RequiredArgsConstructor
public class AgentQueryRepository {

    private final PmgAgentMapper pmgAgentMapper;

    private final PmgAgentSkillBindingMapper pmgAgentSkillBindingMapper;

    private final PmgAgentMcpBindingMapper pmgAgentMcpBindingMapper;

    private final JsonColumnMapper jsonColumnMapper;

    /** 查询全量智能体聚合视图（按更新时间降序）。 */
    public List<AgentView> findAll() {
        List<AgentRow> rows =
                pmgAgentMapper
                        .selectList(
                                new LambdaQueryWrapper<PmgAgentEntity>()
                                        .orderByDesc(PmgAgentEntity::getUpdatedAt))
                        .stream()
                        .map(AgentQueryRepository::mapAgentRow)
                        .toList();
        return loadAggregates(rows);
    }

    /** 按角色编号列表筛选活跃智能体。 */
    public List<AgentView> findAllByRoleNos(List<String> roleNos) {
        if (roleNos == null || roleNos.isEmpty()) {
            return List.of();
        }
        List<AgentRow> rows =
                pmgAgentMapper
                        .selectList(
                                new LambdaQueryWrapper<PmgAgentEntity>()
                                        .eq(PmgAgentEntity::getStatus, RecordStatus.ACTIVE)
                                        .in(PmgAgentEntity::getRoleNo, roleNos)
                                        .orderByDesc(PmgAgentEntity::getUpdatedAt))
                        .stream()
                        .map(AgentQueryRepository::mapAgentRow)
                        .toList();
        return loadAggregates(rows);
    }

    /** 按 ID 查询智能体聚合视图。 */
    public Optional<AgentView> findById(String agentId) {
        PmgAgentEntity entity = pmgAgentMapper.selectById(agentId);
        if (entity == null) {
            return Optional.empty();
        }
        return loadAggregates(List.of(mapAgentRow(entity))).stream().findFirst();
    }

    private List<AgentView> loadAggregates(List<AgentRow> rows) {
        if (rows.isEmpty()) {
            return List.of();
        }
        List<String> agentIds = rows.stream().map(AgentRow::id).toList();
        Map<String, List<AgentBindingView>> bindings = loadSkillBindings(agentIds);
        Map<String, List<AgentMcpBindingView>> mcpBindings = loadMcpBindings(agentIds);
        return rows.stream()
                .map(
                        row ->
                                new AgentView(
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
                                        row.operNo(),
                                        row.roleNo(),
                                        bindings.getOrDefault(row.id(), List.of()),
                                        mcpBindings.getOrDefault(row.id(), List.of())))
                .toList();
    }

    private Map<String, List<AgentBindingView>> loadSkillBindings(List<String> agentIds) {
        Map<String, List<AgentBindingView>> result = new LinkedHashMap<>();
        pmgAgentSkillBindingMapper
                .loadSkillBindingsByAgentIds(agentIds)
                .forEach(
                        data -> {
                            AgentBindingView binding =
                                    new AgentBindingView(
                                            data.getId(),
                                            data.getSkillId(),
                                            data.getSkillVersionId(),
                                            data.isEnabled(),
                                            data.getBindingRole(),
                                            data.getSkillType(),
                                            data.getSkillName(),
                                            data.getSkillDisplayName(),
                                            data.getVersionNo());
                            result.computeIfAbsent(data.getAgentId(), ignored -> new ArrayList<>())
                                    .add(binding);
                        });
        return result;
    }

    private Map<String, List<AgentMcpBindingView>> loadMcpBindings(List<String> agentIds) {
        Map<String, List<AgentMcpBindingView>> result = new LinkedHashMap<>();
        pmgAgentMcpBindingMapper
                .loadMcpBindingsByAgentIds(agentIds)
                .forEach(
                        data -> {
                            AgentMcpBindingView binding =
                                    new AgentMcpBindingView(
                                            data.getId(),
                                            data.getMcpServerId(),
                                            data.getMcpServerName(),
                                            data.getMcpServerDisplayName(),
                                            data.getTransport(),
                                            data.isEnabled(),
                                            jsonColumnMapper.stringList(
                                                    data.getToolAllowlistJson()));
                            result.computeIfAbsent(data.getAgentId(), ignored -> new ArrayList<>())
                                    .add(binding);
                        });
        return result;
    }

    private static AgentRow mapAgentRow(PmgAgentEntity data) {
        return new AgentRow(
                data.getId(),
                data.getName(),
                data.getDescription(),
                data.getSystemPrompt(),
                data.getModelProvider(),
                data.getModelName(),
                data.getTemperature(),
                data.getMaxIterations(),
                data.getStatus(),
                data.getCreatedAt(),
                data.getUpdatedAt(),
                data.getOperNo(),
                data.getRoleNo());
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
            LocalDateTime updatedAt,
            String operNo,
            String roleNo) {}
}
