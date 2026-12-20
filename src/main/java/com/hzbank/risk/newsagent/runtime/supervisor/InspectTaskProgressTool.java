package com.hzbank.risk.newsagent.runtime.supervisor;

import com.hzbank.risk.newsagent.common.platform.constant.RecordStatus;
import com.hzbank.risk.newsagent.dto.platform.SessionViews.AgentSessionView;
import com.hzbank.risk.newsagent.dto.platform.SessionViews.AgentStageResultView;
import com.hzbank.risk.newsagent.dto.platform.SessionViews.RunEventView;
import com.hzbank.risk.newsagent.entity.platform.JngAgentSessionEntity;
import com.hzbank.risk.newsagent.entity.platform.JngTaskArtifactEntity;
import io.agentscope.core.message.ToolResultBlock;
import io.agentscope.core.permission.PermissionContextState;
import io.agentscope.core.permission.PermissionDecision;
import io.agentscope.core.tool.ToolBase;
import io.agentscope.core.tool.ToolCallParam;
import reactor.core.publisher.Mono;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/**
 * 主智能体受控工具：{@code inspect_task_progress} —— 深度探查指定子任务的实时阶段摘要、待审核项、最近工具调用事件与归档产物。
 */
public final class InspectTaskProgressTool extends ToolBase {

    private final SupervisorExecutionContext ctx;

    /** 绑定当前对话的任务进度查询上下文。 */
    public InspectTaskProgressTool(SupervisorExecutionContext ctx) {
        super(
                ToolBase.builder()
                        .name("inspect_task_progress")
                        .description(
                                "Inspect task status, queue position, completed stage summaries,"
                                        + " async job progress, pending review, recent events, errors and artifacts.")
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
                                                                                        + "belonging to the "
                                                                                        + "current conversation.")),
                                        "required", List.of("task_id")))
                        .readOnly(true)
                        .concurrencySafe(true));
        this.ctx = ctx;
    }

    /** 【响应式异步工具调用 | 返回 Mono】按归属校验后聚合子任务阶段摘要、最近事件与产物索引。 */
    @Override
    public Mono<ToolResultBlock> callAsync(ToolCallParam parameter) {
        String taskId = SupervisorToolSupport.str(parameter.getInput(), "task_id");
        if (taskId.isBlank()) {
            return Mono.just(
                    SupervisorToolSupport.error(parameter, getName(), ctx.objectMapper(), "task_id 不能为空"));
        }
        Optional<JngAgentSessionEntity> owned =
                ctx.taskRepository().findOwnedSession(taskId, ctx.conversationId(), ctx.operNo());
        if (owned.isEmpty()) {
            return Mono.just(
                    SupervisorToolSupport.error(
                            parameter, getName(), ctx.objectMapper(), "未找到属于当前对话的子任务: " + taskId));
        }

        JngAgentSessionEntity entity = owned.get();
        AgentSessionView view = ctx.sessionQueryRepository().findById(taskId).orElse(null);

        Map<String, Object> payload = new LinkedHashMap<>();
        payload.put("task_id", entity.getId());
        payload.put("agent_id", entity.getAgentId());
        payload.put("title", entity.getTitle());
        payload.put("status", entity.getStatus());
        payload.put("current_stage", entity.getCurrentStage());
        if (RecordStatus.QUEUED.equals(entity.getStatus())) {
            payload.put("queue_position", ctx.taskRepository().computeQueuePosition(entity.getId()));
        }

        if (view != null) {
            payload.put("started_at", view.startedAtStr());
            payload.put("finished_at", view.finishedAtStr());
            payload.put("last_run_error", view.lastRunError());
            if (view.activeAsyncJob() != null) {
                payload.put("active_async_job", view.activeAsyncJob());
            }
            payload.put("has_pending_human_review", view.pendingInteraction() != null);
            if (view.pendingInteraction() != null) {
                payload.put("pending_interaction_id", view.pendingInteraction().id());
            }

            List<Map<String, Object>> stages = new ArrayList<>();
            for (AgentStageResultView s : view.stageResults()) {
                Map<String, Object> item = new LinkedHashMap<>();
                item.put("stage_code", s.stageCode());
                item.put("stage_name", s.stageName());
                item.put("status", s.status());
                item.put("summary", s.summary());
                item.put("created_at", s.createdAtStr());
                stages.add(item);
            }
            payload.put("stage_results", stages);

            List<Map<String, Object>> recentEvents = new ArrayList<>();
            List<RunEventView> evts = view.events();
            int start = Math.max(0, evts.size() - 8);
            for (int i = start; i < evts.size(); i++) {
                RunEventView e = evts.get(i);
                if ("TEXT_BLOCK_DELTA".equals(e.eventType())) {
                    continue;
                }
                Map<String, Object> item = new LinkedHashMap<>();
                item.put("seq", e.sequenceNo());
                item.put("type", e.eventType());
                item.put("time", e.createdAtStr());
                if (e.payloadJson() != null && e.payloadJson().has("tool_name")) {
                    item.put("tool_name", e.payloadJson().get("tool_name").asText());
                }
                recentEvents.add(item);
            }
            payload.put("recent_events", recentEvents);

            if (RecordStatus.SUCCEEDED.equals(view.status()) && view.outputText() != null) {
                String out = view.outputText().trim();
                payload.put("output_preview", out.length() > 600 ? out.substring(0, 600) + "..." : out);
            }
        }

        List<Map<String, Object>> artifacts = new ArrayList<>();
        for (JngTaskArtifactEntity art : ctx.taskRepository().listArtifactsByTask(taskId)) {
            Map<String, Object> item = new LinkedHashMap<>();
            item.put("artifact_id", art.getId());
            item.put("read_target", "artifact:" + art.getId());
            item.put("artifact_type", art.getArtifactType());
            item.put("file_name", art.getFileName());
            item.put("size_bytes", art.getSizeBytes());
            artifacts.add(item);
        }
        payload.put("artifacts", artifacts);

        return Mono.just(
                SupervisorToolSupport.success(parameter, getName(), ctx.objectMapper(), payload));
    }

    /** 【响应式异步权限校验 | 返回 Mono】只读探查当前对话子任务进度，默认放行。 */
    @Override
    public Mono<PermissionDecision> checkPermissions(
            Map<String, Object> input, PermissionContextState permissionContext) {
        return Mono.just(PermissionDecision.allow("Read-only task progress inspection."));
    }
}
