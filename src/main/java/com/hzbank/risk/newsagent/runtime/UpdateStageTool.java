package com.hzbank.risk.newsagent.runtime;

import com.hzbank.risk.newsagent.common.platform.constant.ErrorMessages;
import com.fasterxml.jackson.core.JsonProcessingException;

import io.agentscope.core.message.TextBlock;
import io.agentscope.core.message.ToolResultBlock;
import io.agentscope.core.message.ToolResultState;
import io.agentscope.core.permission.PermissionContextState;
import io.agentscope.core.permission.PermissionDecision;
import io.agentscope.core.state.AgentState;
import io.agentscope.core.tool.ToolBase;
import io.agentscope.core.tool.ToolCallParam;

import reactor.core.publisher.Mono;

import java.util.Map;

/** UpdateStageTool 类型，封装当前模块的数据与行为。 */
public final class UpdateStageTool extends ToolBase {

    /** 创建业务对象并返回处理结果。 */
    public UpdateStageTool() {
        super(
                ToolBase.builder()
                        .name("UpdateStage")
                        .description(
                                "Move to a workflow stage after its declared exit requirements are"
                                        + " met.")
                        .inputSchema(
                                Map.of(
                                        "type", "object",
                                        "properties",
                                                Map.of(
                                                        "stage_code", Map.of("type", "string"),
                                                        "stage_name", Map.of("type", "string"),
                                                        "status", Map.of("type", "string"),
                                                        "summary", Map.of("type", "string")),
                                        "required", java.util.List.of("stage_code", "stage_name")))
                        .readOnly(false)
                        .concurrencySafe(false));
    }

    /** 【响应式异步工具调用 | 返回 Mono】校验阶段准出条件并推进工作流状态。 */
    @Override
    public Mono<ToolResultBlock> callAsync(ToolCallParam parameter) {
        RuntimeExecutionContext context =
                parameter.getRuntimeContext().get(RuntimeExecutionContext.class);
        AgentState state = parameter.getRuntimeContext().getAgentState();
        String target = String.valueOf(parameter.getInput().getOrDefault("stage_code", ""));
        Map<String, Object> result = context.workflowGuard().transition(target, state);
        if (Boolean.TRUE.equals(result.get("accepted"))) {
            context.persistStageUpdate(state);
        }
        return Mono.just(result(parameter, context, result));
    }

    /** 【响应式异步权限校验 | 返回 Mono】工作流阶段更新属于平台内部事件，默认放行。 */
    @Override
    public Mono<PermissionDecision> checkPermissions(
            Map<String, Object> input, PermissionContextState permissionContext) {
        return Mono.just(
                PermissionDecision.allow("Workflow stage updates are internal journal events."));
    }

    /** 处理 result 对应的业务逻辑。 */
    private ToolResultBlock result(
            ToolCallParam parameter, RuntimeExecutionContext context, Map<String, Object> value) {
        try {
            String json = context.objectMapper().writeValueAsString(value);
            return ToolResultBlock.builder()
                    .id(parameter.getToolUseBlock().getId())
                    .name(getName())
                    .output(TextBlock.builder().text(json).build())
                    .state(ToolResultState.SUCCESS)
                    .build();
        } catch (JsonProcessingException exception) {
            return ToolResultBlock.error(ErrorMessages.WORKFLOW_TRANSITION_SERIALIZATION_FAILED)
                    .withIdAndName(parameter.getToolUseBlock().getId(), getName());
        }
    }
}
