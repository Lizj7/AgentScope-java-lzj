package com.hzbank.risk.newsagent.runtime.supervisor;

import com.hzbank.risk.newsagent.common.platform.constant.RecordStatus;
import com.hzbank.risk.newsagent.entity.platform.JngAgentSessionEntity;
import com.hzbank.risk.newsagent.entity.platform.JngTaskArtifactEntity;
import com.hzbank.risk.newsagent.entity.platform.PmgAgentEntity;
import io.agentscope.core.message.ToolResultBlock;
import io.agentscope.core.permission.PermissionContextState;
import io.agentscope.core.permission.PermissionDecision;
import io.agentscope.core.tool.ToolBase;
import io.agentscope.core.tool.ToolCallParam;
import reactor.core.publisher.Mono;

import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * 主智能体受控工具：{@code list_conversation_tasks} —— 查询当前对话下所有子任务的最新状态、阶段、排队位次与归档产物列表。
 */
public final class ListConversationTasksTool extends ToolBase {

    private static final DateTimeFormatter TS = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");
    private final SupervisorExecutionContext ctx;

    /** 绑定任务列表查询所用的对话上下文。 */
    public ListConversationTasksTool(SupervisorExecutionContext ctx) {
        super(
                ToolBase.builder()
                        .name("list_conversation_tasks")
                        .description(
                                "List tasks in this conversation with live status, current stage,"
                                        + " waiting_async_job progress, queue position and archived artifacts.")
                        .inputSchema(Map.of("type", "object", "properties", Map.of(), "required", List.of()))
                        .readOnly(true)
                        .concurrencySafe(true));
        this.ctx = ctx;
    }

    /** 【响应式异步工具调用 | 返回 Mono】实时查询当前对话下全部子任务及归档产物状态。 */
    @Override
    public Mono<ToolResultBlock> callAsync(ToolCallParam parameter) {
        Map<String, String> agentNames = new LinkedHashMap<>();
        for (PmgAgentEntity a : ctx.allowedSubagents()) {
            agentNames.put(a.getId(), a.getName());
        }
        List<JngAgentSessionEntity> sessions =
                ctx.taskRepository().listSessionsByConversation(ctx.conversationId());
        List<JngTaskArtifactEntity> allArts =
                ctx.taskRepository().listArtifactsByConversation(ctx.conversationId());
        Map<String, List<Map<String, Object>>> artByTask = new LinkedHashMap<>();
        for (JngTaskArtifactEntity art : allArts) {
            Map<String, Object> item = new LinkedHashMap<>();
            item.put("artifact_id", art.getId());
            item.put("read_target", "artifact:" + art.getId());
            item.put("artifact_type", art.getArtifactType());
            item.put("file_name", art.getFileName());
            item.put("size_bytes", art.getSizeBytes());
            artByTask.computeIfAbsent(art.getTaskSessionId(), k -> new ArrayList<>()).add(item);
        }

        var active = ctx.sessionQueryRepository().activeJobs(sessions.stream()
                .filter(s -> RecordStatus.WAITING_ASYNC_JOB.equals(s.getStatus()))
                .map(JngAgentSessionEntity::getId).toList());
        List<Map<String, Object>> tasks = new ArrayList<>();
        for (JngAgentSessionEntity s : sessions) {
            Map<String, Object> item = new LinkedHashMap<>();
            item.put("task_id", s.getId());
            item.put("agent_id", s.getAgentId());
            item.put("agent_name", agentNames.getOrDefault(s.getAgentId(), s.getAgentId()));
            item.put("title", s.getTitle());
            item.put("status", s.getStatus());
            if (active.containsKey(s.getId())) {
                item.put("active_async_job", active.get(s.getId()));
            }
            item.put("current_stage", s.getCurrentStage());
            if (RecordStatus.QUEUED.equals(s.getStatus())) {
                item.put("queue_position", ctx.taskRepository().computeQueuePosition(s.getId()));
            }
            item.put("created_at", s.getCreatedAt() == null ? null : TS.format(s.getCreatedAt()));
            item.put("started_at", s.getStartedAt() == null ? null : TS.format(s.getStartedAt()));
            item.put("finished_at", s.getFinishedAt() == null ? null : TS.format(s.getFinishedAt()));
            item.put("artifacts", artByTask.getOrDefault(s.getId(), List.of()));
            tasks.add(item);
        }

        Map<String, Object> payload = new LinkedHashMap<>();
        payload.put("conversation_id", ctx.conversationId());
        payload.put("total", tasks.size());
        payload.put("tasks", tasks);
        return Mono.just(
                SupervisorToolSupport.success(parameter, getName(), ctx.objectMapper(), payload));
    }

    /** 【响应式异步权限校验 | 返回 Mono】只读查询当前对话子任务列表，默认放行。 */
    @Override
    public Mono<PermissionDecision> checkPermissions(
            Map<String, Object> input, PermissionContextState permissionContext) {
        return Mono.just(PermissionDecision.allow("Read-only conversation task list."));
    }
}
