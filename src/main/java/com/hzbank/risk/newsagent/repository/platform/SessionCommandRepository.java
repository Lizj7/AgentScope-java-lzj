package com.hzbank.risk.newsagent.repository.platform;

import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.fasterxml.jackson.databind.JsonNode;
import com.hzbank.risk.newsagent.common.platform.constant.ChatLimits;
import com.hzbank.risk.newsagent.common.platform.constant.MessageRoles;
import com.hzbank.risk.newsagent.common.platform.constant.RecordStatus;
import com.hzbank.risk.newsagent.entity.platform.JngAgentMessageEntity;
import com.hzbank.risk.newsagent.entity.platform.JngAgentRunEntity;
import com.hzbank.risk.newsagent.entity.platform.JngAgentSessionEntity;
import com.hzbank.risk.newsagent.entity.platform.JngHumanInteractionEntity;
import com.hzbank.risk.newsagent.mapper.platform.JngAgentMessageMapper;
import com.hzbank.risk.newsagent.mapper.platform.JngAgentRunEventMapper;
import com.hzbank.risk.newsagent.mapper.platform.JngAgentRunMapper;
import com.hzbank.risk.newsagent.mapper.platform.JngAgentSessionMapper;
import com.hzbank.risk.newsagent.mapper.platform.JngAgentStageResultMapper;
import com.hzbank.risk.newsagent.mapper.platform.JngHumanInteractionMapper;
import com.hzbank.risk.newsagent.mapper.platform.support.JsonColumnMapper;
import com.hzbank.risk.newsagent.runtime.RuntimeModels.ExternalResult;
import com.hzbank.risk.newsagent.runtime.RuntimeModels.RuntimeCheckpoint;
import com.hzbank.risk.newsagent.util.IdGenerator;
import com.hzbank.risk.newsagent.workflow.platform.WorkflowState;

import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

/** 智能体会话写操作仓储（单表读写使用 MyBatis-Plus Wrapper，悲观锁与序号聚合使用强类型 XML）。 */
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

    /** 创建新的智能体会话、首条用户消息及排队运行记录。 */
    public CreatedSession insertSession(
            String agentId,
            String modelName,
            String inputText,
            String titleSource,
            Object workflowSpec,
            Object workflowState,
            Object bindingSnapshot,
            Object stateEnvelope,
            String operNo,
            String nodeNo) {
        return insertSession(
                agentId,
                modelName,
                inputText,
                titleSource,
                workflowSpec,
                workflowState,
                bindingSnapshot,
                stateEnvelope,
                operNo,
                nodeNo,
                null);
    }

    /** 创建新的智能体会话、首条用户消息及排队运行记录（可选绑定所属对话 conversationId）。 */
    public CreatedSession insertSession(
            String agentId,
            String modelName,
            String inputText,
            String titleSource,
            Object workflowSpec,
            Object workflowState,
            Object bindingSnapshot,
            Object stateEnvelope,
            String operNo,
            String nodeNo,
            String conversationId) {
        String sessionId = IdGenerator.agentSessionId();
        String runId = IdGenerator.agentRunId();
        LocalDateTime now = LocalDateTime.now();
        String title = titleSource.strip().replaceAll("[\\r\\n]+", " ");
        if (title.length() > ChatLimits.MAX_TITLE_LENGTH) {
            title = title.substring(0, ChatLimits.MAX_TITLE_LENGTH);
        }

        JngAgentSessionEntity entity = new JngAgentSessionEntity();
        entity.setId(sessionId);
        entity.setAgentId(agentId);
        entity.setTitle(title);
        entity.setStatus(RecordStatus.RUNNING);
        entity.setInputText(inputText);
        entity.setStateJson(jsonColumnMapper.toJson(stateEnvelope));
        entity.setWorkflowSpecJson(workflowSpec == null ? null : jsonColumnMapper.toJson(workflowSpec));
        entity.setWorkflowStateJson(workflowState == null ? null : jsonColumnMapper.toJson(workflowState));
        if (workflowState instanceof WorkflowState ws && ws.getCurrentStage() != null) {
            entity.setCurrentStage(ws.getCurrentStage());
        }
        entity.setBindingSnapshotJson(jsonColumnMapper.toJson(bindingSnapshot));
        entity.setStartedAt(now);
        entity.setOperNo(operNo);
        entity.setNodeNo(nodeNo);
        if (conversationId != null && !conversationId.isBlank()) {
            entity.setConversationId(conversationId.trim());
        }
        jngAgentSessionMapper.insert(entity);

        insertMessage(sessionId, 1, MessageRoles.USER, inputText, Map.of());
        insertRun(runId, sessionId, agentId, "workflow", "queued", inputText, modelName, now);
        return new CreatedSession(sessionId, runId);
    }

    /** 插入一条独立调试运行记录并返回 runId。 */
    public String insertDebugRun(String agentId, String inputText, String modelName) {
        String runId = IdGenerator.agentRunId();
        insertRun(
                runId,
                null,
                agentId,
                "debug",
                RecordStatus.RUNNING,
                inputText,
                modelName,
                LocalDateTime.now());
        return runId;
    }

    /** 按会话 ID 加悲观行锁查询恢复上下文。 */
    public Optional<LockedSession> lockSession(String sessionId) {
        return jngAgentSessionMapper.lockSessionById(sessionId).stream()
                .findFirst()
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
                                        jsonColumnMapper.arrayNode(data.getBindingSnapshotJson()),
                                        data.getOperNo(),
                                        data.getConversationId()));
    }

    /** 在停止事务持有会话锁期间取得本次运行 ID，供提交后的异步归档使用。 */
    public String findLatestRunId(String sessionId) {
        return jngAgentRunMapper.findLatestRunIdBySessionId(sessionId);
    }

    /** 按人工交互 ID 加悲观行锁查询。 */
    public Optional<LockedInteraction> lockInteraction(String interactionId) {
        return jngHumanInteractionMapper.lockInteractionById(interactionId).stream()
                .findFirst()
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
                                        jsonColumnMapper.objectNode(data.getRequestJson())));
    }

    /** 将失败会话重新标记为 running 并插入恢复执行 run。 */
    public String startRecoveryRun(LockedSession session, String modelName, String inputText) {
        String runId = IdGenerator.agentRunId();
        LocalDateTime now = LocalDateTime.now();
        jngAgentSessionMapper.update(
                null,
                new LambdaUpdateWrapper<JngAgentSessionEntity>()
                        .set(JngAgentSessionEntity::getStatus, RecordStatus.RUNNING)
                        .set(JngAgentSessionEntity::getFinishedAt, null)
                        .set(JngAgentSessionEntity::getUpdatedAt, now)
                        .eq(JngAgentSessionEntity::getId, session.id()));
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

    /** 消费人工审核提交：完成交互记录、推进工作流状态并创建恢复执行 run。 */
    public ResumeRun consumeInteraction(
            LockedSession session,
            LockedInteraction interaction,
            String modelName,
            JsonNode response,
            JsonNode workflowState) {
        LocalDateTime now = LocalDateTime.now();
        String runId = IdGenerator.agentRunId();
        jngHumanInteractionMapper.update(
                null,
                new LambdaUpdateWrapper<JngHumanInteractionEntity>()
                        .set(JngHumanInteractionEntity::getStatus, "completed")
                        .set(JngHumanInteractionEntity::getResponseJson, response.toString())
                        .set(JngHumanInteractionEntity::getRespondedAt, now)
                        .eq(JngHumanInteractionEntity::getId, interaction.id()));
        jngAgentSessionMapper.update(
                null,
                new LambdaUpdateWrapper<JngAgentSessionEntity>()
                        .set(JngAgentSessionEntity::getStatus, RecordStatus.RUNNING)
                        .set(JngAgentSessionEntity::getWorkflowStateJson, workflowState.toString())
                        .set(JngAgentSessionEntity::getFinishedAt, null)
                        .set(JngAgentSessionEntity::getUpdatedAt, now)
                        .eq(JngAgentSessionEntity::getId, session.id()));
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

    /** 组装运行时检查点快照。 */
    public RuntimeCheckpoint checkpoint(
            LockedSession session,
            String runId,
            String inputText,
            String conversationId,
            ExternalResult externalResult) {
        return new RuntimeCheckpoint(
                session.id(),
                runId,
                session.agentId(),
                conversationId,
                session.operNo(),
                inputText,
                session.stateJson(),
                session.workflowSpecJson(),
                session.workflowStateJson(),
                session.bindingSnapshotJson(),
                externalResult);
    }

    /** 获取指定智能体会话下一条消息序号。 */
    public int nextMessageSequence(String sessionId) {
        Integer value = jngAgentMessageMapper.findNextMessageSequence(sessionId);
        return value == null ? 1 : value;
    }

    /** 获取指定智能体会话下一个阶段产物序号。 */
    public int nextStageSequence(String sessionId) {
        Integer value = jngAgentStageResultMapper.findNextStageSequence(sessionId);
        return value == null ? 1 : value;
    }

    /** 获取指定 run 下一条事件序号。 */
    public int nextEventSequence(String runId) {
        Integer value = jngAgentRunEventMapper.findNextEventSequence(runId);
        return value == null ? 1 : value;
    }

    /** 写入单条智能体会话消息。 */
    public void insertMessage(
            String sessionId, int sequence, String role, String content, Object metadata) {
        JngAgentMessageEntity entity = new JngAgentMessageEntity();
        entity.setId(IdGenerator.agentMessageId());
        entity.setSessionId(sessionId);
        entity.setSequenceNo(sequence);
        entity.setRole(role);
        entity.setContent(content);
        entity.setMetadataJson(jsonColumnMapper.toJson(metadata));
        jngAgentMessageMapper.insert(entity);
    }

    /** 写入会话关联的运行记录。 */
    private void insertRun(
            String runId,
            String sessionId,
            String agentId,
            String runType,
            String status,
            String inputText,
            String modelName,
            LocalDateTime now) {
        JngAgentRunEntity entity = new JngAgentRunEntity();
        entity.setId(runId);
        entity.setSessionId(sessionId);
        entity.setAgentId(agentId);
        entity.setRunType(runType);
        entity.setStatus(status);
        entity.setInputText(inputText);
        entity.setModelName(modelName);
        entity.setStartedAt(now);
        jngAgentRunMapper.insert(entity);
    }

    /** 保留数据库空值，兼容未配置工作流的会话。 */
    private JsonNode nullableObject(Object value) {
        return value == null ? null : jsonColumnMapper.objectNode(value);
    }

    /** 新建会话及其首次运行标识。 */
    public record CreatedSession(String sessionId, String runId) {}

    /** 恢复运行标识及检查点工具回执。 */
    public record ResumeRun(String runId, ExternalResult externalResult) {}

    /** 持有行锁期间读取的会话和工作流检查点。 */
    public record LockedSession(
            String id,
            String agentId,
            String status,
            String currentStage,
            String inputText,
            JsonNode stateJson,
            JsonNode workflowSpecJson,
            JsonNode workflowStateJson,
            JsonNode bindingSnapshotJson,
            String operNo,
            String conversationId) {

        /** 兼容未传入 conversationId 的历史调用与测试夹具。 */
        public LockedSession(
                String id,
                String agentId,
                String status,
                String currentStage,
                String inputText,
                JsonNode stateJson,
                JsonNode workflowSpecJson,
                JsonNode workflowStateJson,
                JsonNode bindingSnapshotJson,
                String operNo) {
            this(id, agentId, status, currentStage, inputText, stateJson, workflowSpecJson,
                    workflowStateJson, bindingSnapshotJson, operNo, null);
        }
    }

    /** 持有行锁期间读取的人工交互请求。 */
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
