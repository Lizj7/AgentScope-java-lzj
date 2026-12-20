package com.hzbank.risk.newsagent.runtime;

import com.hzbank.risk.newsagent.util.LogSupport;

import com.hzbank.risk.newsagent.util.MdcScope;
import com.hzbank.risk.newsagent.util.SessionTraceCache;

import com.hzbank.risk.newsagent.common.platform.constant.ErrorMessages;
import com.hzbank.risk.newsagent.common.platform.constant.RecordStatus;
import com.hzbank.risk.newsagent.config.platform.PlatformProperties;
import com.hzbank.risk.newsagent.mapper.platform.JngAgentRunMapper;
import com.hzbank.risk.newsagent.mapper.platform.JngAgentSessionMapper;
import com.hzbank.risk.newsagent.mapper.platform.JngRuntimeLockMapper;
import com.hzbank.risk.newsagent.mapper.platform.projection.ExpiredSessionProjection;
import com.hzbank.risk.newsagent.service.platform.SubagentSlotReleasedEvent;
import com.hzbank.risk.newsagent.service.platform.AsyncServiceJobService;
import com.hzbank.risk.newsagent.service.sandbox.opensandbox.OpenSandboxLifecycleManager;
import com.xxl.job.core.context.XxlJobContext;
import com.xxl.job.core.context.XxlJobHelper;
import com.xxl.job.core.handler.annotation.XxlJob;

import lombok.RequiredArgsConstructor;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.context.event.EventListener;
import org.springframework.dao.DataAccessException;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.transaction.support.TransactionTemplate;

import java.net.InetAddress;
import java.util.List;

/**
 * 运行时故障恢复与僵尸任务巡检服务。
 *
 * <p>基于 TiDB {@code jng_runtime_lock('expired_recovery')} 悲观行锁保证多副本同一时刻仅有一个副本执行扫描：
 * <ul>
 *   <li>应用启动就绪时扫描一次（{@link ApplicationReadyEvent}）；</li>
 *   <li>运行期按 {@code platform.runtime-recovery-interval-ms}（默认 60 秒）定时巡检；</li>
 *   <li>同时保留 {@code @XxlJob("recoverExpiredAgentExecutionsJob")} 入口，支持运维按需切由 XXL-Job 接管。</li>
 * </ul>
 * 扫描命中超时僵尸会话后，事务内批量标记为 {@code failed} 并清空 {@code sandbox_id}，
 * 事务外远程销毁关联的孤儿 OpenSandbox 容器并发布槽位释放事件唤醒排队任务。
 */
@Component
@RequiredArgsConstructor
public class RuntimeRecoveryService {

    private static final Logger LOGGER = LoggerFactory.getLogger(RuntimeRecoveryService.class);

    private static final String LOCK_KEY_EXPIRED_RECOVERY = "expired_recovery";

    private final JngAgentSessionMapper jngAgentSessionMapper;

    private final JngAgentRunMapper jngAgentRunMapper;

    private final JngRuntimeLockMapper runtimeLockMapper;

    private final OpenSandboxLifecycleManager openSandboxLifecycleManager;

    private final PlatformProperties properties;

    private final TransactionTemplate transactions;

    private final ApplicationEventPublisher eventPublisher;

    private final AsyncServiceJobService asyncJobs;

    /** 当前副本实例标识（优先 K8s Pod HOSTNAME）。 */
    private final String instanceId = resolveInstanceId();

    /**
     * 【事件驱动 | Spring @EventListener(ApplicationReadyEvent.class)】
     * 应用完全启动就绪后自动触发一次僵尸任务与孤儿沙箱清理。
     */
    @EventListener(ApplicationReadyEvent.class)
    public void markExpiredJavaExecutionsFailed() {
        recoverExpiredExecutions();
    }

    /**
     * 【定时异步调度 | Spring @Scheduled(fixedDelayString)】
     * 按配置间隔（默认 60 秒）执行多副本互斥僵尸任务与孤儿沙箱巡检。
     */
    @Scheduled(fixedDelayString = "${platform.runtime-recovery-interval-ms:60000}")
    public void scheduledRecoverExpiredExecutions() {
        recoverExpiredExecutions();
    }

    /**
     * 【定时调度 | XXL-Job @XxlJob("recoverExpiredAgentExecutionsJob")】
     * 可选 XXL-Job 调度入口，供生产运维需要时统一托管巡检触发时机。
     */
    @XxlJob("recoverExpiredAgentExecutionsJob")
    public void xxlJobRecoverExpiredExecutions() {
        boolean inXxlJob = XxlJobContext.getXxlJobContext() != null;
        try {
            int recovered = recoverExpiredExecutions();
            if (inXxlJob) {
                XxlJobHelper.log("巡检完成，共回收租约超时会话 {} 条", recovered);
                XxlJobHelper.handleSuccess("巡检完成，回收超时会话 " + recovered + " 条");
            }
        } catch (Exception e) {
            LOGGER.warn("[故障恢复] XXL-Job 僵尸会话巡检执行异常", e);
            if (inXxlJob) {
                XxlJobHelper.handleFail("巡检失败: " + e.getMessage());
            }
        }
    }

    /**
     * 执行一轮分布式互斥的租约超时巡检：
     * 事务内加锁并批量将超时会话与 run 标记为 {@code failed}；
     * 事务外远程销毁关联的孤儿 OpenSandbox 容器并发布槽位释放事件唤醒排队调度器。
     *
     * @return 本轮成功回收的超时会话数
     */
    public int recoverExpiredExecutions() {
        try (MdcScope ignored = MdcScope.newTask()) {
            return recoverSessions();
        }
    }

    /** 回收调度轮次内的超时作业和会话。 */
    private int recoverSessions() {
        long startNanos = System.nanoTime();
        int recovered = 0;
        try {
            var expiredJobs = asyncJobs.recoverExpired();
            recovered = expiredJobs.size();
            if (!expiredJobs.isEmpty()) {
                LOGGER.warn("[故障恢复] 已回收租约超时异步作业 count={} sessionIds={} costMs={}",
                        expiredJobs.size(), summarizeIds(expiredJobs), LogSupport.costMs(startNanos));
            }
            for (String sessionId : expiredJobs) {
                try (MdcScope ignored = MdcScope.withTaskContext(SessionTraceCache.resolve(sessionId),
                        null, null, null, sessionId, null, null)) {
                    eventPublisher.publishEvent(new SubagentSlotReleasedEvent(sessionId, RecordStatus.FAILED));
                }
            }
        } catch (DataAccessException exception) {
            LOGGER.warn("[故障恢复] 扫描超时异步作业异常 costMs={}", LogSupport.costMs(startNanos), exception);
        }
        List<ExpiredSessionProjection> expiredSessions;
        try {
            expiredSessions =
                    transactions.execute(
                            status -> {
                                acquireRecoveryLock();
                                int leaseSeconds = properties.getRuntimeLeaseSeconds();
                                List<ExpiredSessionProjection> found =
                                        jngAgentSessionMapper.findExpiredRunningSessions(
                                                leaseSeconds);
                                if (found == null || found.isEmpty()) {
                                    return List.of();
                                }
                                int sessions =
                                        jngAgentSessionMapper.failExpiredSessions(leaseSeconds);
                                int runs =
                                        jngAgentRunMapper.failExpiredRuns(
                                                leaseSeconds,
                                                ErrorMessages
                                                        .AGENT_RUNTIME_LEASE_EXPIRED_RETRY_FROM_THE_JAVA_CHECKPOINT);
                                LOGGER.warn(
                                        "[故障恢复] 已标记超时僵尸会话为失败 sessions={} runs={} lease={}s sessionIds={}",
                                        sessions,
                                        runs,
                                        leaseSeconds,
                                        summarizeExpired(found));
                                return found;
                            });
        } catch (DataAccessException exception) {
            LOGGER.warn("[故障恢复] 扫描超时智能体会话异常 costMs={}", LogSupport.costMs(startNanos), exception);
            return recovered;
        }

        if (expiredSessions == null || expiredSessions.isEmpty()) {
            return recovered;
        }

        // 事务提交后在锁外清理孤儿 OpenSandbox 容器，避免远程 HTTP 调用拉长数据库行锁持有时间
        int killedSandboxes = 0;
        for (ExpiredSessionProjection expired : expiredSessions) {
            if (expired == null
                    || expired.getSandboxId() == null
                    || expired.getSandboxId().isBlank()) {
                continue;
            }
            try (MdcScope ignored = MdcScope.withTaskContext(SessionTraceCache.resolve(expired.getId()),
                    null, null, null, expired.getId(), null, null)) {
                if (openSandboxLifecycleManager.killSandboxQuietly(expired.getSandboxId())) {
                    killedSandboxes++;
                }
            }
        }
        LOGGER.info(
                "[故障恢复] 僵尸会话回收完成 recoveredSessions={} killedSandboxes={} sessionIds={} costMs={}",
                expiredSessions.size(),
                killedSandboxes,
                summarizeExpired(expiredSessions),
                LogSupport.costMs(startNanos));

        // 唤醒本副本排队调度器立即补位
        eventPublisher.publishEvent(
                new SubagentSlotReleasedEvent(
                        "recovery:" + expiredSessions.size(), RecordStatus.FAILED));
        return recovered + expiredSessions.size();
    }

    /** 汇总超时会话 ID 摘要，最多展示前 10 条避免日志过长。 */
    private static String summarizeExpired(List<ExpiredSessionProjection> expiredSessions) {
        List<String> ids = expiredSessions.stream()
                .filter(item -> item != null && item.getId() != null)
                .map(ExpiredSessionProjection::getId)
                .toList();
        return summarizeIds(ids);
    }

    /** 将会话 ID 列表格式化为定长摘要。 */
    private static String summarizeIds(List<String> ids) {
        if (ids == null || ids.isEmpty()) {
            return "[]";
        }
        int limit = Math.min(ids.size(), 10);
        String prefix = String.join(",", ids.subList(0, limit));
        return ids.size() > limit ? "[" + prefix + ",...共" + ids.size() + "条]" : "[" + prefix + "]";
    }

    /** 获取 TiDB 僵尸巡检分布式行锁（缺失哨兵行时自动幂等初始化）。 */
    private void acquireRecoveryLock() {
        String locked = runtimeLockMapper.lockByKey(LOCK_KEY_EXPIRED_RECOVERY);
        if (locked == null) {
            runtimeLockMapper.ensureLockRow(LOCK_KEY_EXPIRED_RECOVERY, instanceId);
            runtimeLockMapper.lockByKey(LOCK_KEY_EXPIRED_RECOVERY);
        }
        runtimeLockMapper.touchOwner(LOCK_KEY_EXPIRED_RECOVERY, instanceId);
    }

    /** 解析当前副本实例标识（优先 K8s Pod HOSTNAME，回退本机主机名与进程号）。 */
    private static String resolveInstanceId() {
        String host = System.getenv("HOSTNAME");
        if (host != null && !host.isBlank()) {
            return host.trim();
        }
        try {
            return InetAddress.getLocalHost().getHostName() + "-" + ProcessHandle.current().pid();
        } catch (Exception e) {
            return "node-" + ProcessHandle.current().pid();
        }
    }
}
