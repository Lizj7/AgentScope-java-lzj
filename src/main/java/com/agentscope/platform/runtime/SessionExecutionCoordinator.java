package com.agentscope.platform.runtime;

import com.agentscope.platform.config.PlatformProperties;
import com.agentscope.platform.persistence.RuntimeJournalService;
import com.agentscope.platform.runtime.RuntimeModels.RuntimeCheckpoint;
import com.agentscope.platform.runtime.RuntimeModels.RuntimeResult;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ScheduledFuture;
import java.time.Duration;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.core.task.TaskExecutor;
import org.springframework.scheduling.TaskScheduler;
import org.springframework.stereotype.Component;

@Component
public class SessionExecutionCoordinator {

    private static final Logger LOGGER = LoggerFactory.getLogger(SessionExecutionCoordinator.class);

    private final TaskExecutor executor;

    private final AgentScopeRuntime runtime;

    private final RuntimeJournalService journalService;

    private final TaskScheduler heartbeatScheduler;

    private final Duration heartbeatInterval;

    private final Set<String> activeSessions = ConcurrentHashMap.newKeySet();

    public SessionExecutionCoordinator(
            @Qualifier("agentRuntimeExecutor") TaskExecutor executor,
            @Qualifier("agentRuntimeHeartbeatScheduler") TaskScheduler heartbeatScheduler,
            AgentScopeRuntime runtime,
            RuntimeJournalService journalService,
            PlatformProperties properties) {
        this.executor = executor;
        this.heartbeatScheduler = heartbeatScheduler;
        this.runtime = runtime;
        this.journalService = journalService;
        int intervalSeconds = Math.max(1, Math.min(30, properties.getRuntimeLeaseSeconds() / 3));
        this.heartbeatInterval = Duration.ofSeconds(intervalSeconds);
    }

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

    public boolean isActive(String sessionId) {
        return activeSessions.contains(sessionId);
    }

    private void execute(RuntimeCheckpoint checkpoint) {
        ScheduledFuture<?> heartbeat = null;
        try {
            heartbeat = heartbeatScheduler.scheduleAtFixedRate(
                    () -> heartbeat(checkpoint), heartbeatInterval);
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
