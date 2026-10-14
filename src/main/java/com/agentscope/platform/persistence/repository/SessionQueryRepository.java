package com.agentscope.platform.persistence.repository;

import com.agentscope.platform.dto.SessionViews.AgentMessageView;
import com.agentscope.platform.dto.SessionViews.AgentSessionView;
import com.agentscope.platform.dto.SessionViews.AgentStageResultView;
import com.agentscope.platform.dto.SessionViews.HumanInteractionView;
import com.agentscope.platform.dto.SessionViews.RunEventView;
import com.agentscope.platform.persistence.mapper.JngAgentMessageMapper;
import com.agentscope.platform.persistence.mapper.JngAgentRunEventMapper;
import com.agentscope.platform.persistence.mapper.JngAgentRunMapper;
import com.agentscope.platform.persistence.mapper.JngAgentSessionMapper;
import com.agentscope.platform.persistence.mapper.JngAgentStageResultMapper;
import com.agentscope.platform.persistence.mapper.JngHumanInteractionMapper;
import com.agentscope.platform.persistence.projection.AgentSessionSummaryProjection;
import com.agentscope.platform.persistence.support.JsonColumnMapper;
import com.agentscope.platform.persistence.support.QueryParameters;
import com.agentscope.platform.runtime.HumanInteractionContractService;

import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/** SessionQueryRepository 持久层聚合适配器，协调 Mapper 结果与业务对象转换。 */
@Repository
@lombok.RequiredArgsConstructor
public class SessionQueryRepository {

    private final JngAgentSessionMapper jngAgentSessionMapper;

    private final JngAgentRunEventMapper jngAgentRunEventMapper;

    private final JngAgentMessageMapper jngAgentMessageMapper;

    private final JngHumanInteractionMapper jngHumanInteractionMapper;

    private final JngAgentRunMapper jngAgentRunMapper;

    private final JngAgentStageResultMapper jngAgentStageResultMapper;

    private final JsonColumnMapper jsonColumnMapper;

    private final HumanInteractionContractService humanInteractionContracts;

    /** 查询并返回匹配的业务数据。 */
    public List<AgentSessionView> findRecent() {
        List<SessionRow> rows =
                jngAgentSessionMapper.findRecent(Map.of()).stream()
                        .map(SessionQueryRepository::mapSessionRow)
                        .toList();
        return loadAggregates(rows, false);
    }

    /** 查询并返回匹配的业务数据。 */
    public Optional<AgentSessionView> findById(String sessionId) {
        List<SessionRow> rows =
                jngAgentSessionMapper.findById(Map.of("id", sessionId)).stream()
                        .map(SessionQueryRepository::mapSessionRow)
                        .toList();
        return loadAggregates(rows, true).stream().findFirst();
    }

    /** 加载持久化数据并整理为业务对象。 */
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
                                        row.finishedAt(),
                                        row.createdAt(),
                                        row.updatedAt(),
                                        errors.get(row.id()),
                                        interactions.get(row.id()),
                                        messages.getOrDefault(row.id(), List.of()),
                                        stageResults.getOrDefault(row.id(), List.of()),
                                        includeEvents ? loadEvents(row.id()) : List.of(),
                                        row.modelName()))
                .toList();
    }

    /** 加载持久化数据并整理为业务对象。 */
    private List<RunEventView> loadEvents(String sessionId) {

        return jngAgentRunEventMapper.loadEvents(Map.of("sessionId", sessionId)).stream()
                .map(
                        data ->
                                new RunEventView(
                                        data.getId(),
                                        data.getRunId(),
                                        data.getSequenceNo(),
                                        data.getEventType(),
                                        jsonColumnMapper.objectNode(data.getPayloadJson()),
                                        data.getCreatedAt()))
                .toList();
    }

    /** 加载持久化数据并整理为业务对象。 */
    private Map<String, List<AgentMessageView>> loadMessages(List<String> sessionIds) {

        Map<String, List<AgentMessageView>> result = new LinkedHashMap<>();
        jngAgentMessageMapper
                .loadMessages(parameters(sessionIds))
                .forEach(
                        data -> {
                            AgentMessageView message =
                                    new AgentMessageView(
                                            data.getId(),
                                            data.getSequenceNo(),
                                            data.getRole(),
                                            data.getContent(),
                                            jsonColumnMapper.objectNode(data.getMetadataJson()),
                                            data.getCreatedAt());
                            add(result, data.getSessionId(), message);
                        });
        return result;
    }

    /** 加载持久化数据并整理为业务对象。 */
    private Map<String, HumanInteractionView> loadPendingInteractions(List<String> sessionIds) {

        Map<String, HumanInteractionView> result = new LinkedHashMap<>();
        jngHumanInteractionMapper
                .loadPendingInteractions(parameters(sessionIds))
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
                                            data.getRespondedAt());
                            result.putIfAbsent(data.getSessionId(), interaction);
                        });
        return result;
    }

    /** 加载持久化数据并整理为业务对象。 */
    private Map<String, String> loadLatestRunErrors(List<String> sessionIds) {

        Map<String, String> result = new LinkedHashMap<>();
        Map<String, Boolean> seen = new LinkedHashMap<>();
        jngAgentRunMapper
                .loadLatestRunErrors(parameters(sessionIds))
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

    /** 加载持久化数据并整理为业务对象。 */
    private Map<String, List<AgentStageResultView>> loadStageResults(List<String> sessionIds) {

        Map<String, List<AgentStageResultView>> result = new LinkedHashMap<>();
        jngAgentStageResultMapper
                .loadStageResults(parameters(sessionIds))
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
                                            data.getCreatedAt());
                            add(result, data.getSessionId(), stageResult);
                        });
        return result;
    }

    /** 处理 parameters 对应的业务逻辑。 */
    private QueryParameters parameters(List<String> sessionIds) {
        return new QueryParameters("sessionIds", sessionIds);
    }

    /** 处理 add 对应的业务逻辑。 */
    private static <T> void add(Map<String, List<T>> values, String key, T value) {
        values.computeIfAbsent(key, ignored -> new ArrayList<>()).add(value);
    }

    /** 将类型化持久对象转换为业务视图。 */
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

    /** SessionRow 类型，封装当前模块的数据与行为。 */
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
