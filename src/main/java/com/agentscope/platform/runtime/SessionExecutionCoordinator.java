package com.agentscope.platform.runtime;

import com.agentscope.platform.common.constant.RuntimeLimits;
import com.agentscope.platform.config.PlatformProperties;
import com.agentscope.platform.runtime.RuntimeModels.RuntimeCheckpoint;
import com.agentscope.platform.runtime.RuntimeModels.RuntimeResult;
import com.agentscope.platform.service.RuntimeJournalService;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.core.task.TaskExecutor;
import org.springframework.scheduling.TaskScheduler;
import org.springframework.stereotype.Component;

import java.time.Duration;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ScheduledFuture;

/** SessionExecutionCoordinator 类型，封装当前模块的数据与行为。 */
@Component
@lombok.RequiredArgsConstructor
public class SessionExecutionCoordinator {

    private static final Logger LOGGER = LoggerFactory.getLogger(SessionExecutionCoordinator.class);

    @Qualifier("agentRuntimeExecutor")
    private final TaskExecutor executor;

    @Qualifier("agentRuntimeHeartbeatScheduler")
    private final TaskScheduler heartbeatScheduler;

    private final AgentScopeRuntime runtime;

    private final RuntimeJournalService journalService;

    private final PlatformProperties properties;

    private final Set<String> activeSessions = ConcurrentHashMap.newKeySet();

    /** 处理 heartbeatInterval 对应的业务逻辑。 */
    private Duration heartbeatInterval() {
        int seconds =
                Math.max(
                        1,
                        Math.min(
                                RuntimeLimits.MAX_HEARTBEAT_INTERVAL_SECONDS,
                                properties.getRuntimeLeaseSeconds()
                                        / RuntimeLimits.HEARTBEAT_LEASE_DIVISOR));
        return Duration.ofSeconds(seconds);
    }

    /** 处理 submit 对应的业务逻辑。 */
    public void submit(RuntimeCheckpoint checkpoint) {
        if (!journalService.claimExecution(checkpoint)) {
            LOGGER.warn(
                    "Ignoring an execution that was already claimed for session {} and run {}",
                    checkpoint.sessionId(),
                    checkpoint.runId());
            return;
        }
        if (!activeSessions.add(checkpoint.sessionId())) {
            journalService.fail(checkpoint, "Another execution is already active for this session");
            return;
        }
        try {
            executor.execute(() -> execute(checkpoint));
        } catch (RuntimeException exception) {
            activeSessions.remove(checkpoint.sessionId());
            journalService.fail(checkpoint, "Agent runtime queue is full");
            throw exception;
        }
    }

    /** 判断当前对象是否满足指定业务条件。 */
    public boolean isActive(String sessionId) {
        return activeSessions.contains(sessionId);
    }

    /** 处理 execute 对应的业务逻辑。 */
    private void execute(RuntimeCheckpoint checkpoint) {
        ScheduledFuture<?> heartbeat = null;
        try {
            heartbeat =
                    heartbeatScheduler.scheduleAtFixedRate(
                            () -> heartbeat(checkpoint), heartbeatInterval());
            RuntimeResult result = runtime.execute(checkpoint);
            journalService.finish(checkpoint, result);
        } catch (RuntimeException exception) {
            LOGGER.error(
                    "Agent runtime failed for session {} and run {}",
                    checkpoint.sessionId(),
                    checkpoint.runId(),
                    exception);
            journalService.fail(checkpoint, exception.getMessage());
        } finally {
            if (heartbeat != null) {
                heartbeat.cancel(false);
            }
            activeSessions.remove(checkpoint.sessionId());
        }
    }

    /** 处理 heartbeat 对应的业务逻辑。 */
    private void heartbeat(RuntimeCheckpoint checkpoint) {
        try {
            if (!journalService.heartbeat(checkpoint)) {
                LOGGER.warn(
                        "Runtime lease is no longer current for session {} and run {}",
                        checkpoint.sessionId(),
                        checkpoint.runId());
            }
        } catch (RuntimeException exception) {
            LOGGER.warn(
                    "Unable to renew runtime lease for session {} and run {}",
                    checkpoint.sessionId(),
                    checkpoint.runId(),
                    exception);
        }
    }
}
