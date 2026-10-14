package com.agentscope.platform.persistence.repository;

import com.agentscope.platform.dto.AgentViews.AgentBindingView;
import com.agentscope.platform.dto.AgentViews.AgentMcpBindingView;
import com.agentscope.platform.dto.AgentViews.AgentView;
import com.agentscope.platform.persistence.entity.PmgAgentEntity;
import com.agentscope.platform.persistence.mapper.PmgAgentMapper;
import com.agentscope.platform.persistence.mapper.PmgAgentMcpBindingMapper;
import com.agentscope.platform.persistence.mapper.PmgAgentSkillBindingMapper;
import com.agentscope.platform.persistence.support.JsonColumnMapper;
import com.agentscope.platform.persistence.support.QueryParameters;

import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/** AgentQueryRepository 持久层聚合适配器，协调 Mapper 结果与业务对象转换。 */
@Repository
@lombok.RequiredArgsConstructor
public class AgentQueryRepository {

    private final PmgAgentMapper pmgAgentMapper;

    private final PmgAgentSkillBindingMapper pmgAgentSkillBindingMapper;

    private final PmgAgentMcpBindingMapper pmgAgentMcpBindingMapper;

    private final JsonColumnMapper jsonColumnMapper;

    /** 查询并返回匹配的业务数据。 */
    public List<AgentView> findAll() {
        List<AgentRow> rows =
                pmgAgentMapper.findAll(Map.of()).stream()
                        .map(AgentQueryRepository::mapAgentRow)
                        .toList();
        return loadAggregates(rows);
    }

    /** 查询并返回匹配的业务数据。 */
    public Optional<AgentView> findById(String agentId) {
        List<AgentRow> rows =
                pmgAgentMapper.findById(Map.of("id", agentId)).stream()
                        .map(AgentQueryRepository::mapAgentRow)
                        .toList();
        return loadAggregates(rows).stream().findFirst();
    }

    /** 加载持久化数据并整理为业务对象。 */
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
                                        bindings.getOrDefault(row.id(), List.of()),
                                        mcpBindings.getOrDefault(row.id(), List.of())))
                .toList();
    }

    /** 加载持久化数据并整理为业务对象。 */
    private Map<String, List<AgentBindingView>> loadSkillBindings(List<String> agentIds) {

        Map<String, List<AgentBindingView>> result = new LinkedHashMap<>();
        pmgAgentSkillBindingMapper
                .loadSkillBindings(new QueryParameters("agentIds", agentIds))
                .forEach(
                        data -> {
                            AgentBindingView binding =
                                    new AgentBindingView(
                                            data.getId(),
                                            data.getSkillId(),
                                            data.getSkillVersionId(),
                                            data.getEnabled(),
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

    /** 加载持久化数据并整理为业务对象。 */
    private Map<String, List<AgentMcpBindingView>> loadMcpBindings(List<String> agentIds) {

        Map<String, List<AgentMcpBindingView>> result = new LinkedHashMap<>();
        pmgAgentMcpBindingMapper
                .loadMcpBindings(new QueryParameters("agentIds", agentIds))
                .forEach(
                        data -> {
                            AgentMcpBindingView binding =
                                    new AgentMcpBindingView(
                                            data.getId(),
                                            data.getMcpServerId(),
                                            data.getMcpServerName(),
                                            data.getMcpServerDisplayName(),
                                            data.getTransport(),
                                            data.getEnabled(),
                                            jsonColumnMapper.stringList(
                                                    data.getToolAllowlistJson()));
                            result.computeIfAbsent(data.getAgentId(), ignored -> new ArrayList<>())
                                    .add(binding);
                        });
        return result;
    }

    /** 将类型化持久对象转换为业务视图。 */
    private static AgentRow mapAgentRow(PmgAgentEntity data) {
        LocalDateTime createdAt = data.getCreatedAt();
        LocalDateTime updatedAt = data.getUpdatedAt();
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
                createdAt,
                updatedAt);
    }

    /** AgentRow 类型，封装当前模块的数据与行为。 */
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
            LocalDateTime updatedAt) {}
}
