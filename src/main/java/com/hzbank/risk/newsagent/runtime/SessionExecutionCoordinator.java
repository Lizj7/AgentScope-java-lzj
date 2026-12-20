package com.hzbank.risk.newsagent.runtime;

import com.hzbank.risk.newsagent.util.LogSupport;

import com.hzbank.risk.newsagent.util.MdcScope;
import com.hzbank.risk.newsagent.util.SessionTraceCache;
import com.hzbank.risk.newsagent.util.MdcUtils;

import com.hzbank.risk.newsagent.common.platform.constant.RecordStatus;
import com.hzbank.risk.newsagent.common.platform.constant.RuntimeLimits;
import com.hzbank.risk.newsagent.config.platform.PlatformProperties;
import com.hzbank.risk.newsagent.runtime.RuntimeModels.RuntimeCheckpoint;
import com.hzbank.risk.newsagent.runtime.RuntimeModels.RuntimeResult;
import com.hzbank.risk.newsagent.service.platform.RunArchiveService;
import com.hzbank.risk.newsagent.service.platform.RuntimeJournalService;
import com.hzbank.risk.newsagent.service.platform.SubagentSlotReleasedEvent;
import com.hzbank.risk.newsagent.service.platform.AsyncServiceJobQueuedEvent;

import io.agentscope.harness.agent.HarnessAgent;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.core.task.TaskExecutor;
import org.springframework.scheduling.TaskScheduler;
import org.springframework.stereotype.Component;

import java.time.Duration;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ScheduledFuture;

/** 智能体会话执行协调器，负责异步任务投递、租约心跳续期、中断槽位维护与终态归档触发。 */
@Component
public class SessionExecutionCoordinator {

    private static final Logger LOGGER = LoggerFactory.getLogger(SessionExecutionCoordinator.class);

    private final TaskExecutor executor;

    private final TaskScheduler heartbeatScheduler;

    private final AgentScopeRuntime runtime;

    private final RuntimeJournalService journalService;

    private final PlatformProperties properties;

    private final RunArchiveService runArchiveService;

    private final ApplicationEventPublisher eventPublisher;

    /** 注入运行线程池、心跳调度器及终态归档服务。 */
    public SessionExecutionCoordinator(
            @Qualifier("agentRuntimeExecutor") TaskExecutor executor,
            @Qualifier("agentRuntimeHeartbeatScheduler") TaskScheduler heartbeatScheduler,
            AgentScopeRuntime runtime,
            RuntimeJournalService journalService,
            PlatformProperties properties,
            RunArchiveService runArchiveService,
            ApplicationEventPublisher eventPublisher) {
        this.executor = executor;
        this.heartbeatScheduler = heartbeatScheduler;
        this.runtime = runtime;
        this.journalService = journalService;
        this.properties = properties;
        this.runArchiveService = runArchiveService;
        this.eventPublisher = eventPublisher;
    }

    /** 活跃执行槽位：sessionId → agent 引用，用于在 stop 时调用 agent.interrupt() 触发 SDK 中断。submit 阶段即占位（agent=null），消除竞态窗口。 */
    private final Map<String, ActiveExecution> activeExecutions = new ConcurrentHashMap<>();

    /**
     * 会话归属映射：sessionId → conversationId（用户对话会话）。
     *
     * <p>jng_agent_session 表不存 conversation_id，而 MCP 留痕需要三级 ID 中的对话维度，
     * 故在此内存维护映射：ChatService.reserve() 创建任务时写入，registeringExecute 开始时读取，
     * cleanup 时移除防膨胀。直连 /sessions 接口与 debug run 不写入，conversationOf 返回 null。
     */
    private final Map<String, String> sessionConversationMap = new ConcurrentHashMap<>();

    /** 封装单次执行的 HarnessAgent 引用；agent 为 null 表示已占位但尚未构建完成。 */
    private record ActiveExecution(HarnessAgent agent) {}

    /**
     * 绑定 sessionId 所属的用户对话会话 ID（仅 conversationId 非空时写入，putIfAbsent 幂等）。
     * 在 ChatService.reserve() agent 分支 createSession 拿到 task.id() 后调用，最贴近产生点。
     */
    public void bindConversation(String sessionId, String conversationId) {
        if (sessionId == null || conversationId == null || conversationId.isBlank()) {
            return;
        }
        sessionConversationMap.putIfAbsent(sessionId, conversationId);
    }

    /** 读取 sessionId 所属的用户对话会话 ID；无绑定（直连 /sessions、debug run）返回 null。 */
    public String findBoundConversationId(String sessionId) {
        return sessionId == null ? null : sessionConversationMap.get(sessionId);
    }

    /** 根据运行租约时长计算租约心跳续期间隔。 */
    private Duration computeHeartbeatInterval() {
        int seconds =
                Math.max(
                        1,
                        Math.min(
                                RuntimeLimits.MAX_HEARTBEAT_INTERVAL_SECONDS,
                                properties.getRuntimeLeaseSeconds()
                                        / RuntimeLimits.HEARTBEAT_LEASE_DIVISOR));
        return Duration.ofSeconds(seconds);
    }

    /**
     * 【异步执行 | 线程池: agentRuntimeExecutor】
     * 认领运行租约并向异步执行器投递检查点任务；重复认领或槽位冲突时安全退回。
     */
    public void submitCheckpointAsync(RuntimeCheckpoint checkpoint) {
        submitCheckpointAsync(checkpoint, false);
    }

    /**
     * 【异步执行 | 线程池: agentRuntimeExecutor】
     * 认领运行租约并向异步执行器投递检查点任务。
     *
     * @param checkpoint      待执行检查点
     * @param requeueOnReject 本地线程池拒绝时是否退回 {@code queued}（多副本调度场景为 true，直连场景为 false）
     * @return true 表示已成功投递至本地执行器；false 表示未认领或已安全退回队列
     */
    public boolean submitCheckpointAsync(RuntimeCheckpoint checkpoint, boolean requeueOnReject) {
        String trace = SessionTraceCache.resolve(checkpoint.sessionId());
        try (MdcScope ignored = checkpointScope(checkpoint, trace)) {
            return claimAndSubmit(checkpoint, requeueOnReject, trace);
        }
    }

    /** 新执行与续租分别拥有独立 span，复用本次认领时的链路。 */
    private MdcScope checkpointScope(RuntimeCheckpoint checkpoint, String trace) {
        String job = checkpoint.externalResult() == null ? null : checkpoint.externalResult().asyncJobId();
        return MdcScope.withTaskContext(trace, null, checkpoint.operNo(), checkpoint.conversationId(),
                checkpoint.sessionId(), checkpoint.runId(), job);
    }

    /** 认领后向 agentRuntimeExecutor 异步提交，拒绝时依原策略处理。 */
    private boolean claimAndSubmit(RuntimeCheckpoint checkpoint, boolean requeueOnReject, String trace) {
        if (!journalService.claimExecution(checkpoint)) {
            LOGGER.warn("[执行协调] 子任务已被其他线程或副本认领，忽略本次投递 sessionId={} runId={}",
                    checkpoint.sessionId(),
                    checkpoint.runId());
            return false;
        }
        // 预注册执行槽位：submit 阶段即占位（agent=null），消除 submit→execute 之间的竞态窗口
        ActiveExecution placeholder = new ActiveExecution(null);
        ActiveExecution existing = activeExecutions.putIfAbsent(checkpoint.sessionId(), placeholder);
        if (existing != null) {
            // 短作业可能在前一轮提交后、释放本机槽位前完成。
            LOGGER.warn("[执行协调] 本副本已存在同会话活跃执行 sessionId={} runId={} requeue={}",
                    checkpoint.sessionId(), checkpoint.runId(), requeueOnReject);
            if (requeueOnReject) {
                journalService.requeueClaimedExecution(checkpoint);
                return false;
            }
            journalService.fail(checkpoint, "Another execution is already active for this session");
            return false;
        }
        try {
            executor.execute(() -> {
                try (MdcScope ignored = checkpointScope(checkpoint, trace)) {
                    runCheckpointExecution(checkpoint);
                }
            });
            LOGGER.info("[执行协调] 已认领并投递子任务执行 agentId={} isResume={} heartbeatInterval={}s",
                    checkpoint.agentId(), checkpoint.externalResult() != null,
                    computeHeartbeatInterval().toSeconds());
            return true;
        } catch (RuntimeException exception) {
            activeExecutions.remove(checkpoint.sessionId());
            if (requeueOnReject) {
                LOGGER.warn(
                        "[执行协调] 本副本执行池拒绝子任务，退回 queued 交由其他副本 sessionId={} runId={}",
                        checkpoint.sessionId(),
                        checkpoint.runId(),
                        exception);
                journalService.requeueClaimedExecution(checkpoint);
                return false;
            }
            LOGGER.error("[执行协调] 本副本执行池已满，子任务标记失败 sessionId={} runId={}",
                    checkpoint.sessionId(), checkpoint.runId(), exception);
            journalService.fail(checkpoint, "Agent runtime queue is full");
            throw exception;
        }
    }

    /** 判断指定会话当前是否存在活跃执行槽位。 */
    public boolean isActive(String sessionId) {
        return activeExecutions.containsKey(sessionId);
    }

    /**
     * 停止指定会话的智能体执行：调用 SDK 的 {@code agent.interrupt(userId, sessionId)} 触发该
     * session 槽位的 {@code InterruptControl}，由 SDK 在下一个 reasoning/acting 迭代边界或模型流
     * chunk 处终止执行并走恢复流程。
     *
     * <p>已知局限：MCP 工具执行期间 SDK 无中断检查点，若会话正阻塞在 MCP HTTP 调用上，
     * 中断信号需等当前工具返回后才生效（最坏等一个工具超时）。
     *
     * @return true 表示存在活跃执行且 agent 已就绪并已发起中断；
     *         false 表示无活跃执行（waiting_human / 已结束）或 agent 尚未构建完成
     *         （此窗口期由 journalService.stopSession 的 DB 路径兜底标记终态）
     */
    public boolean stop(String sessionId) {
        ActiveExecution execution = activeExecutions.get(sessionId);
        if (execution == null || execution.agent() == null) {
            return false;
        }
        execution.agent().interrupt("platform", sessionId);
        LOGGER.info("[执行协调] 已向子任务发起中断 sessionId={}", sessionId);
        return true;
    }

    /**
     * 【异步执行】由 {@code agentRuntimeExecutor} 执行检查点，运行期间由调度器定时续租。
     * 记录运行结果后取消心跳。成功、失败或停止时，在当前工作线程同步执行 NAS 归档。
     * 最后释放执行槽位并发布 {@code SubagentSlotReleasedEvent}。
     */
    private void runCheckpointExecution(RuntimeCheckpoint checkpoint) {
        String sessionId = checkpoint.sessionId();
        ScheduledFuture<?> heartbeat = null;
        // 终态跟踪：finish 分支取 result.status()（SUCCEEDED/FAILED/STOPPED/WAITING_HUMAN），
        // fail 分支固定为 FAILED。在 finally 中据此触发 NAS 归档（releaseExecutionSlot 之前，operNo/conversationId 仍有效）。
        String terminalStatus = null;
        String finalStage = null;
        long startNanos = System.nanoTime();
        LOGGER.info("[执行协调] 子任务开始执行 agentId={} isResume={}",
                checkpoint.agentId(), checkpoint.externalResult() != null);
        try {
            String trace = MdcUtils.getTraceId();
            heartbeat =
                    heartbeatScheduler.scheduleAtFixedRate(
                            () -> {
                                try (MdcScope ignored = checkpointScope(checkpoint, trace)) {
                                    renewExecutionLease(checkpoint);
                                }
                            }, computeHeartbeatInterval());
            // agent 构建完成后立即注册到活跃槽位（替换占位符），使 stop() 可调用 agent.interrupt()；
            // 槽位在 finally 中移除，执行结束后 stop() 自然返回 false。
            RuntimeResult result =
                    runtime.registeringExecute(
                            checkpoint,
                            agent -> {
                                ActiveExecution slot = activeExecutions.get(sessionId);
                                if (slot != null) {
                                    activeExecutions.put(sessionId, new ActiveExecution(agent));
                                }
                            });
            journalService.finish(checkpoint, result);
            terminalStatus = result.status();
            finalStage = result.currentStage();
        } catch (RuntimeException exception) {
            LOGGER.error(
                    "[执行协调] 子任务执行失败 sessionId={} runId={} costMs={}",
                    sessionId,
                    checkpoint.runId(),
                    LogSupport.costMs(startNanos),
                    exception);
            journalService.fail(checkpoint, exception.getMessage());
            terminalStatus = RecordStatus.FAILED;
        } finally {
            if (heartbeat != null) {
                heartbeat.cancel(false);
            }
            LOGGER.info("[执行协调] 子任务执行结束 terminalStatus={} finalStage={} costMs={}",
                    terminalStatus == null ? RecordStatus.FAILED : terminalStatus,
                    finalStage == null ? "-" : finalStage, LogSupport.costMs(startNanos));
            triggerArchiveIfTerminal(checkpoint, terminalStatus);
            releaseExecutionSlot(sessionId);
            if (RecordStatus.WAITING_ASYNC_JOB.equals(terminalStatus)) {
                eventPublisher.publishEvent(new AsyncServiceJobQueuedEvent(sessionId));
            }
            // 无论任务到达终态还是进入 waiting_human，均释放并发计算槽位并事件唤醒排队调度器
            eventPublisher.publishEvent(
                    new SubagentSlotReleasedEvent(
                            sessionId, terminalStatus == null ? RecordStatus.FAILED : terminalStatus));
        }
    }

    /**
     * 【同步触发】
     * 终态归档触发：仅 succeeded/failed/stopped 三态触发，WAITING_HUMAN/running 不触发。
     * 在释放执行槽位前同步完成过程文件与 PDF 报告归档，确保数据状态一致性；失败仅记日志，绝不影响主流程。
     */
    private void triggerArchiveIfTerminal(RuntimeCheckpoint checkpoint, String status) {
        boolean terminal =
                RecordStatus.SUCCEEDED.equals(status)
                        || RecordStatus.FAILED.equals(status)
                        || RecordStatus.STOPPED.equals(status);
        if (!terminal) {
            return;
        }
        try {
            runArchiveService.archiveSync(
                    checkpoint.sessionId(),
                    checkpoint.runId(),
                    checkpoint.operNo(),
                    checkpoint.conversationId());
        } catch (RuntimeException e) {
            LOGGER.warn(
                    "[产物归档] 终态同步归档失败（不影响主流程） sessionId={} status={}",
                    checkpoint.sessionId(), status, e);
        }
    }

    /** 清理执行槽位与会话归属映射（run 结束即释放，防内存膨胀）。 */
    private void releaseExecutionSlot(String sessionId) {
        activeExecutions.remove(sessionId);
        sessionConversationMap.remove(sessionId);
    }

    /**
     * 【定时异步回调 | 调度器: agentRuntimeHeartbeatScheduler】
     * 定时续期当前运行记录的租约时间，防止长耗时任务被误判为过期失败；
     * 若续租返回 false（说明已被其他副本停止或僵尸回收），立即触发本副本 {@code agent.interrupt()}。
     */
    private void renewExecutionLease(RuntimeCheckpoint checkpoint) {
        try {
            if (!journalService.heartbeat(checkpoint)) {
                LOGGER.warn(
                        "[执行协调] 运行租约已失效（已被停止或僵尸回收），触发本副本中断 sessionId={} runId={}",
                        checkpoint.sessionId(),
                        checkpoint.runId());
                stop(checkpoint.sessionId());
                return;
            }
            LOGGER.debug("[执行协调] 运行租约续租成功 sessionId={} runId={}",
                    checkpoint.sessionId(), checkpoint.runId());
            // 同步续期沙箱 TTL（如果有沙箱且即将到期）
            runtime.renewSandboxIfDue(checkpoint.sessionId());
        } catch (RuntimeException exception) {
            LOGGER.warn(
                    "[执行协调] 运行租约续租异常 sessionId={} runId={}",
                    checkpoint.sessionId(),
                    checkpoint.runId(),
                    exception);
        }
    }
}
