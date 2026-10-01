package com.agentscope.platform.runtime;

import io.agentscope.core.message.TextBlock;
import io.agentscope.core.message.ToolResultBlock;
import io.agentscope.core.message.ToolResultState;
import io.agentscope.core.permission.PermissionContextState;
import io.agentscope.core.permission.PermissionDecision;
import io.agentscope.core.tool.ToolBase;
import io.agentscope.core.tool.ToolCallParam;
import java.util.Map;
import reactor.core.publisher.Mono;

public final class RuntimeInfoTool extends ToolBase {

    public RuntimeInfoTool() {
        super(ToolBase.builder()
                .name("GetRuntimeInfo")
                .description("Return the runtime implementation and Java compatibility version.")
                .inputSchema(Map.of("type", "object", "properties", Map.of()))
                .readOnly(true)
                .concurrencySafe(true));
    }

    @Override
    public Mono<ToolResultBlock> callAsync(ToolCallParam parameter) {
        return Mono.just(ToolResultBlock.builder()
                .id(parameter.getToolUseBlock().getId())
                .name(getName())
                .output(TextBlock.builder()
                        .text("{\"runtime\":\"agentscope-java\",\"java_version\":17}")
                        .build())
                .state(ToolResultState.SUCCESS)
                .build());
    }

    @Override
    public Mono<PermissionDecision> checkPermissions(
            Map<String, Object> input,
            PermissionContextState permissionContext) {
        return Mono.just(PermissionDecision.allow("Runtime metadata is read-only."));
    }
}
