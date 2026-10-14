package com.agentscope.platform.runtime;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.agentscope.platform.config.PlatformProperties;
import com.agentscope.platform.runtime.RuntimeModels.RuntimeCheckpoint;
import com.agentscope.platform.runtime.RuntimeModels.RuntimeResult;
import com.agentscope.platform.service.RuntimeJournalService;
import com.fasterxml.jackson.databind.ObjectMapper;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.core.task.TaskExecutor;
import org.springframework.scheduling.TaskScheduler;

import java.time.Duration;
import java.util.List;
import java.util.concurrent.ScheduledFuture;

class SessionExecutionCoordinatorTest {

    private final TaskExecutor executor = Runnable::run;

    private final TaskScheduler scheduler = mock(TaskScheduler.class);

    private final AgentScopeRuntime runtime = mock(AgentScopeRuntime.class);

    private final RuntimeJournalService journalService = mock(RuntimeJournalService.class);

    private SessionExecutionCoordinator coordinator;

    @BeforeEach
    void setUp() {
        PlatformProperties properties = new PlatformProperties();
        properties.setRuntimeLeaseSeconds(90);
        when(scheduler.scheduleAtFixedRate(any(Runnable.class), any(Duration.class)))
                .thenReturn(mock(ScheduledFuture.class));
        coordinator =
                new SessionExecutionCoordinator(
                        executor, scheduler, runtime, journalService, properties);
    }

    @Test
    void shouldExecuteOnlyAfterDatabaseClaimSucceeds() {
        RuntimeCheckpoint checkpoint = checkpoint();
        var objectMapper = new ObjectMapper();
        RuntimeResult result =
                new RuntimeResult(
                        "succeeded",
                        "done",
                        objectMapper.createObjectNode(),
                        objectMapper.createObjectNode(),
                        "complete",
                        null,
                        null,
                        List.of());
        when(journalService.claimExecution(checkpoint)).thenReturn(true);
        when(runtime.execute(checkpoint)).thenReturn(result);

        coordinator.submit(checkpoint);

        verify(runtime).execute(checkpoint);
        verify(journalService).finish(checkpoint, result);
    }

    @Test
    void shouldIgnoreExecutionAlreadyClaimedByAnotherWorker() {
        RuntimeCheckpoint checkpoint = checkpoint();
        when(journalService.claimExecution(checkpoint)).thenReturn(false);

        coordinator.submit(checkpoint);

        verify(runtime, never()).execute(any());
        verify(scheduler, never()).scheduleAtFixedRate(any(Runnable.class), any(Duration.class));
    }

    private RuntimeCheckpoint checkpoint() {
        var objectMapper = new ObjectMapper();
        return new RuntimeCheckpoint(
                "session-1",
                "run-1",
                "agent-1",
                "input",
                objectMapper.createObjectNode(),
                objectMapper.createObjectNode(),
                objectMapper.createObjectNode(),
                objectMapper.createArrayNode(),
                null);
    }
}
