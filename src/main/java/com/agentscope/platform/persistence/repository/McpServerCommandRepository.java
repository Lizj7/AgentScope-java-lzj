package com.agentscope.platform.persistence.repository;

import com.agentscope.platform.dto.McpServerInput;
import com.agentscope.platform.persistence.mapper.PmgMcpServerMapper;
import com.agentscope.platform.persistence.support.JsonColumnMapper;
import com.agentscope.platform.persistence.support.QueryParameters;

import org.springframework.stereotype.Repository;

import java.util.Map;
import java.util.UUID;

/** McpServerCommandRepository 持久层聚合适配器，协调 Mapper 结果与业务对象转换。 */
@Repository
@lombok.RequiredArgsConstructor
public class McpServerCommandRepository {

    private final PmgMcpServerMapper pmgMcpServerMapper;

    private final JsonColumnMapper jsonColumnMapper;

    /** 写入业务记录并保留历史数据。 */
    public String insert(McpServerInput input) {
        String id = UUID.randomUUID().toString();

        QueryParameters parameters = parameters(input).addValue("id", id);
        pmgMcpServerMapper.insertServer(parameters);
        return id;
    }

    /** 更新目标记录的业务状态。 */
    public boolean update(String serverId, McpServerInput input) {

        return pmgMcpServerMapper.updateServer(parameters(input).addValue("id", serverId)) == 1;
    }

    /** 处理 parameters 对应的业务逻辑。 */
    private QueryParameters parameters(McpServerInput input) {
        return new QueryParameters(
                        Map.ofEntries(
                                Map.entry("name", input.name()),
                                Map.entry("displayName", input.displayName()),
                                Map.entry("description", input.description()),
                                Map.entry("transport", input.transport()),
                                Map.entry("argsJson", jsonColumnMapper.toJson(input.argsJson())),
                                Map.entry(
                                        "envRefsJson",
                                        jsonColumnMapper.toJson(input.envRefsJson())),
                                Map.entry(
                                        "headerEnvRefsJson",
                                        jsonColumnMapper.toJson(input.headerEnvRefsJson())),
                                Map.entry(
                                        "toolAllowlistJson",
                                        jsonColumnMapper.toJson(input.toolAllowlistJson())),
                                Map.entry("executionTimeout", input.executionTimeout()),
                                Map.entry("status", input.status())))
                .addValue("command", input.command())
                .addValue("url", input.url())
                .addValue("cwd", input.cwd());
    }
}
