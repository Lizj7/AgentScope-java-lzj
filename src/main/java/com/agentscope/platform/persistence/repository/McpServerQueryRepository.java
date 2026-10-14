package com.agentscope.platform.persistence.repository;

import com.agentscope.platform.dto.McpServerView;
import com.agentscope.platform.persistence.entity.PmgMcpServerEntity;
import com.agentscope.platform.persistence.mapper.PmgMcpServerMapper;
import com.agentscope.platform.persistence.support.JsonColumnMapper;

import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Map;
import java.util.Optional;

/** McpServerQueryRepository 持久层聚合适配器，协调 Mapper 结果与业务对象转换。 */
@Repository
@lombok.RequiredArgsConstructor
public class McpServerQueryRepository {

    private final PmgMcpServerMapper pmgMcpServerMapper;

    private final JsonColumnMapper jsonColumnMapper;

    /** 查询并返回匹配的业务数据。 */
    public List<McpServerView> findAll() {
        return pmgMcpServerMapper.findAll(Map.of()).stream().map(this::mapServer).toList();
    }

    /** 查询并返回匹配的业务数据。 */
    public Optional<McpServerView> findById(String serverId) {
        return pmgMcpServerMapper.findById(Map.of("id", serverId)).stream()
                .map(this::mapServer)
                .toList()
                .stream()
                .findFirst();
    }

    /** 将类型化持久对象转换为业务视图。 */
    private McpServerView mapServer(PmgMcpServerEntity data) {
        return new McpServerView(
                data.getId(),
                data.getName(),
                data.getDisplayName(),
                data.getDescription(),
                data.getTransport(),
                data.getCommand(),
                jsonColumnMapper.stringList(data.getArgsJson()),
                data.getUrl(),
                data.getCwd(),
                jsonColumnMapper.stringMap(data.getEnvRefsJson()),
                jsonColumnMapper.stringMap(data.getHeaderEnvRefsJson()),
                jsonColumnMapper.stringList(data.getToolAllowlistJson()),
                data.getExecutionTimeout(),
                data.getStatus(),
                data.getCreatedAt(),
                data.getUpdatedAt());
    }
}
