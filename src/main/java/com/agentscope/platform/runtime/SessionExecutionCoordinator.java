package com.agentscope.platform.runtime;

import com.agentscope.platform.persistence.RuntimeJournalService;
import com.agentscope.platform.runtime.RuntimeModels.RuntimeCheckpoint;
import com.agentscope.platform.runtime.RuntimeModels.RuntimeResult;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.core.task.TaskExecutor;
import org.springframework.stereotype.Component;

@Component
public class SessionExecutionCoordinator {

    private static final Logger LOGGER = LoggerFactory.getLogger(SessionExecutionCoordinator.class);

    private final TaskExecutor executor;

    private final AgentScopeRuntime runtime;

    private final RuntimeJournalService journalService;

    private final Set<String> activeSessions = ConcurrentHashMap.newKeySet();

    public SessionExecutionCoordinator(
            @Qualifier("agentRuntimeExecutor") TaskExecutor executor,
            AgentScopeRuntime runtime,
            RuntimeJournalService journalService) {
        this.executor = executor;
        this.runtime = runtime;
        this.journalService = journalService;
    }

    public void submit(RuntimeCheckpoint checkpoint) {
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
        try {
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
            activeSessions.remove(checkpoint.sessionId());
        }
    }
}
