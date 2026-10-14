package com.agentscope.platform.runtime;

import com.agentscope.platform.common.constant.RecordStatus;

import io.agentscope.core.message.TextBlock;
import io.agentscope.core.message.ToolResultBlock;
import io.agentscope.core.message.ToolResultState;
import io.agentscope.core.permission.PermissionContextState;
import io.agentscope.core.permission.PermissionDecision;
import io.agentscope.core.state.AgentState;
import io.agentscope.core.tool.ToolBase;
import io.agentscope.core.tool.ToolCallParam;

import reactor.core.publisher.Mono;

import java.util.List;
import java.util.Map;

/** PublishStageResultTool 类型，封装当前模块的数据与行为。 */
public final class PublishStageResultTool extends ToolBase {

    /** 创建业务对象并返回处理结果。 */
    public PublishStageResultTool() {
        super(
                ToolBase.builder()
                        .name("PublishStageResult")
                        .description(
                                "Persist a complete readable result for the current workflow"
                                    + " stage.")
                        .inputSchema(
                                Map.of(
                                        "type", "object",
                                        "properties",
                                                Map.of(
                                                        "stage_code", Map.of("type", "string"),
                                                        "stage_name", Map.of("type", "string"),
                                                        "status", Map.of("type", "string"),
                                                        "summary", Map.of("type", "string"),
                                                        "content_markdown",
                                                                Map.of("type", "string"),
                                                        "data",
                                                                Map.of(
                                                                        "type",
                                                                        "object",
                                                                        "additionalProperties",
                                                                        true)),
                                        "required",
                                                List.of(
                                                        "stage_code",
                                                        "stage_name",
                                                        "summary",
                                                        "content_markdown")))
                        .readOnly(false)
                        .concurrencySafe(false));
    }

    /** 处理 callAsync 对应的业务逻辑。 */
    @Override
    public Mono<ToolResultBlock> callAsync(ToolCallParam parameter) {
        RuntimeExecutionContext context =
                parameter.getRuntimeContext().get(RuntimeExecutionContext.class);
        Map<String, Object> input = parameter.getInput();
        String stageCode = text(input, "stage_code");
        if (!stageCode.equals(context.workflowGuard().state().getCurrentStage())) {
            return Mono.just(
                    response(
                            parameter,
                            "{\"accepted\":false,\"error\":{\"code\":\"stage_output_mismatch\"}}"));
        }
        AgentState state = parameter.getRuntimeContext().getAgentState();
        context.workflowGuard().recordStageOutput(stageCode);
        context.journalService()
                .persistStageResult(
                        context.sessionId(),
                        context.runId(),
                        stageCode,
                        text(input, "stage_name"),
                        optionalText(input, "status", RecordStatus.COMPLETED),
                        text(input, "summary"),
                        text(input, "content_markdown"),
                        input.getOrDefault("data", Map.of()),
                        context.stateCodec().encode(state, context.checkpointEnvelope()),
                        context.objectMapper().valueToTree(context.workflowGuard().state()));
        return Mono.just(
                response(
                        parameter,
                        "{\"accepted\":true,\"stage_code\":\"" + escape(stageCode) + "\"}"));
    }

    /** 处理 checkPermissions 对应的业务逻辑。 */
    @Override
    public Mono<PermissionDecision> checkPermissions(
            Map<String, Object> input, PermissionContextState permissionContext) {
        return Mono.just(PermissionDecision.allow("Stage results are internal journal records."));
    }

    /** 处理 response 对应的业务逻辑。 */
    private ToolResultBlock response(ToolCallParam parameter, String value) {
        return ToolResultBlock.builder()
                .id(parameter.getToolUseBlock().getId())
                .name(getName())
                .output(TextBlock.builder().text(value).build())
                .state(ToolResultState.SUCCESS)
                .build();
    }

    /** 处理 text 对应的业务逻辑。 */
    private String text(Map<String, Object> values, String key) {
        Object value = values.get(key);
        return value == null ? "" : String.valueOf(value);
    }

    /** 处理 optionalText 对应的业务逻辑。 */
    private String optionalText(Map<String, Object> values, String key, String fallback) {
        String value = text(values, key);
        return value.isBlank() ? fallback : value;
    }

    /** 处理 escape 对应的业务逻辑。 */
    private String escape(String value) {
        return value.replace("\\", "\\\\").replace("\"", "\\\"");
    }
}
