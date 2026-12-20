package com.hzbank.risk.newsagent.service.platform;

import com.hzbank.risk.newsagent.util.LogSupport;

import com.hzbank.risk.newsagent.util.MdcScope;
import com.hzbank.risk.newsagent.util.SessionTraceCache;
import com.hzbank.risk.newsagent.util.MdcUtils;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.hzbank.risk.newsagent.common.platform.constant.RecordStatus;
import com.hzbank.risk.newsagent.config.platform.PlatformProperties;
import com.hzbank.risk.newsagent.entity.platform.JngAsyncServiceJobEntity;
import com.hzbank.risk.newsagent.mapper.platform.JngAgentSessionMapper;
import com.hzbank.risk.newsagent.repository.platform.AsyncServiceJobRepository;
import com.hzbank.risk.newsagent.runtime.SkillPackageMaterializer;
import com.hzbank.risk.newsagent.runtime.async.AsyncJobContext;
import com.hzbank.risk.newsagent.runtime.async.AsyncServiceJobRegistry;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.scheduling.TaskScheduler;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.scheduling.concurrent.ThreadPoolTaskExecutor;
import org.springframework.stereotype.Component;
import org.springframework.transaction.event.TransactionalEventListener;

import java.nio.file.Path;
import java.time.Duration;
import java.time.Instant;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.RejectedExecutionException;
import java.util.concurrent.ScheduledFuture;
import java.util.concurrent.atomic.AtomicBoolean;

/** 外部服务调度器。数据库是唯一排队位置，执行器没有本地等待队列。 */
@Slf4j
@Component
@RequiredArgsConstructor
public class AsyncServiceJobDispatcher {
    @Qualifier("asyncServiceJobExecutor")
    private final ThreadPoolTaskExecutor executor;
    @Qualifier("agentRuntimeHeartbeatScheduler")
    private final TaskScheduler scheduler;
    private final AsyncServiceJobService service;
    private final AsyncServiceJobRepository jobs;
    private final JngAgentSessionMapper sessions;
    private final SkillPackageMaterializer materializer;
    private final PlatformProperties properties;
    private final AsyncServiceJobRegistry registry;
    private final ObjectMapper mapper;
    private final SubagentTaskDispatcher dispatcher;
    private final ApplicationEventPublisher publisher;
    private final Map<String, Execution> active = new ConcurrentHashMap<>();
    private final AtomicBoolean dispatching = new AtomicBoolean();

    /** 【提交后事件】首次挂起由协调器在提交和释放槽位后发布，重试在事务内发布。 */
    @TransactionalEventListener(fallbackExecution = true)
    public void onQueued(AsyncServiceJobQueuedEvent event) {
        scheduler.schedule(this::dispatch, Instant.now());
    }

    /** 【提交后事件】换线程避免复用已提交的事务资源。 */
    @TransactionalEventListener
    public void onResume(AsyncServiceJobService.ResumeQueued event) {
        scheduler.schedule(dispatcher::tryDispatchPending, Instant.now());
    }

    /** 【提交后事件】立即中断本机执行，跨副本由每秒检测兜底。 */
    @TransactionalEventListener
    public void onCancelled(AsyncServiceJobService.Cancelled event) {
        active.values().stream().filter(ctx -> ctx.sessionId().equals(event.sessionId()))
                .forEach(Execution::cancel);
    }

    /** 【定时及入队事件调度】同一副本只运行一轮扫描，重叠唤醒直接返回，避免占用心跳线程等待。 */
    @Scheduled(fixedDelay = 3000)
    public void dispatch() {
        if (!dispatching.compareAndSet(false, true)) {
            return;
        }
        try (MdcScope ignored = MdcScope.newTask()) {
            dispatchAvailable();
        } finally {
            dispatching.set(false);
        }
    }

    /** 锁内认领，提交后投递；线程池饱和时归还认领。 */
    private void dispatchAvailable() {
        int available = executor.getMaxPoolSize() - executor.getActiveCount();
        for (int i = 0; i < available; i++) {
            var job = service.claim();
            if (job == null) {
                return;
            }
            String trace = SessionTraceCache.resolve(job.getSessionId());
            try (MdcScope ignored = jobScope(job, trace)) {
                executor.execute(() -> {
                    try (MdcScope task = jobScope(job, trace)) {
                        execute(job);
                    }
                });
            } catch (RejectedExecutionException full) {
                log.warn("[异步作业] 执行池饱和，归还作业等待下次调度 jobId={} tool={}",
                        job.getId(), job.getToolName());
                jobs.requeue(job);
                return;
            }
        }
    }

    /** 作业认领后立即隔离轮询或事件源的上下文。 */
    private MdcScope jobScope(JngAsyncServiceJobEntity job, String trace) {
        return MdcScope.withTaskContext(trace, null, null, null,
                job.getSessionId(), job.getRunId(), job.getId());
    }

    /** 【asyncServiceJobExecutor】外部调用全程不持有事务，不占用模型槽位或沙箱。 */
    private void execute(JngAsyncServiceJobEntity job) {
        long startNanos = System.nanoTime();
        var execution = new Execution(job);
        active.put(job.getOwnerInstance(), execution);
        ScheduledFuture<?> heartbeat = null;
        boolean failed = false;
        try {
            if (execution.isCancelled()) {
                log.info("[异步作业] 执行前检测到取消信号，中止执行 tool={} costMs={}",
                        job.getToolName(), LogSupport.costMs(startNanos));
                return;
            }
            heartbeat = scheduler.scheduleAtFixedRate(execution::heartbeat,
                    Instant.now().plusSeconds(1), Duration.ofSeconds(1));
            var session = sessions.selectById(job.getSessionId());
            MdcScope.putId(MdcUtils.OPER_NO, session.getOperNo());
            MdcScope.putId(MdcUtils.CONV_ID, session.getConversationId());
            execution.snapshot = MdcUtils.getCopyOfContextMap();
            log.info("[异步作业] 开始执行 tool={} stage={}",
                    job.getToolName(), job.getCheckpointCurrentStage());
            execution.workDir = materializer.resolveTaskWorkDir(
                    session.getConversationId(), job.getSessionId(), session.getOperNo());
            var handler = registry.require(job.getToolName());
            if (execution.isCancelled()) {
                log.info("[异步作业] 执行前检测到取消信号，中止执行 tool={} costMs={}",
                        job.getToolName(), LogSupport.costMs(startNanos));
                return;
            }
            var result = handler.execute(execution, mapper.readTree(job.getRequestJson()));
            // 处理器返回后由数据库行锁仲裁停止与完成，不再打断事务提交和提交后事件。
            execution.detach();
            Thread.interrupted();
            if (!execution.isCancelled()) {
                service.complete(job, result);
                log.info("[异步作业] 执行完成 tool={} fileRef={} costMs={}",
                        job.getToolName(),
                        result == null ? "-" : LogSupport.summary(result.resultFileRef()),
                        LogSupport.costMs(startNanos));
            } else {
                log.info("[异步作业] 执行后检测到取消信号，丢弃回执 tool={} costMs={}",
                        job.getToolName(), LogSupport.costMs(startNanos));
            }
        } catch (Exception exception) {
            execution.detach();
            // 解绑后不会再收到本次取消中断，避免带着处理器遗留的标志访问数据库。
            Thread.interrupted();
            // 外部异常可能含凭据或请求正文，只持久化错误类别。
            if (!execution.cancelled) {
                String error = "Async service failed: " + exception.getClass().getSimpleName();
                log.error("[异步作业] 执行失败 tool={} costMs={} error={}",
                        job.getToolName(), LogSupport.costMs(startNanos), LogSupport.error(exception), exception);
                failed = service.fail(job, error);
            } else {
                log.info("[异步作业] 执行因取消中断退出 tool={} costMs={}",
                        job.getToolName(), LogSupport.costMs(startNanos));
            }
        } finally {
            execution.detach();
            Thread.interrupted();
            active.remove(job.getOwnerInstance());
            if (heartbeat != null) {
                heartbeat.cancel(false);
            }
        }
        if (failed) {
            publisher.publishEvent(new SubagentSlotReleasedEvent(job.getSessionId(), RecordStatus.FAILED));
        }
    }

    /** 一个尝试对应一个上下文。中断与解绑互斥，避免迟到的回调打断线程池中下一项工作。 */
    @RequiredArgsConstructor
    private final class Execution implements AsyncJobContext {
        private final JngAsyncServiceJobEntity job;
        private Thread thread = Thread.currentThread();
        private volatile boolean cancelled;
        private Path workDir;
        private int ticks;
        // 定时器先启动，读取会话后原子发布含操作员和对话标识的完整快照。
        private volatile Map<String, String> snapshot = MdcUtils.getCopyOfContextMap();

        /** 返回作业 ID。 */
        @Override
        public String jobId() {
            return job.getId();
        }

        /** 返回会话 ID。 */
        @Override
        public String sessionId() {
            return job.getSessionId();
        }

        /** 返回发起运行 ID。 */
        @Override
        public String runId() {
            return job.getRunId();
        }

        /** 返回任务工作目录。 */
        @Override
        public Path taskWorkDir() {
            return workDir;
        }

        /** 【异步处理器回调】提交进度。 */
        @Override
        public void reportProgress(String step, int completed, int total, String message) {
            if (!cancelled) {
                service.progress(job, step, completed, total, message);
            }
        }

        /** 每次调用都复核跨实例状态。 */
        @Override
        public boolean isCancelled() {
            return cancelled || !jobs.active(job);
        }

        /** 【心跳调度器】每秒检测取消，每三分之一租期续约一次。 */
        private void heartbeat() {
            try (MdcScope ignored = MdcScope.withSnapshot(snapshot)) {
                try {
                    int seconds = properties.getRuntimeLeaseSeconds();
                    boolean renew = ++ticks % Math.max(1, seconds / 3) == 0;
                    if (renew ? !jobs.renew(job, seconds) : isCancelled()) {
                        cancel();
                    }
                } catch (RuntimeException unavailable) {
                    log.warn("[异步作业] 异步作业租约续租或取消检测异常 jobId={} error={}",
                            jobId(), LogSupport.error(unavailable));
                }
            }
        }

        /** 通知支持中断的阻塞调用及合作式处理器。 */
        private synchronized void cancel() {
            cancelled = true;
            if (thread != null) {
                thread.interrupt();
            }
        }

        /** 归还线程之前解除关联。 */
        private synchronized void detach() {
            thread = null;
        }
    }
}
