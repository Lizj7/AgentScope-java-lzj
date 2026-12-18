package com.hzbank.risk.newsagent.repository.platform;

import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.hzbank.risk.newsagent.dto.platform.McpServerInput;
import com.hzbank.risk.newsagent.entity.platform.PmgMcpServerEntity;
import com.hzbank.risk.newsagent.mapper.platform.PmgMcpServerMapper;
import com.hzbank.risk.newsagent.mapper.platform.support.JsonColumnMapper;

import com.hzbank.risk.newsagent.util.IdGenerator;
import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;
import java.util.UUID;

/** MCP 服务配置写操作仓储（全部单表操作使用 MyBatis-Plus BaseMapper / Wrapper）。 */
@Repository
@lombok.RequiredArgsConstructor
public class McpServerCommandRepository {

    private final PmgMcpServerMapper pmgMcpServerMapper;

    private final JsonColumnMapper jsonColumnMapper;

    /** 新增 MCP 服务配置并返回生成的业务主键。 */
    public String insert(McpServerInput input) {
        String id = IdGenerator.mcpServerId();
        PmgMcpServerEntity entity = new PmgMcpServerEntity();
        entity.setId(id);
        entity.setName(input.name());
        entity.setDisplayName(input.displayName());
        entity.setDescription(input.description());
        entity.setTransport(input.transport());
        entity.setCommand(input.command());
        entity.setArgsJson(jsonColumnMapper.toJson(input.argsJson()));
        entity.setUrl(input.url());
        entity.setCwd(input.cwd());
        entity.setEnvRefsJson(jsonColumnMapper.toJson(input.envRefsJson()));
        entity.setHeaderEnvRefsJson(jsonColumnMapper.toJson(input.headerEnvRefsJson()));
        entity.setToolAllowlistJson(jsonColumnMapper.toJson(input.toolAllowlistJson()));
        entity.setExecutionTimeout(input.executionTimeout());
        entity.setStatus(input.status());
        pmgMcpServerMapper.insert(entity);
        return id;
    }

    /** 更新指定 MCP 服务配置。 */
    public boolean update(String serverId, McpServerInput input) {
        return pmgMcpServerMapper.update(
                        null,
                        new LambdaUpdateWrapper<PmgMcpServerEntity>()
                                .set(PmgMcpServerEntity::getName, input.name())
                                .set(PmgMcpServerEntity::getDisplayName, input.displayName())
                                .set(PmgMcpServerEntity::getDescription, input.description())
                                .set(PmgMcpServerEntity::getTransport, input.transport())
                                .set(PmgMcpServerEntity::getCommand, input.command())
                                .set(
                                        PmgMcpServerEntity::getArgsJson,
                                        jsonColumnMapper.toJson(input.argsJson()))
                                .set(PmgMcpServerEntity::getUrl, input.url())
                                .set(PmgMcpServerEntity::getCwd, input.cwd())
                                .set(
                                        PmgMcpServerEntity::getEnvRefsJson,
                                        jsonColumnMapper.toJson(input.envRefsJson()))
                                .set(
                                        PmgMcpServerEntity::getHeaderEnvRefsJson,
                                        jsonColumnMapper.toJson(input.headerEnvRefsJson()))
                                .set(
                                        PmgMcpServerEntity::getToolAllowlistJson,
                                        jsonColumnMapper.toJson(input.toolAllowlistJson()))
                                .set(
                                        PmgMcpServerEntity::getExecutionTimeout,
                                        input.executionTimeout())
                                .set(PmgMcpServerEntity::getStatus, input.status())
                                .set(PmgMcpServerEntity::getUpdatedAt, LocalDateTime.now())
                                .eq(PmgMcpServerEntity::getId, serverId))
                == 1;
    }
}
