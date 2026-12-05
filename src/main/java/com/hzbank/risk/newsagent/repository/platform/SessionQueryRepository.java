package com.hzbank.risk.newsagent.repository.platform;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.hzbank.risk.newsagent.constant.DateTimeConstant;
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

    private List<AgentSessionView> loadAggregates(List<SessionRow> rows, boolean includeEvents) {
        if (rows.isEmpty()) {
            return List.of();
        }
        List<String> sessionIds = rows.stream().map(SessionRow::id).toList();
        Map<String, List<AgentMessageView>> messages = loadMessages(sessionIds);
        Map<String, HumanInteractionView> interactions = loadPendingInteractions(sessionIds);
        Map<String, String> errors = loadLatestRunErrors(sessionIds);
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
                                        row.modelName()))
                .toList();
    }

    private List<RunEventView> loadEvents(String sessionId) {
        return jngAgentRunEventMapper.loadLatestRunEventsBySessionId(sessionId).stream()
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

    private static String formatDateTime(LocalDateTime t) {
        return t == null ? null : t.format(DATE_TIME_FORMATTER);
    }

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
