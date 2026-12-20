package com.hzbank.risk.newsagent.repository.platform;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.hzbank.risk.newsagent.constant.DateTimeConstant;
import com.hzbank.risk.newsagent.common.platform.constant.RecordStatus;
import com.hzbank.risk.newsagent.dto.platform.SessionViews.AsyncServiceJobView;
import com.hzbank.risk.newsagent.entity.platform.JngAsyncServiceJobEntity;
import com.hzbank.risk.newsagent.mapper.platform.JngAsyncServiceJobMapper;
import com.hzbank.risk.newsagent.dto.platform.SessionViews.AgentMessageView;
import com.hzbank.risk.newsagent.dto.platform.SessionViews.AgentSessionView;
import com.hzbank.risk.newsagent.dto.platform.SessionViews.AgentStageResultView;
import com.hzbank.risk.newsagent.dto.platform.SessionViews.HumanInteractionView;
import com.hzbank.risk.newsagent.dto.platform.SessionViews.RunEventView;
import com.hzbank.risk.newsagent.entity.platform.JngAgentMessageEntity;
import com.hzbank.risk.newsagent.entity.platform.JngAgentRunEntity;
import com.hzbank.risk.newsagent.entity.platform.JngAgentStageResultEntity;
import com.hzbank.risk.newsagent.entity.platform.JngHumanInteractionEntity;
import com.hzbank.risk.newsagent.mapper.platform.JngAgentMessageMapper;
import com.hzbank.risk.newsagent.mapper.platform.JngAgentRunEventMapper;
import com.hzbank.risk.newsagent.mapper.platform.JngAgentRunMapper;
import com.hzbank.risk.newsagent.mapper.platform.JngAgentSessionMapper;
import com.hzbank.risk.newsagent.mapper.platform.JngAgentStageResultMapper;
import com.hzbank.risk.newsagent.mapper.platform.JngHumanInteractionMapper;
import com.hzbank.risk.newsagent.mapper.platform.projection.AgentSessionSummaryProjection;
import com.hzbank.risk.newsagent.mapper.platform.support.JsonColumnMapper;
import com.hzbank.risk.newsagent.runtime.HumanInteractionContractService;

import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/** 智能体会话读操作仓储（单表关联明细使用 MyBatis-Plus Wrapper，摘要子查询使用强类型 XML）。 */
@Repository
@lombok.RequiredArgsConstructor
public class SessionQueryRepository {

    /** 覆盖会话详情和任务进度探查，排除工具参数与结果增量。 */
    private static final List<String> DISPLAY_EVENT_TYPES = List.of(
            "THINKING_BLOCK_DELTA", "TEXT_BLOCK_DELTA", "TOOL_CALL_START", "TOOL_RESULT_END",
            "ASYNC_SERVICE_DISPATCHED", "ASYNC_SERVICE_PROGRESS", "ASYNC_SERVICE_COMPLETED",
            "ASYNC_SERVICE_FAILED", "FINAL_MESSAGE", "RUN_ERROR", "MODEL_CALL_START", "MODEL_CALL_END",
            "REQUIRE_EXTERNAL_EXECUTION", "CONTEXT_COMPACTED", "TOOL_CALL_TURN_TRUNCATED",
            "WORKFLOW_GUARD_CONTINUATION", "WORKFLOW_GATE_REJECTED",
            "SANDBOX_SCRIPT_GUARD_BLOCKED", "SKILL_ASSET_CHECK_FAILED");

    private static final DateTimeFormatter DATE_TIME_FORMATTER =
            DateTimeFormatter.ofPattern(DateTimeConstant.DATE_TIME_PATTERN);

    private final JngAgentSessionMapper jngAgentSessionMapper;

    private final JngAgentRunEventMapper jngAgentRunEventMapper;

    private final JngAgentMessageMapper jngAgentMessageMapper;

    private final JngHumanInteractionMapper jngHumanInteractionMapper;

    private final JngAgentRunMapper jngAgentRunMapper;

    private final JngAgentStageResultMapper jngAgentStageResultMapper;

    private final JsonColumnMapper jsonColumnMapper;
    private final HumanInteractionContractService humanInteractionContracts;
    private final JngAsyncServiceJobMapper asyncJobs;

    /** 仅对调用方已校验归属的挂起会话批量读取进度。 */
    public Map<String, AsyncServiceJobView> activeJobs(List<String> sessionIds) {
        if (sessionIds.isEmpty()) {
            return Map.of();
        }
        Map<String, AsyncServiceJobView> views = new LinkedHashMap<>();
        var rows = asyncJobs.selectList(new LambdaQueryWrapper<JngAsyncServiceJobEntity>()
                .select(JngAsyncServiceJobEntity::getId, JngAsyncServiceJobEntity::getSessionId,
                        JngAsyncServiceJobEntity::getToolName, JngAsyncServiceJobEntity::getStatus,
                        JngAsyncServiceJobEntity::getProgressJson)
                .in(JngAsyncServiceJobEntity::getSessionId, sessionIds)
                .in(JngAsyncServiceJobEntity::getStatus, RecordStatus.QUEUED, RecordStatus.RUNNING));
        for (var row : rows) {
            views.put(row.getSessionId(), new AsyncServiceJobView(row.getId(), row.getToolName(), row.getStatus(),
                    row.getProgressJson() == null ? null : jsonColumnMapper.objectNode(row.getProgressJson())));
        }
        return views;
    }

    /** 查询当前操作员最近 100 条会话聚合视图（operNo 为空时退化为全量）。 */
    public List<AgentSessionView> findRecent(String operNo) {
        String normalizedOperNo = (operNo != null && !operNo.isBlank()) ? operNo : null;
        List<SessionRow> rows =
                jngAgentSessionMapper.findRecentSummaries(normalizedOperNo).stream()
                        .map(SessionQueryRepository::mapSessionRow)
                        .toList();
        return loadAggregates(rows, false);
    }

    /** 用户可见查询（带 operNo 过滤防越权），用于详情接口。 */
    public Optional<AgentSessionView> findUser(String sessionId, String operNo) {
        String normalizedOperNo = (operNo != null && !operNo.isBlank()) ? operNo : null;
        List<SessionRow> rows =
                jngAgentSessionMapper.findSummaryById(sessionId, normalizedOperNo).stream()
                        .map(SessionQueryRepository::mapSessionRow)
                        .toList();
        return loadAggregates(rows, true).stream().findFirst();
    }

    /** 内部流程查询（不带 operNo 过滤），用于 send/resume/retry 等命令链路。 */
    public Optional<AgentSessionView> findById(String sessionId) {
        List<SessionRow> rows =
                jngAgentSessionMapper.findSummaryById(sessionId, null).stream()
                        .map(SessionQueryRepository::mapSessionRow)
                        .toList();
        return loadAggregates(rows, true).stream().findFirst();
    }

    /** 按会话批量组装消息、阶段结果、挂起状态及可选事件。 */
    private List<AgentSessionView> loadAggregates(List<SessionRow> rows, boolean includeEvents) {
        if (rows.isEmpty()) {
            return List.of();
        }
        List<String> sessionIds = rows.stream().map(SessionRow::id).toList();
        Map<String, List<AgentMessageView>> messages = loadMessages(sessionIds);
        Map<String, HumanInteractionView> interactions = loadPendingInteractions(sessionIds);
        Map<String, String> errors = loadLatestRunErrors(sessionIds);
        var active = activeJobs(rows.stream().filter(row -> RecordStatus.WAITING_ASYNC_JOB.equals(row.status()))
                .map(SessionRow::id).toList());
        Map<String, List<AgentStageResultView>> stageResults = loadStageResults(sessionIds);
        return rows.stream()
                .map(
                        row ->
                                new AgentSessionView(
                                        row.id(),
                                        row.agentId(),
                                        row.title(),
                                        row.status(),
                                        row.currentStage(),
                                        row.inputText(),
                                        row.outputText(),
                                        row.startedAt(),
                                        formatDateTime(row.startedAt()),
                                        row.finishedAt(),
                                        formatDateTime(row.finishedAt()),
                                        row.createdAt(),
                                        formatDateTime(row.createdAt()),
                                        row.updatedAt(),
                                        formatDateTime(row.updatedAt()),
                                        errors.get(row.id()),
                                        interactions.get(row.id()),
                                        messages.getOrDefault(row.id(), List.of()),
                                        stageResults.getOrDefault(row.id(), List.of()),
                                        includeEvents ? loadEvents(row.id()) : List.of(),
                                        row.modelName(), active.get(row.id())))
                .toList();
    }

    /** 读取会话跨运行的有效时间线，保留挂起和断点续跑前已产出结果的运行。 */
    private List<RunEventView> loadEvents(String sessionId) {
        return jngAgentRunEventMapper.loadSessionTimelineEvents(sessionId, DISPLAY_EVENT_TYPES, 2000).stream()
                .map(
                        data ->
                                new RunEventView(
                                        data.getId(),
                                        data.getRunId(),
                                        data.getSequenceNo(),
                                        data.getEventType(),
                                        jsonColumnMapper.objectNode(data.getPayloadJson()),
                                        data.getCreatedAt(),
                                        formatDateTime(data.getCreatedAt())))
                .toList();
    }

    /** 批量读取消息并按会话分组。 */
    private Map<String, List<AgentMessageView>> loadMessages(List<String> sessionIds) {
        Map<String, List<AgentMessageView>> result = new LinkedHashMap<>();
        jngAgentMessageMapper
                .selectList(
                        new LambdaQueryWrapper<JngAgentMessageEntity>()
                                .in(JngAgentMessageEntity::getSessionId, sessionIds)
                                .orderByAsc(JngAgentMessageEntity::getSessionId)
                                .orderByAsc(JngAgentMessageEntity::getSequenceNo))
                .forEach(
                        data -> {
                            AgentMessageView message =
                                    new AgentMessageView(
                                            data.getId(),
                                            data.getSequenceNo(),
                                            data.getRole(),
                                            data.getContent(),
                                            jsonColumnMapper.objectNode(data.getMetadataJson()),
                                            data.getCreatedAt(),
                                            formatDateTime(data.getCreatedAt()));
                            result.computeIfAbsent(data.getSessionId(), ignored -> new ArrayList<>())
                                    .add(message);
                        });
        return result;
    }

    /** 按会话提取待处理的人工交互。 */
    private Map<String, HumanInteractionView> loadPendingInteractions(List<String> sessionIds) {
        Map<String, HumanInteractionView> result = new LinkedHashMap<>();
        jngHumanInteractionMapper
                .selectList(
                        new LambdaQueryWrapper<JngHumanInteractionEntity>()
                                .in(JngHumanInteractionEntity::getSessionId, sessionIds)
                                .eq(JngHumanInteractionEntity::getStatus, "pending")
                                .orderByAsc(JngHumanInteractionEntity::getSessionId)
                                .orderByDesc(JngHumanInteractionEntity::getCreatedAt))
                .forEach(
                        data -> {
                            Object responseJson = data.getResponseJson();
                            HumanInteractionView interaction =
                                    new HumanInteractionView(
                                            data.getId(),
                                            data.getSessionId(),
                                            data.getRunId(),
                                            data.getStatus(),
                                            humanInteractionContracts.normalizeForRead(
                                                    jsonColumnMapper.objectNode(
                                                            data.getRequestJson())),
                                            responseJson == null
                                                    ? null
                                                    : jsonColumnMapper.objectNode(responseJson),
                                            data.getCreatedAt(),
                                            formatDateTime(data.getCreatedAt()),
                                            data.getRespondedAt(),
                                            formatDateTime(data.getRespondedAt()));
                            result.putIfAbsent(data.getSessionId(), interaction);
                        });
        return result;
    }

    /** 按会话取得最近运行的错误信息。 */
    private Map<String, String> loadLatestRunErrors(List<String> sessionIds) {
        Map<String, String> result = new LinkedHashMap<>();
        Map<String, Boolean> seen = new LinkedHashMap<>();
        jngAgentRunMapper
                .selectList(
                        new LambdaQueryWrapper<JngAgentRunEntity>()
                                .select(
                                        JngAgentRunEntity::getSessionId,
                                        JngAgentRunEntity::getErrorMessage)
                                .in(JngAgentRunEntity::getSessionId, sessionIds)
                                .orderByAsc(JngAgentRunEntity::getSessionId)
                                .orderByDesc(JngAgentRunEntity::getCreatedAt))
                .forEach(
                        data -> {
                            String sessionId = data.getSessionId();
                            if (!seen.containsKey(sessionId)) {
                                result.put(sessionId, data.getErrorMessage());
                                seen.put(sessionId, true);
                            }
                        });
        return result;
    }

    /** 批量读取阶段产物并按会话分组。 */
    private Map<String, List<AgentStageResultView>> loadStageResults(List<String> sessionIds) {
        Map<String, List<AgentStageResultView>> result = new LinkedHashMap<>();
        jngAgentStageResultMapper
                .selectList(
                        new LambdaQueryWrapper<JngAgentStageResultEntity>()
                                .in(JngAgentStageResultEntity::getSessionId, sessionIds)
                                .orderByAsc(JngAgentStageResultEntity::getSessionId)
                                .orderByAsc(JngAgentStageResultEntity::getSequenceNo))
                .forEach(
                        data -> {
                            AgentStageResultView stageResult =
                                    new AgentStageResultView(
                                            data.getId(),
                                            data.getRunId(),
                                            data.getSequenceNo(),
                                            data.getStageCode(),
                                            data.getStageName(),
                                            data.getStatus(),
                                            data.getSummary(),
                                            data.getContentMarkdown(),
                                            jsonColumnMapper.objectNode(data.getDataJson()),
                                            data.getCreatedAt(),
                                            formatDateTime(data.getCreatedAt()));
                            result.computeIfAbsent(data.getSessionId(), ignored -> new ArrayList<>())
                                    .add(stageResult);
                        });
        return result;
    }

    /** 将非空时间转换为会话视图的日期格式。 */
    private static String formatDateTime(LocalDateTime t) {
        return t == null ? null : t.format(DATE_TIME_FORMATTER);
    }

    /** 将查询投影转换为聚合所需的会话摘要。 */
    private static SessionRow mapSessionRow(AgentSessionSummaryProjection data) {
        return new SessionRow(
                data.getId(),
                data.getAgentId(),
                data.getTitle(),
                data.getStatus(),
                data.getCurrentStage(),
                data.getInputText(),
                data.getOutputText(),
                data.getStartedAt(),
                data.getFinishedAt(),
                data.getCreatedAt(),
                data.getUpdatedAt(),
                data.getModelName());
    }

    /** 会话视图聚合前的基础信息。 */
    private record SessionRow(
            String id,
            String agentId,
            String title,
            String status,
            String currentStage,
            String inputText,
            String outputText,
            LocalDateTime startedAt,
            LocalDateTime finishedAt,
            LocalDateTime createdAt,
            LocalDateTime updatedAt,
            String modelName) {}
}
