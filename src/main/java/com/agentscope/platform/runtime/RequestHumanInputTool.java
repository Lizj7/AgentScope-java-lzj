package com.agentscope.platform.runtime;

import io.agentscope.core.message.ToolResultBlock;
import io.agentscope.core.permission.PermissionContextState;
import io.agentscope.core.permission.PermissionDecision;
import io.agentscope.core.tool.ToolBase;
import io.agentscope.core.tool.ToolCallParam;
import java.util.Map;
import reactor.core.publisher.Mono;

public final class RequestHumanInputTool extends ToolBase {

    public RequestHumanInputTool() {
        super(ToolBase.builder()
                .name("RequestHumanInput")
                .description("Pause for a versioned customer-relation review. Use only schema fields. "
                        + "Each subject_candidates/related_companies item uses customer_code, customer_name, "
                        + "candidate_type and description; map enterprise names to customer_name.")
                .inputSchema(HumanInteractionContractService.requestToolInputSchema())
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
