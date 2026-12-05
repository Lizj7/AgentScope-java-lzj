package com.hzbank.risk.newsagent.repository.platform;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.hzbank.risk.newsagent.dto.platform.McpServerView;
import com.hzbank.risk.newsagent.entity.platform.PmgMcpServerEntity;
import com.hzbank.risk.newsagent.mapper.platform.PmgMcpServerMapper;
import com.hzbank.risk.newsagent.mapper.platform.support.JsonColumnMapper;

import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

/** MCP 服务配置读操作仓储（单表查询统一使用 MyBatis-Plus Wrapper）。 */
@Repository
@lombok.RequiredArgsConstructor
public class McpServerQueryRepository {

    private final PmgMcpServerMapper pmgMcpServerMapper;

    private final JsonColumnMapper jsonColumnMapper;

    /** 查询全部 MCP 服务配置（按更新时间降序）。 */
    public List<McpServerView> findAll() {
        return pmgMcpServerMapper
                .selectList(
                        new LambdaQueryWrapper<PmgMcpServerEntity>()
                                .orderByDesc(PmgMcpServerEntity::getUpdatedAt))
                .stream()
                .map(this::mapServer)
                .toList();
    }

    /** 按 ID 查询单个 MCP 服务配置。 */
    public Optional<McpServerView> findById(String serverId) {
        return Optional.ofNullable(pmgMcpServerMapper.selectById(serverId)).map(this::mapServer);
    }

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
