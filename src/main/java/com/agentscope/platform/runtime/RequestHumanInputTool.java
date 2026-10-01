package com.agentscope.platform.runtime;

import io.agentscope.core.message.ToolResultBlock;
import io.agentscope.core.permission.PermissionContextState;
import io.agentscope.core.permission.PermissionDecision;
import io.agentscope.core.tool.ToolBase;
import io.agentscope.core.tool.ToolCallParam;
import java.util.List;
import java.util.Map;
import reactor.core.publisher.Mono;

public final class RequestHumanInputTool extends ToolBase {

    public RequestHumanInputTool() {
        super(ToolBase.builder()
                .name("RequestHumanInput")
                .description("Pause the workflow for structured human review or correction.")
                .inputSchema(Map.of(
                        "type", "object",
                        "properties", Map.of(
                                "interaction_type", Map.of("type", "string"),
                                "title", Map.of("type", "string"),
                                "instruction", Map.of("type", "string"),
                                "data", Map.of("type", "object", "additionalProperties", true),
                                "response_schema", Map.of(
                                        "type", "object", "additionalProperties", true)),
                        "required", List.of("interaction_type", "title", "instruction", "data")))
                .readOnly(false)
                .concurrencySafe(false)
                .externalTool(true));
    }

    @Override
    public Mono<ToolResultBlock> callAsync(ToolCallParam parameter) {
        return Mono.just(ToolResultBlock.error("Human input must be executed by the platform")
                .withIdAndName(parameter.getToolUseBlock().getId(), getName()));
    }

    @Override
    public Mono<PermissionDecision> checkPermissions(
            Map<String, Object> input,
            PermissionContextState permissionContext) {
        return Mono.just(PermissionDecision.allow(
                "Human review is an explicitly configured workflow checkpoint."));
    }
}
