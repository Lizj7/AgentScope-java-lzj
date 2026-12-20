package com.hzbank.risk.newsagent.repository.platform;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.hzbank.risk.newsagent.common.platform.constant.RecordStatus;
import com.hzbank.risk.newsagent.entity.platform.JngAsyncServiceJobEntity;
import com.hzbank.risk.newsagent.mapper.platform.JngAsyncServiceJobMapper;
import com.hzbank.risk.newsagent.mapper.platform.JngRuntimeLockMapper;
import com.hzbank.risk.newsagent.runtime.async.AsyncJobOutcome;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;

/** 外部作业队列和租约。结果更新由调用方按会话、作业的顺序加锁。 */
@Repository
@RequiredArgsConstructor
public class AsyncServiceJobRepository {
    private final JngAsyncServiceJobMapper jobs;
    private final JngRuntimeLockMapper locks;
    private final String instance = UUID.randomUUID().toString();

    /** 与会话挂起在同一事务插入。 */
    public void insert(JngAsyncServiceJobEntity job) {
        jobs.insert(job);
    }

    /** 事务中锁定哨兵行，未升级的环境禁止无锁抢占。 */
    private void lock(String key) {
        if (locks.lockByKey(key) == null) {
            throw new IllegalStateException("Missing runtime lock: " + key);
        }
        locks.touchOwner(key, instance);
    }

    /** 单条认领，令牌包含尝试 ID，防止同机旧线程覆盖重试。 */
    public JngAsyncServiceJobEntity claim(int seconds) {
        lock("async_job_dispatch");
        String id = jobs.findNextClaimableId();
        if (id == null || jobs.claim(id, instance + "/" + UUID.randomUUID(), seconds) != 1) {
            return null;
        }
        return jobs.selectById(id);
    }

    /** 心跳线程只续约仍归本次执行的作业。 */
    public boolean renew(JngAsyncServiceJobEntity job, int seconds) {
        return jobs.renew(job.getId(), job.getOwnerInstance(), seconds) == 1;
    }

    /** 检查实时会话和作业状态。 */
    public boolean active(JngAsyncServiceJobEntity job) {
        return jobs.active(job.getId(), job.getOwnerInstance());
    }

    /** 持有会话锁后复核令牌和数据库时间。 */
    public boolean lockOwned(JngAsyncServiceJobEntity job, boolean expired) {
        return jobs.lockOwned(job.getId(), job.getOwnerInstance(), expired) != null;
    }

    /** 全局串行扫描过期作业。 */
    public List<JngAsyncServiceJobEntity> expired() {
        lock("async_job_recovery");
        return jobs.expired();
    }

    /** 失败的外部执行与失败的恢复轮按不同策略重试。 */
    public JngAsyncServiceJobEntity retryable(String sessionId) {
        return jobs.retryable(sessionId);
    }

    /** 只读取精确匹配恢复运行的已完成作业。 */
    public JngAsyncServiceJobEntity completed(String sessionId, String resumeRunId) {
        return jobs.selectOne(new LambdaQueryWrapper<JngAsyncServiceJobEntity>()
                .eq(JngAsyncServiceJobEntity::getSessionId, sessionId)
                .eq(JngAsyncServiceJobEntity::getResumeRunId, resumeRunId)
                .eq(JngAsyncServiceJobEntity::getStatus, RecordStatus.COMPLETED));
    }

    /** 查询指定会话最近一次已完成的指定工具异步作业，用于落库前 SHA-256 防篡改校验。 */
    public JngAsyncServiceJobEntity findLatestCompleted(String sessionId, String toolName) {
        return jobs.selectOne(new LambdaQueryWrapper<JngAsyncServiceJobEntity>()
                .eq(JngAsyncServiceJobEntity::getSessionId, sessionId)
                .eq(JngAsyncServiceJobEntity::getToolName, toolName)
                .eq(JngAsyncServiceJobEntity::getStatus, RecordStatus.COMPLETED)
                .orderByDesc(JngAsyncServiceJobEntity::getFinishedAt)
                .orderByDesc(JngAsyncServiceJobEntity::getCreatedAt)
                .last("LIMIT 1"));
    }

    /** 释放池满时的认领，或在用户重试时复用失败作业与原请求。 */
    public boolean requeue(JngAsyncServiceJobEntity job) {
        var update = change(job).eq(JngAsyncServiceJobEntity::getStatus, job.getStatus())
                .set(JngAsyncServiceJobEntity::getStatus, RecordStatus.QUEUED)
                .set(JngAsyncServiceJobEntity::getProgressJson, null)
                .set(JngAsyncServiceJobEntity::getErrorMessage, null)
                .set(JngAsyncServiceJobEntity::getStartedAt, null)
                .set(JngAsyncServiceJobEntity::getFinishedAt, null)
                .set(JngAsyncServiceJobEntity::getLeaseUntil, null)
                .set(JngAsyncServiceJobEntity::getOwnerInstance, null);
        if (RecordStatus.RUNNING.equals(job.getStatus())) {
            update.eq(JngAsyncServiceJobEntity::getOwnerInstance, job.getOwnerInstance());
        }
        return jobs.update(null, update) == 1;
    }

    /** 更新当前进度。 */
    public void progress(JngAsyncServiceJobEntity job, String progress) {
        jobs.update(null, change(job).set(JngAsyncServiceJobEntity::getProgressJson, progress));
    }

    /** 提交结果和恢复关联。重试恢复轮只替换关联，不改写结果。 */
    public void linkResume(JngAsyncServiceJobEntity job, String runId, AsyncJobOutcome outcome) {
        var update = change(job).set(JngAsyncServiceJobEntity::getResumeRunId, runId);
        if (outcome != null) {
            update.set(JngAsyncServiceJobEntity::getStatus, RecordStatus.COMPLETED)
                    .set(JngAsyncServiceJobEntity::getFinishedAt, LocalDateTime.now())
                    .set(JngAsyncServiceJobEntity::getLeaseUntil, null)
                    .set(JngAsyncServiceJobEntity::getResultSummaryJson,
                            outcome.summaryJson() == null ? null : outcome.summaryJson().toString())
                    .set(JngAsyncServiceJobEntity::getResultFileRef, outcome.resultFileRef())
                    .set(JngAsyncServiceJobEntity::getResultSha256, outcome.resultSha256());
        }
        jobs.update(null, update);
    }

    /** 标记失败，保留请求和检查点以供重试。 */
    public void fail(JngAsyncServiceJobEntity job, String error) {
        jobs.update(null, change(job).set(JngAsyncServiceJobEntity::getStatus, RecordStatus.FAILED)
                .set(JngAsyncServiceJobEntity::getErrorMessage, error)
                .set(JngAsyncServiceJobEntity::getLeaseUntil, null)
                .set(JngAsyncServiceJobEntity::getFinishedAt, LocalDateTime.now()));
    }

    /** 停止会话时一并取消所有未完成的作业。 */
    public void cancel(String sessionId) {
        LocalDateTime now = LocalDateTime.now();
        jobs.update(null, new LambdaUpdateWrapper<JngAsyncServiceJobEntity>()
                .eq(JngAsyncServiceJobEntity::getSessionId, sessionId)
                .in(JngAsyncServiceJobEntity::getStatus, RecordStatus.QUEUED, RecordStatus.RUNNING)
                .set(JngAsyncServiceJobEntity::getStatus, RecordStatus.CANCELLED)
                .set(JngAsyncServiceJobEntity::getLeaseUntil, null)
                .set(JngAsyncServiceJobEntity::getUpdatedAt, now)
                .set(JngAsyncServiceJobEntity::getFinishedAt, now));
    }

    /** 按主键更新并维护时间。 */
    private LambdaUpdateWrapper<JngAsyncServiceJobEntity> change(JngAsyncServiceJobEntity job) {
        return new LambdaUpdateWrapper<JngAsyncServiceJobEntity>()
                .eq(JngAsyncServiceJobEntity::getId, job.getId())
                .set(JngAsyncServiceJobEntity::getUpdatedAt, LocalDateTime.now());
    }
}
