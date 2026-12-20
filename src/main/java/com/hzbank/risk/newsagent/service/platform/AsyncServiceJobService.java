package com.hzbank.risk.newsagent.service.platform;

import com.hzbank.risk.newsagent.util.LogSupport;

import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ObjectNode;
import com.hzbank.risk.newsagent.common.platform.constant.RecordStatus;
import com.hzbank.risk.newsagent.config.platform.PlatformProperties;
import com.hzbank.risk.newsagent.entity.platform.JngAgentRunEntity;
import com.hzbank.risk.newsagent.entity.platform.JngAgentRunEventEntity;
import com.hzbank.risk.newsagent.entity.platform.JngAgentSessionEntity;
import com.hzbank.risk.newsagent.entity.platform.JngAsyncServiceJobEntity;
import com.hzbank.risk.newsagent.mapper.platform.JngAgentRunEventMapper;
import com.hzbank.risk.newsagent.mapper.platform.JngAgentRunMapper;
import com.hzbank.risk.newsagent.mapper.platform.JngAgentSessionMapper;
import com.hzbank.risk.newsagent.repository.platform.AsyncServiceJobRepository;
import com.hzbank.risk.newsagent.repository.platform.SessionCommandRepository;
import com.hzbank.risk.newsagent.runtime.RuntimeModels.ExternalResult;
import com.hzbank.risk.newsagent.runtime.RuntimeModels.RuntimeCheckpoint;
import com.hzbank.risk.newsagent.runtime.RuntimeModels.RuntimeResult;
import com.hzbank.risk.newsagent.runtime.async.AsyncJobOutcome;
import com.hzbank.risk.newsagent.util.IdGenerator;
import lombok.RequiredArgsConstructor;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Objects;

/** 外部作业事务边界。先锁会话再锁作业，事务外执行远程调用。 */
@Service
@RequiredArgsConstructor
@lombok.extern.slf4j.Slf4j
public class AsyncServiceJobService {
    public static final String RESUME = "async_job_resume";
    private final AsyncServiceJobRepository jobs;
    private final JngAgentSessionMapper sessions;
    private final JngAgentRunMapper runs;
    private final JngAgentRunEventMapper events;
    private final SessionCommandRepository commands;
    private final ObjectMapper mapper;
    private final PlatformProperties properties;
    private final ApplicationEventPublisher publisher;

    /** 停止事务提交后触发本机取消。 */
    public record Cancelled(String sessionId) {}

    /** 恢复事务提交后通知模型队列。 */
    public record ResumeQueued(String sessionId) {}

    /** 在运行流水的挂起事务内保存不可变备份和原始请求。 */
    @Transactional(propagation = Propagation.MANDATORY)
    public void enqueue(RuntimeCheckpoint checkpoint, RuntimeResult result) {
        var pending = result.pendingAsyncJob();
        var job = new JngAsyncServiceJobEntity();
        job.setId(IdGenerator.generate("ajob"));
        job.setSessionId(checkpoint.sessionId());
        job.setRunId(checkpoint.runId());
        job.setReplyId(pending.replyId());
        job.setToolCallId(pending.toolCallId());
        job.setToolName(pending.toolName());
        job.setStatus(RecordStatus.QUEUED);
        job.setRequestJson(pending.request().toString());
        job.setCheckpointStateJson(result.stateJson().toString());
        job.setCheckpointWorkflowStateJson(result.workflowStateJson().toString());
        job.setCheckpointCurrentStage(result.currentStage());
        jobs.insert(job);
        append(job, "ASYNC_SERVICE_DISPATCHED", mapper.createObjectNode());
        log.info("[异步作业] 挂起并入队 jobId={} sessionId={} runId={} tool={} currentStage={}",
                job.getId(), job.getSessionId(), job.getRunId(), job.getToolName(), job.getCheckpointCurrentStage());
    }

    /** 【调度线程】独立短事务认领一个作业，锁外投递。 */
    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public JngAsyncServiceJobEntity claim() {
        return jobs.claim(properties.getRuntimeLeaseSeconds());
    }

    /** 【异步执行器回调】进度与事件同事务保存，已失效的旧回调无权写入。 */
    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public void progress(JngAsyncServiceJobEntity job, String step, int done, int total, String message) {
        if (ownsWaitingSession(job, false)) {
            var payload = mapper.createObjectNode().put("step", step).put("completed", done)
                    .put("total", total).put("message", message);
            jobs.progress(job, payload.toString());
            append(job, "ASYNC_SERVICE_PROGRESS", payload);
        }
    }

    /** 【异步执行器回调】原子完成、关联恢复运行并置入高优队列。 */
    @Transactional
    public void complete(JngAsyncServiceJobEntity job, AsyncJobOutcome outcome) {
        if (ownsWaitingSession(job, false)) {
            queueResume(job, Objects.requireNonNull(outcome));
            append(job, "ASYNC_SERVICE_COMPLETED", mapper.createObjectNode());
        }
    }

    /** 写入恢复运行，复用发起作业时的模型和检查点，不依赖恢复前的部分输出。 */
    private void queueResume(JngAsyncServiceJobEntity job, AsyncJobOutcome outcome) {
        var original = runs.selectById(job.getRunId());
        var resume = new JngAgentRunEntity();
        resume.setId(IdGenerator.agentRunId());
        resume.setSessionId(job.getSessionId());
        resume.setAgentId(original.getAgentId());
        resume.setRunType(RESUME);
        resume.setModelName(original.getModelName());
        resume.setInputText(original.getInputText());
        resume.setStatus(RecordStatus.QUEUED);
        runs.insert(resume);
        jobs.linkResume(job, resume.getId(), outcome);
        sessions.update(null, restore(job, RecordStatus.QUEUED)
                .set(JngAgentSessionEntity::getPriority, 10)
                .set(JngAgentSessionEntity::getQueuedAt, LocalDateTime.now()));
        publisher.publishEvent(new ResumeQueued(job.getSessionId()));
        log.info("[异步作业] 作业完成，已生成恢复运行 jobId={} sessionId={} resumeRunId={} tool={}",
                job.getId(), job.getSessionId(), resume.getId(), job.getToolName());
    }

    /** 生成工具回执，保留调用 ID，结果文件只传引用。 */
    public ExternalResult externalResult(String sessionId, String runId) {
        var job = Objects.requireNonNull(jobs.completed(sessionId, runId), "Missing async job result");
        var receipt = mapper.createObjectNode().put("job_id", job.getId())
                .put("result_file_ref", job.getResultFileRef()).put("result_sha256", job.getResultSha256());
        receipt.set("summary_json", parse(job.getResultSummaryJson()));
        return new ExternalResult(null, job.getReplyId(), job.getToolCallId(), job.getToolName(),
                receipt, parse(job.getCheckpointStateJson()), parse(job.getCheckpointWorkflowStateJson()),
                job.getCheckpointCurrentStage(), "async_service_job", job.getId());
    }

    /** 解析任意合法 JSON 类型的摘要或检查点。 */
    private JsonNode parse(String text) {
        try {
            return text == null ? null : mapper.readTree(text);
        } catch (com.fasterxml.jackson.core.JsonProcessingException invalid) {
            throw new IllegalStateException("Invalid async job JSON", invalid);
        }
    }

    /** 【异步执行器回调】未失去租约的执行才可提交失败。 */
    @Transactional
    public boolean fail(JngAsyncServiceJobEntity job, String error) {
        return failOwned(job, error, false);
    }

    /** 【运行时巡检】在回收锁下二次验证过期条件，续租或重试后的作业不受影响。 */
    @Transactional
    public List<String> recoverExpired() {
        return jobs.expired().stream().filter(job -> failOwned(job, "Async service lease expired", true))
                .map(JngAsyncServiceJobEntity::getSessionId).toList();
    }

    /** 作业失败不破坏模型检查点，错误同步给会话查询。 */
    private boolean failOwned(JngAsyncServiceJobEntity job, String error, boolean expired) {
        if (!ownsWaitingSession(job, expired)) {
            return false;
        }
        jobs.fail(job, error);
        setRunError(job, error);
        sessions.update(null, new LambdaUpdateWrapper<JngAgentSessionEntity>()
                .eq(JngAgentSessionEntity::getId, job.getSessionId())
                .set(JngAgentSessionEntity::getStatus, RecordStatus.FAILED)
                .set(JngAgentSessionEntity::getFinishedAt, LocalDateTime.now())
                .set(JngAgentSessionEntity::getUpdatedAt, LocalDateTime.now()));
        append(job, "ASYNC_SERVICE_FAILED", mapper.createObjectNode().put("message", error));
        log.warn("[异步作业] 作业标记失败 jobId={} sessionId={} runId={} tool={} expired={} reason={}",
                job.getId(), job.getSessionId(), job.getRunId(), job.getToolName(), expired,
                LogSupport.summary(error));
        return true;
    }

    /** 更新挂起轮错误信息，保留原始调用与事件。 */
    private void setRunError(JngAsyncServiceJobEntity job, String error) {
        runs.update(null, new LambdaUpdateWrapper<JngAgentRunEntity>()
                .eq(JngAgentRunEntity::getId, job.getRunId())
                .set(JngAgentRunEntity::getErrorMessage, error)
                .set(JngAgentRunEntity::getUpdatedAt, LocalDateTime.now()));
    }

    /** 在用户重试事务的会话锁下选择重新派发或仅重放成功回执。 */
    @Transactional(propagation = Propagation.MANDATORY)
    public boolean retry(String sessionId) {
        var job = jobs.retryable(sessionId);
        if (job == null) {
            return false;
        }
        if (RecordStatus.COMPLETED.equals(job.getStatus())) {
            log.info("[异步作业] 重试复用已完成作业回执 jobId={} sessionId={} tool={}",
                    job.getId(), sessionId, job.getToolName());
            queueResume(job, null);
        } else {
            if (!jobs.requeue(job)) {
                throw new IllegalStateException("Async job is no longer retryable");
            }
            setRunError(job, null);
            sessions.update(null, restore(job, RecordStatus.WAITING_ASYNC_JOB));
            append(job, "ASYNC_SERVICE_DISPATCHED", mapper.createObjectNode().put("retry", true));
            publisher.publishEvent(new AsyncServiceJobQueuedEvent(sessionId));
            log.info("[异步作业] 重试重新入队异步作业 jobId={} sessionId={} tool={}",
                    job.getId(), sessionId, job.getToolName());
        }
        return true;
    }

    /** 重放时还原首次挂起的完整 SDK、工作流和阶段。 */
    private LambdaUpdateWrapper<JngAgentSessionEntity> restore(JngAsyncServiceJobEntity job, String status) {
        return new LambdaUpdateWrapper<JngAgentSessionEntity>()
                .eq(JngAgentSessionEntity::getId, job.getSessionId())
                .set(JngAgentSessionEntity::getStatus, status)
                .set(JngAgentSessionEntity::getStateJson, job.getCheckpointStateJson())
                .set(JngAgentSessionEntity::getWorkflowStateJson, job.getCheckpointWorkflowStateJson())
                .set(JngAgentSessionEntity::getCurrentStage, job.getCheckpointCurrentStage())
                .set(JngAgentSessionEntity::getFinishedAt, null)
                .set(JngAgentSessionEntity::getUpdatedAt, LocalDateTime.now());
    }

    /** 在停止事务内取消作业，回滚不影响执行器。 */
    @Transactional(propagation = Propagation.MANDATORY)
    public void cancel(String sessionId) {
        jobs.cancel(sessionId);
        publisher.publishEvent(new Cancelled(sessionId));
        log.info("[异步作业] 已取消会话关联异步作业 sessionId={}", sessionId);
    }

    /** 统一串行化停止、进度、完成和超时回收。 */
    private boolean ownsWaitingSession(JngAsyncServiceJobEntity job, boolean expired) {
        var locked = sessions.lockSessionById(job.getSessionId());
        return !locked.isEmpty() && RecordStatus.WAITING_ASYNC_JOB.equals(locked.get(0).getStatus())
                && jobs.lockOwned(job, expired);
    }

    /** 持有会话锁时在发起作业的运行上追加审计事件。 */
    private void append(JngAsyncServiceJobEntity job, String type, ObjectNode data) {
        var event = new JngAgentRunEventEntity();
        event.setId(IdGenerator.runEventId());
        event.setRunId(job.getRunId());
        event.setSequenceNo(commands.nextEventSequence(job.getRunId()));
        event.setEventType(type);
        event.setPayloadJson(data.put("job_id", job.getId()).put("tool_name", job.getToolName()).toString());
        events.insert(event);
    }
}
