package com.hzbank.risk.newsagent.runtime.supervisor;

import com.hzbank.risk.newsagent.service.platform.SubagentTaskDispatcher.CancelResult;
import io.agentscope.core.message.ToolResultBlock;
import io.agentscope.core.permission.PermissionContextState;
import io.agentscope.core.permission.PermissionDecision;
import io.agentscope.core.tool.ToolBase;
import io.agentscope.core.tool.ToolCallParam;
import reactor.core.publisher.Mono;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * 主智能体受控工具：{@code cancel_task} —— 取消排队中（queued）或停止运行中（running/waiting_human/waiting_async_job）的子任务并释放并发槽位。
 */
public final class CancelTaskTool extends ToolBase {

    private final SupervisorExecutionContext ctx;

    /** 绑定当前对话中允许取消的任务范围。 */
    public CancelTaskTool(SupervisorExecutionContext ctx) {
        super(
                ToolBase.builder()
                        .name("cancel_task")
                        .description(
                                "Cancel a queued, running, waiting_human or waiting_async_job task"
                                        + " in this conversation, including its pending external job.")
                        .inputSchema(
                                Map.of(
                                        "type", "object",
                                        "properties",
                                                Map.of(
                                                        "task_id",
                                                                Map.of(
                                                                        "type", "string",
                                                                        "description",
                                                                                "Target task_id (session-...) "
                                                                                        + "to cancel or stop."),
                                                        "reason",
                                                                Map.of(
                                                                        "type", "string",
                                                                        "description",
                                                                                "Brief reason for cancelling "
                                                                                        + "this task.")),
                                        "required", List.of("task_id")))
                        .readOnly(false)
                        .concurrencySafe(false));
        this.ctx = ctx;
    }

    /** 【响应式异步工具调用 | 返回 Mono】停止或取消指定子任务，并发布槽位释放事件拉起排队任务。 */
    @Override
    public Mono<ToolResultBlock> callAsync(ToolCallParam parameter) {
        try {
            String taskId = SupervisorToolSupport.str(parameter.getInput(), "task_id");
            String reason = SupervisorToolSupport.str(parameter.getInput(), "reason");
            if (taskId.isBlank()) {
                return Mono.just(
                        SupervisorToolSupport.error(parameter, getName(), ctx.objectMapper(), "task_id 不能为空"));
            }
            CancelResult res =
                    ctx.taskDispatcher()
                            .cancelSubagentTask(taskId, ctx.conversationId(), ctx.operNo(), reason);
            Map<String, Object> payload = new LinkedHashMap<>();
            payload.put("task_id", res.taskId());
            payload.put("status", res.status());
            payload.put("cancelled", res.cancelled());
            payload.put("message", res.message());
            return Mono.just(
                    SupervisorToolSupport.success(parameter, getName(), ctx.objectMapper(), payload));
        } catch (Exception e) {
            return Mono.just(
                    SupervisorToolSupport.error(
                            parameter, getName(), ctx.objectMapper(), "取消子任务失败: " + e.getMessage()));
        }
    }

    /** 【响应式异步权限校验 | 返回 Mono】受控取消当前对话自有子任务，默认放行。 */
    @Override
    public Mono<PermissionDecision> checkPermissions(
            Map<String, Object> input, PermissionContextState permissionContext) {
        return Mono.just(PermissionDecision.allow("Controlled cancel of owned conversation task."));
    }
}
