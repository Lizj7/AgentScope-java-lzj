package com.hzbank.risk.newsagent.runtime;

import io.agentscope.core.message.TextBlock;
import io.agentscope.core.message.ToolResultBlock;
import io.agentscope.core.message.ToolResultState;
import io.agentscope.core.permission.PermissionContextState;
import io.agentscope.core.permission.PermissionDecision;
import io.agentscope.core.tool.ToolBase;
import io.agentscope.core.tool.ToolCallParam;

import reactor.core.publisher.Mono;

import java.util.Map;

/** RuntimeInfoTool 类型，封装当前模块的数据与行为。 */
public final class RuntimeInfoTool extends ToolBase {

    /** 创建业务对象并返回处理结果。 */
    public RuntimeInfoTool() {
        super(
                ToolBase.builder()
                        .name("GetRuntimeInfo")
                        .description(
                                "Return the runtime implementation and Java compatibility version.")
                        .inputSchema(Map.of("type", "object", "properties", Map.of()))
                        .readOnly(true)
                        .concurrencySafe(true));
    }

    /** 【响应式异步工具调用 | 返回 Mono】返回当前 AgentScope Java 运行时环境信息。 */
    @Override
    public Mono<ToolResultBlock> callAsync(ToolCallParam parameter) {
        return Mono.just(
                ToolResultBlock.builder()
                        .id(parameter.getToolUseBlock().getId())
                        .name(getName())
                        .output(
                                TextBlock.builder()
                                        .text(
                                                "{\"runtime\":\"agentscope-java\",\"java_version\":17}")
                                        .build())
                        .state(ToolResultState.SUCCESS)
                        .build());
    }

    /** 【响应式异步权限校验 | 返回 Mono】运行时元数据为只读信息，默认放行。 */
    @Override
    public Mono<PermissionDecision> checkPermissions(
            Map<String, Object> input, PermissionContextState permissionContext) {
        return Mono.just(PermissionDecision.allow("Runtime metadata is read-only."));
    }
}
