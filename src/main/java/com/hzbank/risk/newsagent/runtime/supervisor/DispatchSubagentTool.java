package com.hzbank.risk.newsagent.runtime.supervisor;

import com.hzbank.risk.newsagent.entity.platform.PmgAgentEntity;
import com.hzbank.risk.newsagent.service.platform.SubagentTaskDispatcher.DispatchCommand;
import com.hzbank.risk.newsagent.service.platform.SubagentTaskDispatcher.DispatchResult;
import com.hzbank.risk.newsagent.service.platform.WorkflowIntakeGateService.IntakeTurn;
import com.hzbank.risk.newsagent.util.LogSupport;
import com.hzbank.risk.newsagent.util.MdcScope;
import com.hzbank.risk.newsagent.util.MdcUtils;

import io.agentscope.core.message.ToolResultBlock;
import io.agentscope.core.permission.PermissionContextState;
import io.agentscope.core.permission.PermissionDecision;
import io.agentscope.core.tool.ToolBase;
import io.agentscope.core.tool.ToolCallParam;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import lombok.extern.slf4j.Slf4j;

import reactor.core.publisher.Mono;

/**
 * 主智能体受控工具：{@code dispatch_subagent} —— 派发专职子智能体后台异步执行，支持单轮并发多次派发与三级限流排队。
 */
@Slf4j
public final class DispatchSubagentTool extends ToolBase {

    private final SupervisorExecutionContext ctx;
    private final IntakeTurn intake;
    private final Map<String, String> origin = MdcUtils.getCopyOfContextMap();

    /** 构造主智能体子任务派发工具，捕获当前线程 MDC 快照用于异步调用透传。 */
    public DispatchSubagentTool(SupervisorExecutionContext ctx, IntakeTurn intake) {
        super(
                ToolBase.builder()
                        .name("dispatch_subagent")
                        .description(
                                "Dispatch a specialized sub-agent to execute a domain analysis task "
                                        + "asynchronously in the background. "
                                        + "You may call this tool multiple times in a single turn to "
                                        + "dispatch multiple independent tasks concurrently. "
                                        + "Returns task_id, status (running or queued), and "
                                        + "queue_position immediately without blocking.")
                        .inputSchema(
                                Map.of(
                                        "type", "object",
                                        "properties",
                                                Map.of(
                                                        "subagent_id",
                                                                Map.of(
                                                                        "type", "string",
                                                                        "description",
                                                                                "Target sub-agent agent_id or "
                                                                                        + "exact name from the "
                                                                                        + "dispatchable sub-agents "
                                                                                        + "catalog."),
                                                        "task_title",
                                                                Map.of(
                                                                        "type", "string",
                                                                        "description",
                                                                                "Concise Chinese title summarizing "
                                                                                        + "this task (<= 24 chars, "
                                                                                        + "e.g. '恒大清盘风险排查')."),
                                                        "task_brief",
                                                                Map.of(
                                                                        "type", "string",
                                                                        "description",
                                                                                "Complete, self-contained task "
                                                                                        + "instruction for the "
                                                                                        + "sub-agent including target "
                                                                                        + "entity/event, analysis "
                                                                                        + "scope, and any key "
                                                                                        + "constraints."),
                                                        "reference_artifact_ids",
                                                                Map.of(
                                                                        "type", "array",
                                                                        "items", Map.of("type", "string"),
                                                                        "description",
                                                                                "Optional list of artifact IDs from "
                                                                                        + "earlier tasks in this "
                                                                                        + "conversation to copy into "
                                                                                        + "the new task's input/ "
                                                                                        + "directory.")),
                                        "required", List.of("subagent_id", "task_title", "task_brief")))
                        .readOnly(false)
                        .concurrencySafe(false));
        this.ctx = ctx;
        this.intake = intake;
    }

    /** 【响应式异步工具调用 | 返回 Mono】校验子智能体白名单并经调度器异步派发子任务（超限时落库为 queued）。 */
    @Override
    public Mono<ToolResultBlock> callAsync(ToolCallParam parameter) {
        long start = System.nanoTime();
        try (MdcScope ignored = MdcScope.withSnapshot(origin)) {
            Map<String, Object> input = parameter.getInput();
            String requested = SupervisorToolSupport.str(input, "subagent_id");
            String taskTitle = SupervisorToolSupport.str(input, "task_title");
            String taskBrief = SupervisorToolSupport.str(input, "task_brief");
            List<String> refArtifactIds = SupervisorToolSupport.stringList(input, "reference_artifact_ids");

            if (requested.isBlank() || taskBrief.isBlank()) {
                return Mono.just(
                        SupervisorToolSupport.error(
                                parameter, getName(), ctx.objectMapper(), "subagent_id 与 task_brief 均不能为空"));
            }

            Optional<PmgAgentEntity> matched =
                    ctx.allowedSubagents().stream()
                            .filter(
                                    a ->
                                            requested.equalsIgnoreCase(a.getId())
                                                    || (a.getName() != null
                                                            && requested.equalsIgnoreCase(a.getName().trim())))
                            .findFirst();
            if (matched.isEmpty()) {
                String available =
                        ctx.allowedSubagents().stream()
                                .map(a -> a.getName() + "(" + a.getId() + ")")
                                .reduce((x, y) -> x + ", " + y)
                                .orElse("无");
                return Mono.just(
                        SupervisorToolSupport.error(
                                parameter,
                                getName(),
                                ctx.objectMapper(),
                                "未在可调度子智能体白名单中找到: " + requested + "，当前可用: " + available));
            }

            PmgAgentEntity target = matched.get();
            int seq = ctx.nextDispatchSeq();
            String effectiveTitle = taskTitle.isBlank() ? target.getName() + "任务#" + seq : taskTitle;

            log.info("[主智能体] 发起子任务派发 targetAgent={} titleLen={} seq={} refArtifactCount={}",
                    target.getId(), effectiveTitle.length(), seq, refArtifactIds.size());
            Optional<DispatchResult> dispatch =
                    ctx.taskDispatcher()
                            .dispatchSubagent(
                                    new DispatchCommand(
                                            ctx.conversationId(),
                                            ctx.assistantMessageId(),
                                            ctx.requestId(),
                                            seq,
                                            target.getId(),
                                            target.getName(),
                                            ctx.modelName(),
                                            effectiveTitle,
                                            taskBrief,
                                            ctx.operNo(),
                                            ctx.nodeNo(),
                                            0,
                                            refArtifactIds), intake);
            if (dispatch.isEmpty()) {
                return Mono.just(SupervisorToolSupport.success(parameter, getName(), ctx.objectMapper(),
                        Map.of("dispatched", false, "message", intake.supervisorReply())));
            }
            DispatchResult result = dispatch.orElseThrow();
            ctx.recordDispatchedTask(result);

            Map<String, Object> payload = new LinkedHashMap<>();
            payload.put("task_id", result.taskId());
            payload.put("agent_id", result.agentId());
            payload.put("agent_name", result.agentName());
            payload.put("title", result.title());
            payload.put("status", result.status());
            payload.put("queue_position", result.queuePosition());
            payload.put("dispatch_seq", seq);
            payload.put("message", "queued".equals(result.status())
                    ? "当前并发槽位已满，任务已进入持久队列等待自动拉起（当前排第 " + result.queuePosition() + " 位）。"
                    : "子智能体任务已启动并在后台运行。");
            return Mono.just(
                    SupervisorToolSupport.success(parameter, getName(), ctx.objectMapper(), payload));
        } catch (Exception e) {
            log.error("[主智能体] 派发子任务异常 costMs={}", LogSupport.costMs(start), e);
            return Mono.just(
                    SupervisorToolSupport.error(
                            parameter, getName(), ctx.objectMapper(), "派发子智能体失败: " + e.getMessage()));
        }
    }

    /** 【响应式异步权限校验 | 返回 Mono】受控平台工具，已内置白名单与并发限流保护，默认放行。 */
    @Override
    public Mono<PermissionDecision> checkPermissions(
            Map<String, Object> input, PermissionContextState permissionContext) {
        return Mono.just(PermissionDecision.allow("Controlled supervisor subagent dispatch."));
    }
}
