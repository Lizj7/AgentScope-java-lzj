package com.agentscope.platform.persistence.repository;

import com.agentscope.platform.common.constant.ChatLimits;
import com.agentscope.platform.common.constant.MessageRoles;
import com.agentscope.platform.common.constant.RecordStatus;
import com.agentscope.platform.persistence.mapper.JngAgentMessageMapper;
import com.agentscope.platform.persistence.mapper.JngAgentRunEventMapper;
import com.agentscope.platform.persistence.mapper.JngAgentRunMapper;
import com.agentscope.platform.persistence.mapper.JngAgentSessionMapper;
import com.agentscope.platform.persistence.mapper.JngAgentStageResultMapper;
import com.agentscope.platform.persistence.mapper.JngHumanInteractionMapper;
import com.agentscope.platform.persistence.support.JsonColumnMapper;
import com.agentscope.platform.persistence.support.QueryParameters;
import com.agentscope.platform.runtime.RuntimeModels.ExternalResult;
import com.agentscope.platform.runtime.RuntimeModels.RuntimeCheckpoint;
import com.fasterxml.jackson.databind.JsonNode;

import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

/** SessionCommandRepository 持久层聚合适配器，协调 Mapper 结果与业务对象转换。 */
@Repository
@lombok.RequiredArgsConstructor
public class SessionCommandRepository {

    private final JngAgentSessionMapper jngAgentSessionMapper;

    private final JngHumanInteractionMapper jngHumanInteractionMapper;

    private final JngAgentMessageMapper jngAgentMessageMapper;

    private final JngAgentStageResultMapper jngAgentStageResultMapper;

    private final JngAgentRunEventMapper jngAgentRunEventMapper;

    private final JngAgentRunMapper jngAgentRunMapper;

    private final JsonColumnMapper jsonColumnMapper;

    /** 写入业务记录并保留历史数据。 */
    public CreatedSession insertSession(
            String agentId,
            String modelName,
            String inputText,
            Object workflowSpec,
            Object workflowState,
            Object bindingSnapshot,
            Object stateEnvelope) {
        String sessionId = UUID.randomUUID().toString();
        String runId = UUID.randomUUID().toString();
        LocalDateTime now = LocalDateTime.now(ZoneOffset.UTC);
        String title = inputText.strip().replaceAll("[\\r\\n]+", " ");
        if (title.length() > ChatLimits.MAX_TITLE_LENGTH) {
            title = title.substring(0, ChatLimits.MAX_TITLE_LENGTH);
        }

        jngAgentSessionMapper.insertSession(
                new QueryParameters()
                        .addValue("id", sessionId)
                        .addValue("agentId", agentId)
                        .addValue("title", title)
                        .addValue("inputText", inputText)
                        .addValue("stateJson", jsonColumnMapper.toJson(stateEnvelope))
                        .addValue("workflowSpec", jsonColumnMapper.toJson(workflowSpec))
                        .addValue("workflowState", jsonColumnMapper.toJson(workflowState))
                        .addValue("bindingSnapshot", jsonColumnMapper.toJson(bindingSnapshot))
                        .addValue("startedAt", now));
        insertMessage(sessionId, 1, MessageRoles.USER, inputText, Map.of());
        insertRun(runId, sessionId, agentId, "workflow", "queued", inputText, modelName, now);
        return new CreatedSession(sessionId, runId);
    }

    /** 写入业务记录并保留历史数据。 */
    public String insertDebugRun(String agentId, String inputText, String modelName) {
        String runId = UUID.randomUUID().toString();
        insertRun(
                runId,
                null,
                agentId,
                "debug",
                RecordStatus.RUNNING,
                inputText,
                modelName,
                LocalDateTime.now(ZoneOffset.UTC));
        return runId;
    }

    /** 锁定目标记录，保证后续变更的一致性。 */
    public Optional<LockedSession> lockSession(String sessionId) {

        return jngAgentSessionMapper.lockSession(Map.of("id", sessionId)).stream()
                .map(
                        data ->
                                new LockedSession(
                                        data.getId(),
                                        data.getAgentId(),
                                        data.getStatus(),
                                        data.getCurrentStage(),
                                        data.getInputText(),
                                        nullableObject(data.getStateJson()),
                                        nullableObject(data.getWorkflowSpecJson()),
                                        nullableObject(data.getWorkflowStateJson()),
                                        jsonColumnMapper.arrayNode(data.getBindingSnapshotJson())))
                .toList()
                .stream()
                .findFirst();
    }

    /** 锁定目标记录，保证后续变更的一致性。 */
    public Optional<LockedInteraction> lockInteraction(String interactionId) {

        return jngHumanInteractionMapper.lockInteraction(Map.of("id", interactionId)).stream()
                .map(
                        data ->
                                new LockedInteraction(
                                        data.getId(),
                                        data.getSessionId(),
                                        data.getRunId(),
                                        data.getReplyId(),
                                        data.getToolCallId(),
                                        data.getToolName(),
                                        data.getStatus(),
                                        jsonColumnMapper.objectNode(data.getRequestJson())))
                .toList()
                .stream()
                .findFirst();
    }

    /** 处理 startRecoveryRun 对应的业务逻辑。 */
    public String startRecoveryRun(LockedSession session, String modelName, String inputText) {
        String runId = UUID.randomUUID().toString();
        LocalDateTime now = LocalDateTime.now(ZoneOffset.UTC);
        jngAgentSessionMapper.markSessionRunning(Map.of("id", session.id()));
        insertRun(
                runId,
                session.id(),
                session.agentId(),
                "workflow_recovery",
                "queued",
                inputText,
                modelName,
                now);
        return runId;
    }

    /** 处理 consumeInteraction 对应的业务逻辑。 */
    public ResumeRun consumeInteraction(
            LockedSession session,
            LockedInteraction interaction,
            String modelName,
            JsonNode response,
            JsonNode workflowState) {
        LocalDateTime now = LocalDateTime.now(ZoneOffset.UTC);
        String runId = UUID.randomUUID().toString();
        jngHumanInteractionMapper.respondToInteraction(
                new QueryParameters()
                        .addValue("id", interaction.id())
                        .addValue("response", response.toString())
                        .addValue("respondedAt", now));
        jngAgentSessionMapper.resumeRun(
                new QueryParameters()
                        .addValue("id", session.id())
                        .addValue("workflowState", workflowState.toString()));
        int sequence = nextMessageSequence(session.id());
        insertMessage(
                session.id(),
                sequence,
                MessageRoles.USER,
                response.toString(),
                Map.of("interaction_id", interaction.id(), "kind", "human_review"));
        insertRun(
                runId,
                session.id(),
                session.agentId(),
                "workflow_resume",
                "queued",
                response.toString(),
                modelName,
                now);
        ExternalResult external =
                new ExternalResult(
                        interaction.id(),
                        interaction.replyId(),
                        interaction.toolCallId(),
                        interaction.toolName(),
                        response,
                        session.stateJson(),
                        session.workflowStateJson(),
                        session.currentStage());
        return new ResumeRun(runId, external);
    }

    /** 处理 checkpoint 对应的业务逻辑。 */
    public RuntimeCheckpoint checkpoint(
            LockedSession session, String runId, String inputText, ExternalResult externalResult) {
        return new RuntimeCheckpoint(
                session.id(),
                runId,
                session.agentId(),
                inputText,
                session.stateJson(),
                session.workflowSpecJson(),
                session.workflowStateJson(),
                session.bindingSnapshotJson(),
                externalResult);
    }

    /** 处理 nextMessageSequence 对应的业务逻辑。 */
    public int nextMessageSequence(String sessionId) {
        Integer value = jngAgentMessageMapper.nextMessageSequence(Map.of("sessionId", sessionId));
        return value == null ? 1 : value;
    }

    /** 处理 nextStageSequence 对应的业务逻辑。 */
    public int nextStageSequence(String sessionId) {
        Integer value = jngAgentStageResultMapper.nextStageSequence(Map.of("sessionId", sessionId));
        return value == null ? 1 : value;
    }

    /** 处理 nextEventSequence 对应的业务逻辑。 */
    public int nextEventSequence(String runId) {
        Integer value = jngAgentRunEventMapper.nextEventSequence(Map.of("runId", runId));
        return value == null ? 1 : value;
    }

    /** 写入业务记录并保留历史数据。 */
    public void insertMessage(
            String sessionId, int sequence, String role, String content, Object metadata) {
        jngAgentMessageMapper.insertMessage(
                new QueryParameters()
                        .addValue("id", UUID.randomUUID().toString())
                        .addValue("sessionId", sessionId)
                        .addValue("sequence", sequence)
                        .addValue("role", role)
                        .addValue("content", content)
                        .addValue("metadata", jsonColumnMapper.toJson(metadata)));
    }

    /** 写入业务记录并保留历史数据。 */
    private void insertRun(
            String runId,
            String sessionId,
            String agentId,
            String runType,
            String status,
            String inputText,
            String modelName,
            LocalDateTime now) {
        jngAgentRunMapper.insertRun(
                new QueryParameters()
                        .addValue("id", runId)
                        .addValue("sessionId", sessionId)
                        .addValue("agentId", agentId)
                        .addValue("runType", runType)
                        .addValue("status", status)
                        .addValue("inputText", inputText)
                        .addValue("modelName", modelName)
                        .addValue("startedAt", now));
    }

    /** 处理 nullableObject 对应的业务逻辑。 */
    private JsonNode nullableObject(Object value) {
        return value == null ? null : jsonColumnMapper.objectNode(value);
    }

    /** CreatedSession 类型，封装当前模块的数据与行为。 */
    public record CreatedSession(String sessionId, String runId) {}

    /** ResumeRun 类型，封装当前模块的数据与行为。 */
    public record ResumeRun(String runId, ExternalResult externalResult) {}

    /** LockedSession 类型，封装当前模块的数据与行为。 */
    public record LockedSession(
            String id,
            String agentId,
            String status,
            String currentStage,
            String inputText,
            JsonNode stateJson,
            JsonNode workflowSpecJson,
            JsonNode workflowStateJson,
            JsonNode bindingSnapshotJson) {}

    /** LockedInteraction 类型，封装当前模块的数据与行为。 */
    public record LockedInteraction(
            String id,
            String sessionId,
            String runId,
            String replyId,
            String toolCallId,
            String toolName,
            String status,
            JsonNode requestJson) {}
}
