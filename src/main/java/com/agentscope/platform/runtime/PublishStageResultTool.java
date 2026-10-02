package com.agentscope.platform.runtime;

import io.agentscope.core.message.TextBlock;
import io.agentscope.core.message.ToolResultBlock;
import io.agentscope.core.message.ToolResultState;
import io.agentscope.core.permission.PermissionContextState;
import io.agentscope.core.permission.PermissionDecision;
import io.agentscope.core.state.AgentState;
import io.agentscope.core.tool.ToolBase;
import io.agentscope.core.tool.ToolCallParam;
import java.util.List;
import java.util.Map;
import reactor.core.publisher.Mono;

public final class PublishStageResultTool extends ToolBase {

    public PublishStageResultTool() {
        super(ToolBase.builder()
                .name("PublishStageResult")
                .description("Persist a complete readable result for the current workflow stage.")
                .inputSchema(Map.of(
                        "type", "object",
                        "properties", Map.of(
                                "stage_code", Map.of("type", "string"),
                                "stage_name", Map.of("type", "string"),
                                "status", Map.of("type", "string"),
                                "summary", Map.of("type", "string"),
                                "content_markdown", Map.of("type", "string"),
                                "data", Map.of("type", "object", "additionalProperties", true)),
                        "required", List.of(
                                "stage_code", "stage_name", "summary", "content_markdown")))
                .readOnly(false)
                .concurrencySafe(false));
    }

    @Override
    public Mono<ToolResultBlock> callAsync(ToolCallParam parameter) {
        RuntimeExecutionContext context = parameter.getRuntimeContext().get(RuntimeExecutionContext.class);
        Map<String, Object> input = parameter.getInput();
        String stageCode = text(input, "stage_code");
        if (!stageCode.equals(context.workflowGuard().state().getCurrentStage())) {
            return Mono.just(response(
                    parameter,
                    "{\"accepted\":false,\"error\":{\"code\":\"stage_output_mismatch\"}}"));
        }
        AgentState state = parameter.getRuntimeContext().getAgentState();
        context.workflowGuard().recordStageOutput(stageCode);
        context.journalService().persistStageResult(
                context.sessionId(),
                context.runId(),
                stageCode,
                text(input, "stage_name"),
                optionalText(input, "status", "completed"),
                text(input, "summary"),
                text(input, "content_markdown"),
                input.getOrDefault("data", Map.of()),
                context.stateCodec().encode(state, context.checkpointEnvelope()),
                context.objectMapper().valueToTree(context.workflowGuard().state()));
        return Mono.just(response(
                parameter,
                "{\"accepted\":true,\"stage_code\":\"" + escape(stageCode) + "\"}"));
    }

    @Override
    public Mono<PermissionDecision> checkPermissions(
            Map<String, Object> input,
            PermissionContextState permissionContext) {
        return Mono.just(PermissionDecision.allow("Stage results are internal journal records."));
    }

    private ToolResultBlock response(ToolCallParam parameter, String value) {
        return ToolResultBlock.builder()
                .id(parameter.getToolUseBlock().getId())
                .name(getName())
                .output(TextBlock.builder().text(value).build())
                .state(ToolResultState.SUCCESS)
                .build();
    }

    private String text(Map<String, Object> values, String key) {
        Object value = values.get(key);
        return value == null ? "" : String.valueOf(value);
    }

    private String optionalText(Map<String, Object> values, String key, String fallback) {
        String value = text(values, key);
        return value.isBlank() ? fallback : value;
    }

    private String escape(String value) {
        return value.replace("\\", "\\\\").replace("\"", "\\\"");
    }
}
