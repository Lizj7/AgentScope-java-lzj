package com.hzbank.risk.newsagent.dto.platform;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.annotation.JsonProperty;

import java.time.LocalDateTime;
import java.util.List;

/** SessionViews 类型，封装当前模块的数据与行为。 */
public final class SessionViews {

    /** 创建业务对象并返回处理结果。 */
    private SessionViews() {}

    /** AgentSessionView 类型，封装当前模块的数据与行为。 */
    public record AgentSessionView(
            String id,
            String agentId,
            String title,
            String status,
            String currentStage,
            String inputText,
            String outputText,
            LocalDateTime startedAt,
            String startedAtStr,
            LocalDateTime finishedAt,
            String finishedAtStr,
            LocalDateTime createdAt,
            String createdAtStr,
            LocalDateTime updatedAt,
            String updatedAtStr,
            String lastRunError,
            HumanInteractionView pendingInteraction,
            List<AgentMessageView> messages,
            List<AgentStageResultView> stageResults,
            List<RunEventView> events,
            String modelName,
            @JsonProperty("active_async_job") AsyncServiceJobView activeAsyncJob) {}

    /** 仅暴露进行中作业的进度，不返回请求、租约和 SDK 检查点。 */
    public record AsyncServiceJobView(@JsonProperty("job_id") String jobId,
            @JsonProperty("tool_name") String toolName, String status,
            @JsonProperty("progress_json") JsonNode progressJson) {}

    /** RunEventView 类型，封装当前模块的数据与行为。 */
    public record RunEventView(
            String id,
            String runId,
            int sequenceNo,
            String eventType,
            JsonNode payloadJson,
            LocalDateTime createdAt,
            String createdAtStr) {}

    /** HumanInteractionView 类型，封装当前模块的数据与行为。 */
    public record HumanInteractionView(
            String id,
            String sessionId,
            String runId,
            String status,
            JsonNode requestJson,
            JsonNode responseJson,
            LocalDateTime createdAt,
            String createdAtStr,
            LocalDateTime respondedAt,
            String respondedAtStr) {}

    /** AgentMessageView 类型，封装当前模块的数据与行为。 */
    public record AgentMessageView(
            String id,
            int sequenceNo,
            String role,
            String content,
            JsonNode metadataJson,
            LocalDateTime createdAt,
            String createdAtStr) {}

    /** AgentStageResultView 类型，封装当前模块的数据与行为。 */
    public record AgentStageResultView(
            String id,
            String runId,
            int sequenceNo,
            String stageCode,
            String stageName,
            String status,
            String summary,
            String contentMarkdown,
            JsonNode dataJson,
            LocalDateTime createdAt,
            String createdAtStr) {}
}
