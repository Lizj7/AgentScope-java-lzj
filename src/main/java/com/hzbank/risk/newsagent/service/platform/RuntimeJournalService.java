package com.hzbank.risk.newsagent.service.platform;

import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.fasterxml.jackson.databind.JsonNode;
import com.hzbank.risk.newsagent.common.platform.constant.ErrorMessages;
import com.hzbank.risk.newsagent.common.platform.constant.MessageRoles;
import com.hzbank.risk.newsagent.common.platform.constant.RecordStatus;
import com.hzbank.risk.newsagent.common.platform.constant.RuntimeLimits;
import com.hzbank.risk.newsagent.common.platform.exception.ApiRequestException;
import com.hzbank.risk.newsagent.common.platform.exception.StaleRuntimeExecutionException;
import com.hzbank.risk.newsagent.entity.platform.JngAgentRunEntity;
import com.hzbank.risk.newsagent.entity.platform.JngAgentRunEventEntity;
import com.hzbank.risk.newsagent.entity.platform.JngAgentSessionEntity;
import com.hzbank.risk.newsagent.entity.platform.JngAgentStageResultEntity;
import com.hzbank.risk.newsagent.entity.platform.JngHumanInteractionEntity;
import com.hzbank.risk.newsagent.mapper.platform.JngAgentRunEventMapper;
import com.hzbank.risk.newsagent.mapper.platform.JngAgentRunMapper;
import com.hzbank.risk.newsagent.mapper.platform.JngAgentSessionMapper;
import com.hzbank.risk.newsagent.mapper.platform.JngAgentStageResultMapper;
import com.hzbank.risk.newsagent.mapper.platform.JngHumanInteractionMapper;
import com.hzbank.risk.newsagent.mapper.platform.support.JsonColumnMapper;
import com.hzbank.risk.newsagent.repository.platform.SessionCommandRepository;
import com.hzbank.risk.newsagent.runtime.RuntimeModels.ExternalResult;
import com.hzbank.risk.newsagent.runtime.RuntimeModels.PendingInteraction;
import com.hzbank.risk.newsagent.runtime.RuntimeModels.PlatformEvent;
import com.hzbank.risk.newsagent.runtime.RuntimeModels.RuntimeCheckpoint;
import com.hzbank.risk.newsagent.runtime.RuntimeModels.RuntimeResult;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatus;
import com.hzbank.risk.newsagent.util.IdGenerator;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/** 运行时流水与检查点持久化服务（单表更新使用 MyBatis-Plus Wrapper，并发锁与校验使用强类型 XML）。 */
@Service
@lombok.RequiredArgsConstructor
public class RuntimeJournalService {

    private static final Logger LOGGER = LoggerFactory.getLogger(RuntimeJournalService.class);

    private final JngAgentRunMapper jngAgentRunMapper;

    private final JngAgentSessionMapper jngAgentSessionMapper;

    private final JngAgentStageResultMapper jngAgentStageResultMapper;

    private final JngAgentRunEventMapper jngAgentRunEventMapper;

    private final JngHumanInteractionMapper jngHumanInteractionMapper;

    private final JsonColumnMapper jsonColumnMapper;

    private final SessionCommandRepository sessionRepository;

    private final AsyncServiceJobService asyncJobs;

    /** 在已锁定的失败会话事务内优先重试外部作业或恢复轮。 */
    public boolean retryAsyncJob(String sessionId) {
        return asyncJobs.retry(sessionId);
    }

    /** 按排队运行的精确关联取得外部回执。 */
    public ExternalResult asyncResult(String sessionId, String runId) {
        return asyncJobs.externalResult(sessionId, runId);
    }

    /** 原子认领 queued 状态的 run 执行权。 */
    @Transactional
    public boolean claimExecution(RuntimeCheckpoint checkpoint) {
        return jngAgentRunMapper.claimExecution(checkpoint.runId(), checkpoint.sessionId()) == 1;
    }

    /** 独立事务记录会话当前关联的 OpenSandbox 容器 ID，供跨副本停止与僵尸清理使用。 */
    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public void updateSandboxId(String sessionId, String sandboxId) {
        if (sessionId == null || sessionId.isBlank() || sandboxId == null || sandboxId.isBlank()) {
            return;
        }
        jngAgentSessionMapper.update(
                null,
                new LambdaUpdateWrapper<JngAgentSessionEntity>()
                        .set(JngAgentSessionEntity::getSandboxId, sandboxId.trim())
                        .eq(JngAgentSessionEntity::getId, sessionId)
                        .eq(JngAgentSessionEntity::getStatus, RecordStatus.RUNNING));
    }

    /** 独立事务清空会话关联的 OpenSandbox 容器 ID（传入 expectedSandboxId 时仅匹配清除）。 */
    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public void clearSandboxId(String sessionId, String expectedSandboxId) {
        if (sessionId == null || sessionId.isBlank()) {
            return;
        }
        LambdaUpdateWrapper<JngAgentSessionEntity> wrapper =
                new LambdaUpdateWrapper<JngAgentSessionEntity>()
                        .set(JngAgentSessionEntity::getSandboxId, null)
                        .eq(JngAgentSessionEntity::getId, sessionId);
        if (expectedSandboxId != null && !expectedSandboxId.isBlank()) {
            wrapper.eq(JngAgentSessionEntity::getSandboxId, expectedSandboxId.trim());
        }
        jngAgentSessionMapper.update(null, wrapper);
    }

    /**
     * 将已认领执行权但被本地线程池拒绝的排队任务原子退回 {@code queued}，
     * 释放并发槽位以便其他空闲副本接手执行。
     */
    @Transactional
    public void requeueClaimedExecution(RuntimeCheckpoint checkpoint) {
        lockSession(checkpoint.sessionId());
        LocalDateTime now = LocalDateTime.now();
        jngAgentRunMapper.update(
                null,
                new LambdaUpdateWrapper<JngAgentRunEntity>()
                        .set(JngAgentRunEntity::getStatus, RecordStatus.QUEUED)
                        .set(JngAgentRunEntity::getUpdatedAt, now)
                        .eq(JngAgentRunEntity::getId, checkpoint.runId())
                        .eq(JngAgentRunEntity::getSessionId, checkpoint.sessionId())
                        .eq(JngAgentRunEntity::getStatus, RecordStatus.RUNNING));
        jngAgentSessionMapper.update(
                null,
                new LambdaUpdateWrapper<JngAgentSessionEntity>()
                        .set(JngAgentSessionEntity::getStatus, RecordStatus.QUEUED)
                        .set(JngAgentSessionEntity::getStartedAt, null)
                        .set(JngAgentSessionEntity::getSandboxId, null)
                        .set(JngAgentSessionEntity::getUpdatedAt, now)
                        .eq(JngAgentSessionEntity::getId, checkpoint.sessionId())
                        .eq(JngAgentSessionEntity::getStatus, RecordStatus.RUNNING));
        LOGGER.warn(
                "Requeued claimed execution for session {} and run {} because local executor is full",
                checkpoint.sessionId(),
                checkpoint.runId());
    }

    /** 独立事务续约当前运行中的 run 与 session 租约时间戳。 */
    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public boolean heartbeat(RuntimeCheckpoint checkpoint) {
        lockSession(checkpoint.sessionId());
        LocalDateTime now = LocalDateTime.now();
        int runUpdated =
                jngAgentRunMapper.update(
                        null,
                        new LambdaUpdateWrapper<JngAgentRunEntity>()
                                .set(JngAgentRunEntity::getUpdatedAt, now)
                                .eq(JngAgentRunEntity::getId, checkpoint.runId())
                                .eq(JngAgentRunEntity::getSessionId, checkpoint.sessionId())
                                .eq(JngAgentRunEntity::getStatus, RecordStatus.RUNNING));
        if (runUpdated != 1) {
            return false;
        }
        int sessionUpdated =
                jngAgentSessionMapper.update(
                        null,
                        new LambdaUpdateWrapper<JngAgentSessionEntity>()
                                .set(JngAgentSessionEntity::getUpdatedAt, now)
                                .eq(JngAgentSessionEntity::getId, checkpoint.sessionId())
                                .eq(JngAgentSessionEntity::getStatus, RecordStatus.RUNNING));
        return sessionUpdated == 1;
    }

    /** 持久化工作流阶段推进及最新运行检查点状态。 */
    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public void persistStageUpdate(
            String sessionId,
            String runId,
            String currentStage,
            JsonNode stateJson,
            JsonNode workflowStateJson) {
        lockSession(sessionId);
        requireCurrentExecution(sessionId, runId);
        updateSessionStageState(sessionId, currentStage, stateJson, workflowStateJson);
    }

    /** 持久化阶段产物并同步推进会话检查点。 */
    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public void persistStageResult(
            String stageResultId,
            String sessionId,
            String runId,
            String stageCode,
            String stageName,
            String status,
            String summary,
            String markdown,
            Object data,
            JsonNode stateJson,
            JsonNode workflowStateJson) {
        lockSession(sessionId);
        requireCurrentExecution(sessionId, runId);
        int sequence = sessionRepository.nextStageSequence(sessionId);
        JngAgentStageResultEntity entity = new JngAgentStageResultEntity();
        entity.setId(stageResultId);
        entity.setSessionId(sessionId);
        entity.setRunId(runId);
        entity.setSequenceNo(sequence);
        entity.setStageCode(stageCode);
        entity.setStageName(stageName);
        entity.setStatus(status);
        entity.setSummary(summary);
        entity.setContentMarkdown(markdown);
        entity.setDataJson(jsonColumnMapper.toJson(data));
        jngAgentStageResultMapper.insert(entity);
        updateSessionStageState(sessionId, stageCode, stateJson, workflowStateJson);
    }

    /** 持久化运行过程事件流（独立事务，要求仍为当前活跃执行）。 */
    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public void persistEvents(String sessionId, String runId, List<PlatformEvent> events) {
        lockSession(sessionId);
        requireCurrentExecution(sessionId, runId);
        appendEvents(runId, events);
    }

    /** 落库本次运行结果、人工检查点或异步作业检查点。 */
    @Transactional
    public void finish(RuntimeCheckpoint checkpoint, RuntimeResult result) {
        lockSession(checkpoint.sessionId());
        if (!isCurrentExecution(checkpoint.sessionId(), checkpoint.runId())) {
            LOGGER.warn(
                    "Ignoring stale runtime completion for session {} and run {}",
                    checkpoint.sessionId(),
                    checkpoint.runId());
            return;
        }
        appendEvents(checkpoint.runId(), result.events());
        LocalDateTime now = LocalDateTime.now();
        String runStatus = result.status();
        jngAgentRunMapper.update(
                null,
                new LambdaUpdateWrapper<JngAgentRunEntity>()
                        .set(JngAgentRunEntity::getStatus, runStatus)
                        .set(JngAgentRunEntity::getOutputText, result.outputText())
                        .set(JngAgentRunEntity::getErrorMessage, result.errorMessage())
                        .set(JngAgentRunEntity::getFinishedAt, now)
                        .set(JngAgentRunEntity::getUpdatedAt, now)
                        .eq(JngAgentRunEntity::getId, checkpoint.runId())
                        .eq(JngAgentRunEntity::getStatus, RecordStatus.RUNNING));
        if (checkpoint.externalResult() != null && RecordStatus.FAILED.equals(runStatus)) {
            restoreExternalCheckpoint(checkpoint);
            return;
        }
        boolean terminal = List.of(RecordStatus.SUCCEEDED, RecordStatus.FAILED).contains(runStatus);
        String workflowStateText =
                result.workflowStateJson() == null || result.workflowStateJson().isNull()
                        ? null
                        : result.workflowStateJson().toString();
        jngAgentSessionMapper.update(
                null,
                new LambdaUpdateWrapper<JngAgentSessionEntity>()
                        .set(JngAgentSessionEntity::getStatus, runStatus)
                        .set(JngAgentSessionEntity::getCurrentStage, result.currentStage())
                        .set(JngAgentSessionEntity::getOutputText, result.outputText())
                        .set(JngAgentSessionEntity::getStateJson, result.stateJson().toString())
                        .set(JngAgentSessionEntity::getWorkflowStateJson, workflowStateText)
                        .set(JngAgentSessionEntity::getFinishedAt, terminal ? now : null)
                        .set(JngAgentSessionEntity::getSandboxId, null)
                        .set(JngAgentSessionEntity::getUpdatedAt, now)
                        .eq(JngAgentSessionEntity::getId, checkpoint.sessionId()));
        if (result.outputText() != null && !result.outputText().isBlank()) {
            int sequence = sessionRepository.nextMessageSequence(checkpoint.sessionId());
            sessionRepository.insertMessage(
                    checkpoint.sessionId(),
                    sequence,
                    MessageRoles.ASSISTANT,
                    result.outputText(),
                    Map.of("run_id", checkpoint.runId()));
        }
        if (result.pendingAsyncJob() != null) {
            asyncJobs.enqueue(checkpoint, result);
        }
        if (result.pendingInteraction() != null) {
            insertInteraction(checkpoint, result.pendingInteraction());
        }
    }

    /** 标记当前运行失败（人工审核恢复失败时回滚至 waiting_human 检查点）。 */
    @Transactional
    public void fail(RuntimeCheckpoint checkpoint, String errorMessage) {
        lockSession(checkpoint.sessionId());
        if (!isCurrentExecution(checkpoint.sessionId(), checkpoint.runId())) {
            LOGGER.warn(
                    "Ignoring stale runtime failure for session {} and run {}",
                    checkpoint.sessionId(),
                    checkpoint.runId());
            return;
        }
        LocalDateTime now = LocalDateTime.now();
        String safeMsg = safeError(errorMessage);
        appendEvents(
                checkpoint.runId(),
                List.of(new PlatformEvent("RUN_ERROR", Map.of("message", safeMsg))));
        jngAgentRunMapper.update(
                null,
                new LambdaUpdateWrapper<JngAgentRunEntity>()
                        .set(JngAgentRunEntity::getStatus, RecordStatus.FAILED)
                        .set(JngAgentRunEntity::getErrorMessage, safeMsg)
                        .set(JngAgentRunEntity::getFinishedAt, now)
                        .set(JngAgentRunEntity::getUpdatedAt, now)
                        .eq(JngAgentRunEntity::getId, checkpoint.runId())
                        .eq(JngAgentRunEntity::getStatus, RecordStatus.RUNNING));
        if (checkpoint.externalResult() != null) {
            restoreExternalCheckpoint(checkpoint);
        } else {
            jngAgentSessionMapper.update(
                    null,
                    new LambdaUpdateWrapper<JngAgentSessionEntity>()
                            .set(JngAgentSessionEntity::getStatus, RecordStatus.FAILED)
                            .set(JngAgentSessionEntity::getFinishedAt, now)
                            .set(JngAgentSessionEntity::getSandboxId, null)
                            .set(JngAgentSessionEntity::getUpdatedAt, now)
                            .eq(JngAgentSessionEntity::getId, checkpoint.sessionId()));
        }
    }

    /**
     * 用户手动停止会话：在同一事务内按 run -> interaction -> session 顺序标记终止态并清空 sandbox_id，
     * 返回停止前绑定的 OpenSandbox 容器 ID，供调用方在事务提交后立即跨副本销毁容器。
     *
     * @return 停止前绑定的 OpenSandbox 容器 ID（若未分配沙箱则返回 null）
     */
    @Transactional
    public String stopSession(String sessionId) {
        List<JngAgentSessionEntity> locked = jngAgentSessionMapper.lockSessionById(sessionId);
        String previousSandboxId = locked.isEmpty() ? null : locked.get(0).getSandboxId();
        LocalDateTime now = LocalDateTime.now();

        if (!locked.isEmpty() && RecordStatus.WAITING_ASYNC_JOB.equals(locked.get(0).getStatus())) {
            asyncJobs.cancel(sessionId);
        }
        int runs =
                jngAgentRunMapper.update(
                        null,
                        new LambdaUpdateWrapper<JngAgentRunEntity>()
                                .set(JngAgentRunEntity::getStatus, RecordStatus.FAILED)
                                .set(JngAgentRunEntity::getErrorMessage, "智能体分析已被手动停止")
                                .set(JngAgentRunEntity::getFinishedAt, now)
                                .set(JngAgentRunEntity::getUpdatedAt, now)
                                .eq(JngAgentRunEntity::getSessionId, sessionId)
                                .in(JngAgentRunEntity::getStatus, List.of("queued", RecordStatus.RUNNING)));

        int interactions =
                jngHumanInteractionMapper.update(
                        null,
                        new LambdaUpdateWrapper<JngHumanInteractionEntity>()
                                .set(JngHumanInteractionEntity::getStatus, "cancelled")
                                .set(JngHumanInteractionEntity::getRespondedAt, now)
                                .eq(JngHumanInteractionEntity::getSessionId, sessionId)
                                .eq(JngHumanInteractionEntity::getStatus, "pending"));

        int sessions =
                jngAgentSessionMapper.update(
                        null,
                        new LambdaUpdateWrapper<JngAgentSessionEntity>()
                                .set(JngAgentSessionEntity::getStatus, RecordStatus.STOPPED)
                                .set(JngAgentSessionEntity::getFinishedAt, now)
                                .set(JngAgentSessionEntity::getSandboxId, null)
                                .set(JngAgentSessionEntity::getUpdatedAt, now)
                                .eq(JngAgentSessionEntity::getId, sessionId)
                                .in(
                                        JngAgentSessionEntity::getStatus,
                                        List.of(RecordStatus.RUNNING, RecordStatus.WAITING_HUMAN,
                                                RecordStatus.WAITING_ASYNC_JOB, RecordStatus.QUEUED)));

        if (sessions == 0) {
            throw new ApiRequestException(
                    HttpStatus.CONFLICT, ErrorMessages.SESSION_IS_ALREADY_TERMINATED);
        }
        LOGGER.info(
                "Session {} stopped: {} runs failed, {} interactions cancelled, previousSandboxId={}",
                sessionId,
                runs,
                interactions,
                previousSandboxId);
        return previousSandboxId;
    }

    /** 结束单次调试 run 并记录输出或错误信息。 */
    @Transactional
    public void finishDebugRun(String runId, String status, String output, String error) {
        LocalDateTime now = LocalDateTime.now();
        jngAgentRunMapper.update(
                null,
                new LambdaUpdateWrapper<JngAgentRunEntity>()
                        .set(JngAgentRunEntity::getStatus, status)
                        .set(JngAgentRunEntity::getOutputText, output)
                        .set(JngAgentRunEntity::getErrorMessage, error)
                        .set(JngAgentRunEntity::getFinishedAt, now)
                        .set(JngAgentRunEntity::getUpdatedAt, now)
                        .eq(JngAgentRunEntity::getId, runId));
    }

    /** 同步更新会话阶段和两份运行时状态。 */
    private void updateSessionStageState(
            String sessionId, String currentStage, JsonNode stateJson, JsonNode workflowStateJson) {
        jngAgentSessionMapper.update(
                null,
                new LambdaUpdateWrapper<JngAgentSessionEntity>()
                        .set(JngAgentSessionEntity::getCurrentStage, currentStage)
                        .set(JngAgentSessionEntity::getStateJson, stateJson.toString())
                        .set(JngAgentSessionEntity::getWorkflowStateJson, workflowStateJson.toString())
                        .set(JngAgentSessionEntity::getUpdatedAt, LocalDateTime.now())
                        .eq(JngAgentSessionEntity::getId, sessionId));
    }

    /** 在会话锁内按运行序号追加审计事件。 */
    private void appendEvents(String runId, List<PlatformEvent> events) {
        int sequence = sessionRepository.nextEventSequence(runId);
        for (PlatformEvent event : events) {
            JngAgentRunEventEntity entity = new JngAgentRunEventEntity();
            entity.setId(IdGenerator.runEventId());
            entity.setRunId(runId);
            entity.setSequenceNo(sequence++);
            entity.setEventType(event.type());
            entity.setPayloadJson(jsonColumnMapper.toJson(event.payload()));
            jngAgentRunEventMapper.insert(entity);
        }
    }

    /** 保存待审核的工具调用及其原始关联标识。 */
    private void insertInteraction(RuntimeCheckpoint checkpoint, PendingInteraction pending) {
        JngHumanInteractionEntity entity = new JngHumanInteractionEntity();
        entity.setId(IdGenerator.humanInteractionId());
        entity.setSessionId(checkpoint.sessionId());
        entity.setRunId(checkpoint.runId());
        entity.setReplyId(pending.replyId());
        entity.setToolCallId(pending.toolCallId());
        entity.setToolName(pending.toolName());
        entity.setStatus("pending");
        entity.setRequestJson(jsonColumnMapper.toJson(pending.request()));
        jngHumanInteractionMapper.insert(entity);
    }

    /** 人工恢复失败时重新打开表单，异步恢复失败时保留作业并允许重试。 */
    private void restoreExternalCheckpoint(RuntimeCheckpoint checkpoint) {
        boolean async = checkpoint.externalResult().fromAsyncJob();
        LocalDateTime now = LocalDateTime.now();
        jngAgentSessionMapper.update(
                null,
                new LambdaUpdateWrapper<JngAgentSessionEntity>()
                        .set(JngAgentSessionEntity::getStatus,
                                async ? RecordStatus.FAILED : RecordStatus.WAITING_HUMAN)
                        .set(JngAgentSessionEntity::getSandboxId, null)
                        .set(
                                JngAgentSessionEntity::getStateJson,
                                checkpoint.externalResult().checkpointState().toString())
                        .set(
                                JngAgentSessionEntity::getWorkflowStateJson,
                                checkpoint.externalResult().checkpointWorkflowState().toString())
                        .set(
                                JngAgentSessionEntity::getCurrentStage,
                                checkpoint.externalResult().checkpointCurrentStage())
                        .set(JngAgentSessionEntity::getFinishedAt, async ? now : null)
                        .set(JngAgentSessionEntity::getUpdatedAt, now)
                        .eq(JngAgentSessionEntity::getId, checkpoint.sessionId()));
        if (async) {
            return;
        }
        jngHumanInteractionMapper.update(
                null,
                new LambdaUpdateWrapper<JngHumanInteractionEntity>()
                        .set(JngHumanInteractionEntity::getStatus, "pending")
                        .set(JngHumanInteractionEntity::getResponseJson, null)
                        .set(JngHumanInteractionEntity::getRespondedAt, null)
                        .eq(JngHumanInteractionEntity::getId, checkpoint.externalResult().interactionId()));
    }

    /** 在当前事务中获取会话行锁。 */
    private void lockSession(String sessionId) {
        jngAgentSessionMapper.lockSessionId(sessionId);
    }

    /** 拒绝已停止或已被后续运行替代的执行。 */
    private void requireCurrentExecution(String sessionId, String runId) {
        if (!isCurrentExecution(sessionId, runId)) {
            throw new StaleRuntimeExecutionException(
                    ErrorMessages.RUNTIME_EXECUTION_IS_NO_LONGER_CURRENT_FOR_SESSION + sessionId);
        }
    }

    /** 核对运行和所属会话是否仍在执行。 */
    private boolean isCurrentExecution(String sessionId, String runId) {
        Integer count = jngAgentRunMapper.countCurrentExecution(runId, sessionId);
        return count != null && count > 0;
    }

    /** 补全空错误消息并限制持久化长度。 */
    private String safeError(String message) {
        String text = message == null || message.isBlank() ? "AgentScope runtime failed" : message;
        return text.length() <= RuntimeLimits.MAX_ERROR_CHARACTERS
                ? text
                : text.substring(0, RuntimeLimits.MAX_ERROR_CHARACTERS);
    }
}
