package com.hzbank.risk.newsagent.runtime;

import io.agentscope.core.message.ToolResultBlock;
import io.agentscope.core.permission.PermissionContextState;
import io.agentscope.core.permission.PermissionDecision;
import io.agentscope.core.state.AgentState;
import io.agentscope.core.tool.ToolBase;
import io.agentscope.core.tool.ToolCallParam;

import reactor.core.publisher.Mono;

import java.util.Map;

/** 校验工作流准出条件并记录阶段推进结果。 */
@lombok.extern.slf4j.Slf4j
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
        String fromStage = context.workflowGuard().state().getCurrentStage();
        String target = String.valueOf(parameter.getInput().getOrDefault("stage_code", ""));
        Map<String, Object> result = context.workflowGuard().transition(target, state);
        ToolResultBlock receipt = context.gateResult(parameter.getToolUseBlock().getId(), getName(), result);
        if (Boolean.TRUE.equals(result.get("accepted"))) {
            log.info("[阶段流转] 阶段推进成功 from={} -> to={}", fromStage, target);
            context.persistStageUpdate(state, parameter.getToolUseBlock(), receipt);
        } else {
            Object rawError = result.get("error");
            Map<?, ?> error = rawError instanceof Map<?, ?> map ? map : Map.of();
            log.warn("[阶段流转] 阶段推进被门禁拒绝 currentStage={} targetStage={} code={} missingTools={}"
                            + " missingStageOutput={}",
                    fromStage, target, error.get("code"), error.get("missing_tools"),
                    error.get("missing_stage_output"));
        }
        return Mono.just(receipt);
    }

    /** 【响应式异步权限校验 | 返回 Mono】工作流阶段更新属于平台内部事件，默认放行。 */
    @Override
    public Mono<PermissionDecision> checkPermissions(
            Map<String, Object> input, PermissionContextState permissionContext) {
        return Mono.just(
                PermissionDecision.allow("Workflow stage updates are internal journal events."));
    }
}
