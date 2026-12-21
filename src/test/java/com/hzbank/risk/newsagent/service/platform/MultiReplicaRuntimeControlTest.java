package com.hzbank.risk.newsagent.service.platform;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.hzbank.risk.newsagent.common.platform.constant.RecordStatus;
import com.hzbank.risk.newsagent.config.platform.PlatformProperties;
import com.hzbank.risk.newsagent.config.platform.SupervisorProperties;
import com.hzbank.risk.newsagent.dto.platform.SessionViews.AgentSessionView;
import com.hzbank.risk.newsagent.entity.platform.JngAgentRunEntity;
import com.hzbank.risk.newsagent.entity.platform.JngAgentSessionEntity;
import com.hzbank.risk.newsagent.mapper.platform.JngAgentRunEventMapper;
import com.hzbank.risk.newsagent.mapper.platform.JngAgentRunMapper;
import com.hzbank.risk.newsagent.mapper.platform.JngAgentStageResultMapper;
import com.hzbank.risk.newsagent.mapper.platform.JngAgentSessionMapper;
import com.hzbank.risk.newsagent.mapper.platform.JngFileAssetMapper;
import com.hzbank.risk.newsagent.mapper.platform.JngRuntimeLockMapper;
import com.hzbank.risk.newsagent.mapper.platform.projection.AgentSessionSummaryProjection;
import com.hzbank.risk.newsagent.mapper.platform.projection.ExpiredSessionProjection;
import com.hzbank.risk.newsagent.repository.platform.SessionCommandRepository;
import com.hzbank.risk.newsagent.repository.platform.SessionCommandRepository.LockedSession;
import com.hzbank.risk.newsagent.repository.platform.SessionQueryRepository;
import com.hzbank.risk.newsagent.repository.platform.SupervisorTaskRepository;
import com.hzbank.risk.newsagent.runtime.AgentScopeRuntime;
import com.hzbank.risk.newsagent.runtime.RuntimeModels.RuntimeCheckpoint;
import com.hzbank.risk.newsagent.runtime.RuntimeModels.RuntimeResult;
import com.hzbank.risk.newsagent.runtime.RuntimeRecoveryService;
import com.hzbank.risk.newsagent.runtime.SessionExecutionCoordinator;
import com.hzbank.risk.newsagent.service.sandbox.opensandbox.OpenSandboxClient;
import com.hzbank.risk.newsagent.service.sandbox.opensandbox.OpenSandboxClientOptions;
import com.hzbank.risk.newsagent.service.sandbox.opensandbox.OpenSandboxState;
import com.hzbank.risk.newsagent.service.sandbox.opensandbox.OpenSandboxLifecycleManager;
import com.hzbank.risk.newsagent.storage.NasTextWriter;

import io.agentscope.harness.agent.HarnessAgent;
import io.agentscope.harness.agent.sandbox.Sandbox;
import io.agentscope.harness.agent.sandbox.SandboxState;
import io.agentscope.harness.agent.sandbox.WorkspaceSpec;

import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.core.task.TaskExecutor;
import org.springframework.core.task.TaskRejectedException;
import org.springframework.scheduling.TaskScheduler;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.TransactionDefinition;
import org.springframework.transaction.TransactionStatus;
import org.springframework.transaction.support.SimpleTransactionStatus;
import org.springframework.transaction.support.TransactionTemplate;

import java.time.Duration;
import java.util.List;
import java.util.Optional;
import java.util.concurrent.ScheduledFuture;
import java.util.concurrent.atomic.AtomicReference;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * K8s 多副本纯 TiDB 全局并发控制、跨副本即时停止、僵尸恢复与幂等归档单元测试。
 */
class MultiReplicaRuntimeControlTest {

    /** 构造基于无副作用事务管理器的 TransactionTemplate，便于单测直接执行事务回调。 */
    private static TransactionTemplate noopTransactions() {
        PlatformTransactionManager txManager =
                new PlatformTransactionManager() {
                    @Override
                    public TransactionStatus getTransaction(TransactionDefinition definition) {
                        return new SimpleTransactionStatus();
                    }

                    @Override
                    public void commit(TransactionStatus status) {}

                    @Override
                    public void rollback(TransactionStatus status) {}
                };
        return new TransactionTemplate(txManager);
    }

    @Test
    void dispatcherUsesTidbRowLockAndRevertsWhenLaunchFails() {
        SupervisorProperties supervisorProps = new SupervisorProperties();
        SupervisorTaskRepository taskRepo = mock(SupervisorTaskRepository.class);
        SessionCommandRepository sessionCmdRepo = mock(SessionCommandRepository.class);
        SessionExecutionCoordinator coordinator = mock(SessionExecutionCoordinator.class);
        RuntimeJournalService journalService = mock(RuntimeJournalService.class);
        JngAgentRunMapper runMapper = mock(JngAgentRunMapper.class);
        JngRuntimeLockMapper lockMapper = mock(JngRuntimeLockMapper.class);
        OpenSandboxLifecycleManager lifecycleManager = mock(OpenSandboxLifecycleManager.class);
        ApplicationEventPublisher publisher = mock(ApplicationEventPublisher.class);

        when(lockMapper.lockByKey("subagent_dispatch")).thenReturn("subagent_dispatch");
        when(taskRepo.countGlobalRunning()).thenReturn(1L);

        JngAgentSessionEntity candidate = new JngAgentSessionEntity();
        candidate.setId("sess-queued-1");
        candidate.setOperNo("op01");
        candidate.setConversationId("conv-1");
        candidate.setStatus(RecordStatus.QUEUED);
        when(taskRepo.listQueuedSessions(32)).thenReturn(List.of(candidate));
        when(taskRepo.countOperatorRunning("op01")).thenReturn(0L);
        when(taskRepo.countConversationRunning("conv-1")).thenReturn(0L);
        when(taskRepo.promoteQueuedToRunning("sess-queued-1")).thenReturn(true);

        // 模拟锁外构建 checkpoint 阶段异常（如找不到 run 或临时故障），应回滚至 queued 而非标为 failed
        when(sessionCmdRepo.lockSession("sess-queued-1")).thenReturn(Optional.empty());

        SubagentTaskDispatcher dispatcher =
                new SubagentTaskDispatcher(
                        supervisorProps,
                        taskRepo,
                        null,
                        sessionCmdRepo,
                        coordinator,
                        journalService,
                        null,
                        null,
                        null,
                        null,
                        runMapper,
                        lockMapper,
                        lifecycleManager,
                        noopTransactions(),
                        publisher);

        int dispatched = dispatcher.tryDispatchPending();

        assertEquals(0, dispatched);
        verify(lockMapper).lockByKey("subagent_dispatch");
        verify(lockMapper).touchOwner(eq("subagent_dispatch"), anyString());
        verify(taskRepo).promoteQueuedToRunning("sess-queued-1");
        verify(taskRepo).revertRunningToQueued("sess-queued-1");
        verify(journalService, never()).fail(any(), anyString());
    }

    @Test
    void coordinatorRequeuesInsteadOfFailingWhenLocalExecutorRejectsPromotedTask() {
        TaskExecutor rejectingExecutor = mock(TaskExecutor.class);
        doThrow(new TaskRejectedException("queue full")).when(rejectingExecutor).execute(any());
        TaskScheduler scheduler = mock(TaskScheduler.class);
        AgentScopeRuntime runtime = mock(AgentScopeRuntime.class);
        RuntimeJournalService journalService = mock(RuntimeJournalService.class);
        PlatformProperties props = new PlatformProperties();
        RunArchiveService archiveService = mock(RunArchiveService.class);
        ApplicationEventPublisher publisher = mock(ApplicationEventPublisher.class);

        RuntimeCheckpoint checkpoint =
                new RuntimeCheckpoint(
                        "sess-1", "run-1", "agent-1", "conv-1", "op01", "hi", null, null, null, null, null);
        when(journalService.claimExecution(checkpoint)).thenReturn(true);

        SessionExecutionCoordinator coordinator =
                new SessionExecutionCoordinator(
                        rejectingExecutor,
                        scheduler,
                        runtime,
                        journalService,
                        props,
                        archiveService,
                        publisher);

        boolean accepted = coordinator.submitCheckpointAsync(checkpoint, true);

        assertFalse(accepted);
        verify(journalService).requeueClaimedExecution(checkpoint);
        verify(journalService, never()).fail(any(), anyString());
        assertFalse(coordinator.isActive("sess-1"));
    }

    @Test
    void coordinatorArchivesOnlySuccessfulCheckpoints() {
        var runtime = mock(AgentScopeRuntime.class);
        var journal = mock(RuntimeJournalService.class);
        var archive = mock(RunArchiveService.class);
        var coordinator = new SessionExecutionCoordinator(
                Runnable::run, mock(TaskScheduler.class), runtime, journal, new PlatformProperties(),
                archive, mock(ApplicationEventPublisher.class));
        var checkpoint = new RuntimeCheckpoint(
                "sess", "run", "agent", "conv", "op", "input", null, null, null, null, null);
        when(journal.claimExecution(checkpoint)).thenReturn(true);
        when(runtime.registeringExecute(eq(checkpoint), any()))
                .thenThrow(new IllegalStateException("failed"))
                .thenReturn(new RuntimeResult(RecordStatus.SUCCEEDED, null, null, null, "done", null, null, List.of()));

        coordinator.submitCheckpointAsync(checkpoint);
        verify(journal).fail(checkpoint, "failed");
        verify(archive, never()).archiveSync(any(), any(), any(), any());
        coordinator.submitCheckpointAsync(checkpoint);
        verify(archive).archiveSync("sess", "run", "op", "conv");
    }

    @Test
    void heartbeatFailureTriggersLocalAgentInterrupt() {
        TaskExecutor directExecutor = Runnable::run;
        TaskScheduler scheduler = mock(TaskScheduler.class);
        AgentScopeRuntime runtime = mock(AgentScopeRuntime.class);
        RuntimeJournalService journalService = mock(RuntimeJournalService.class);
        PlatformProperties props = new PlatformProperties();
        RunArchiveService archiveService = mock(RunArchiveService.class);
        ApplicationEventPublisher publisher = mock(ApplicationEventPublisher.class);
        HarnessAgent mockAgent = mock(HarnessAgent.class);

        RuntimeCheckpoint checkpoint =
                new RuntimeCheckpoint(
                        "sess-hb", "run-hb", "agent-1", "conv-1", "op01", "hi", null, null, null, null, null);
        when(journalService.claimExecution(checkpoint)).thenReturn(true);
        when(journalService.heartbeat(checkpoint)).thenReturn(false);

        AtomicReference<Runnable> capturedHeartbeat = new AtomicReference<>();
        ScheduledFuture<?> mockFuture = mock(ScheduledFuture.class);
        doAnswer(
                        inv -> {
                            capturedHeartbeat.set(inv.getArgument(0));
                            return mockFuture;
                        })
                .when(scheduler)
                .scheduleAtFixedRate(any(Runnable.class), any(Duration.class));

        when(runtime.registeringExecute(eq(checkpoint), any()))
                .thenAnswer(
                        inv -> {
                            java.util.function.Consumer<HarnessAgent> onReady = inv.getArgument(1);
                            onReady.accept(mockAgent);
                            // 在 agent 活跃执行期间触发一次心跳，模拟另一副本已停止该会话
                            assertNotNull(capturedHeartbeat.get());
                            capturedHeartbeat.get().run();
                            return new RuntimeResult(
                                    RecordStatus.STOPPED, null, null, null, "stage1", null, null, List.of());
                        });

        SessionExecutionCoordinator coordinator =
                new SessionExecutionCoordinator(
                        directExecutor,
                        scheduler,
                        runtime,
                        journalService,
                        props,
                        archiveService,
                        publisher);

        coordinator.submitCheckpointAsync(checkpoint);

        verify(mockAgent).interrupt("platform", "sess-hb");
        verify(archiveService, never()).archiveSync("sess-hb", "run-hb", "op01", "conv-1");
    }

    @Test
    void crossReplicaStopKillsRemoteSandboxInDispatcherAndCommandService() {
        // 1. SubagentTaskDispatcher.cancelSubagentTask
        SupervisorTaskRepository taskRepo = mock(SupervisorTaskRepository.class);
        SessionExecutionCoordinator coordinator = mock(SessionExecutionCoordinator.class);
        RuntimeJournalService journalService = mock(RuntimeJournalService.class);
        OpenSandboxLifecycleManager lifecycleManager = mock(OpenSandboxLifecycleManager.class);
        ApplicationEventPublisher publisher = mock(ApplicationEventPublisher.class);

        JngAgentSessionEntity running = new JngAgentSessionEntity();
        running.setId("sess-cross-1");
        running.setStatus(RecordStatus.RUNNING);
        when(taskRepo.findOwnedSession("sess-cross-1", "conv-1", "op01"))
                .thenReturn(Optional.of(running));
        when(coordinator.stop("sess-cross-1")).thenReturn(false);
        when(journalService.stopSession("sess-cross-1")).thenReturn("sbx-remote-001");
        when(lifecycleManager.killSandboxQuietly("sbx-remote-001")).thenReturn(true);

        SubagentTaskDispatcher dispatcher =
                new SubagentTaskDispatcher(
                        new SupervisorProperties(),
                        taskRepo,
                        null,
                        null,
                        coordinator,
                        journalService,
                        null,
                        null,
                        null,
                        null,
                        mock(JngAgentRunMapper.class),
                        mock(JngRuntimeLockMapper.class),
                        lifecycleManager,
                        noopTransactions(),
                        publisher);

        SubagentTaskDispatcher.CancelResult result =
                dispatcher.cancelSubagentTask("sess-cross-1", "conv-1", "op01", "user cancel");

        assertTrue(result.cancelled());
        verify(lifecycleManager).killSandboxQuietly("sbx-remote-001");

        // 2. RuntimeCommandService.stopSession
        SessionCommandRepository sessionCmdRepo = mock(SessionCommandRepository.class);
        SessionQueryRepository sessionQueryRepo = mock(SessionQueryRepository.class);
        LockedSession locked =
                new LockedSession(
                        "sess-cross-2",
                        "agent-1",
                        RecordStatus.RUNNING,
                        "s1",
                        "input",
                        null,
                        null,
                        null,
                        null,
                        "op01",
                        "conv-2");
        when(sessionCmdRepo.lockSession("sess-cross-2")).thenReturn(Optional.of(locked));
        when(journalService.stopSession("sess-cross-2")).thenReturn("sbx-remote-002");
        when(sessionQueryRepo.findById("sess-cross-2"))
                .thenReturn(Optional.of(mock(AgentSessionView.class)));

        RuntimeCommandService cmdService =
                new RuntimeCommandService(
                        null,
                        null,
                        sessionCmdRepo,
                        sessionQueryRepo,
                        null,
                        journalService,
                        null,
                        null,
                        coordinator,
                        null,
                        null,
                        new ObjectMapper(),
                        null,
                        null,
                        lifecycleManager);

        cmdService.stopSession("sess-cross-2");

        verify(lifecycleManager).killSandboxQuietly("sbx-remote-002");
    }

    @Test
    void recoveryServiceKillsOrphanSandboxesUnderLockAndPublishesSlotEvent() {
        JngAgentSessionMapper sessionMapper = mock(JngAgentSessionMapper.class);
        JngAgentRunMapper runMapper = mock(JngAgentRunMapper.class);
        JngRuntimeLockMapper lockMapper = mock(JngRuntimeLockMapper.class);
        OpenSandboxLifecycleManager lifecycleManager = mock(OpenSandboxLifecycleManager.class);
        PlatformProperties props = new PlatformProperties();
        ApplicationEventPublisher publisher = mock(ApplicationEventPublisher.class);

        when(lockMapper.lockByKey("expired_recovery")).thenReturn(null).thenReturn("expired_recovery");
        ExpiredSessionProjection expired = new ExpiredSessionProjection();
        expired.setId("sess-zombie-1");
        expired.setSandboxId("sbx-orphan-99");
        when(sessionMapper.findExpiredRunningSessions(300)).thenReturn(List.of(expired));
        when(sessionMapper.failExpiredSessions(300)).thenReturn(1);
        when(runMapper.failExpiredRuns(eq(300), anyString())).thenReturn(1);
        when(lifecycleManager.killSandboxQuietly("sbx-orphan-99")).thenReturn(true);

        RuntimeRecoveryService recoveryService =
                new RuntimeRecoveryService(
                        sessionMapper,
                        runMapper,
                        lockMapper,
                        lifecycleManager,
                        props,
                        noopTransactions(),
                        publisher,
                        mock(AsyncServiceJobService.class));

        int count = recoveryService.recoverExpiredExecutions();

        assertEquals(1, count);
        verify(lockMapper).ensureLockRow(eq("expired_recovery"), anyString());
        verify(sessionMapper).failExpiredSessions(300);
        verify(lifecycleManager).killSandboxQuietly("sbx-orphan-99");
        ArgumentCaptor<SubagentSlotReleasedEvent> eventCaptor =
                ArgumentCaptor.forClass(SubagentSlotReleasedEvent.class);
        verify(publisher).publishEvent(eventCaptor.capture());
        assertEquals(RecordStatus.FAILED, eventCaptor.getValue().terminalOrPausedStatus());
    }

    @Test
    void archiveServiceSkipsDuplicateArchiveWhenDbAlreadyHasAnalysisArtifact() throws Exception {
        JngAgentSessionMapper sessionMapper = mock(JngAgentSessionMapper.class);
        NasTextWriter nasTextWriter = mock(NasTextWriter.class);
        SupervisorTaskRepository taskRepo = mock(SupervisorTaskRepository.class);
        when(taskRepo.hasArchivedArtifact("sess-dup", "ANALYSIS")).thenReturn(true);

        RunArchiveService service =
                new RunArchiveService(
                        sessionMapper,
                        null,
                        null,
                        null,
                        null,
                        null,
                        null,
                        nasTextWriter,
                        new ObjectMapper(),
                        null,
                        null,
                        null,
                        taskRepo,
                        noopTransactions(),
                        null);

        service.archiveSync("sess-dup", "op01", "conv-1");

        verify(sessionMapper, never()).findSummaryById(anyString(), any());
        verify(nasTextWriter, never()).writeAtomic(any(), anyString());
    }

    @Test
    void archiveRechecksSameRunUnderSessionLockWhenAnotherReplicaWins() throws Exception {
        JngAgentSessionMapper sessions = mock(JngAgentSessionMapper.class);
        SupervisorTaskRepository tasks = mock(SupervisorTaskRepository.class);
        NasTextWriter writer = mock(NasTextWriter.class);
        AgentSessionSummaryProjection summary = new AgentSessionSummaryProjection();
        summary.setTitle("恒大事件");
        summary.setStatus(RecordStatus.SUCCEEDED);
        when(sessions.findSummaryById("sess-1", null)).thenReturn(List.of(summary));
        when(tasks.hasArchivedArtifactForRun("sess-1", "run-2", "ANALYSIS"))
                .thenReturn(false, true);
        RunArchiveService service = new RunArchiveService(
                sessions, mock(JngAgentStageResultMapper.class), mock(JngAgentRunEventMapper.class),
                mock(JngFileAssetMapper.class),
                null, null, null, writer, new ObjectMapper(), mock(TitleGenerateService.class),
                null, null, tasks, noopTransactions(), null);
        ReflectionTestUtils.setField(service, "workspaceRoot", "workspaces");
        ReflectionTestUtils.setField(service, "archiveRoot", "archives");

        service.archiveSync("sess-1", "run-2", "op01", "conv-1");

        var order = inOrder(tasks, sessions);
        order.verify(tasks).hasArchivedArtifactForRun("sess-1", "run-2", "ANALYSIS");
        order.verify(sessions).lockSessionId("sess-1");
        order.verify(tasks).hasArchivedArtifactForRun("sess-1", "run-2", "ANALYSIS");
        verify(writer, never()).writeAtomic(any(), anyString());
        verify(tasks, never()).insertArtifact(any());
    }

    @Test
    void openSandboxStateJsonRoundTripIgnoresLifecycleCallbacks() {
        OpenSandboxClient client = new OpenSandboxClient();
        OpenSandboxClientOptions options = new OpenSandboxClientOptions();
        options.setDomain("http://127.0.0.1:8099");
        options.setImage("opensandbox/code-interpreter:v1.0.2");
        options.setApiKey("secret-must-not-serialize");
        options.setOnSandboxCreated(id -> {});
        options.setOnSandboxDestroyed(id -> {});

        Sandbox sandbox = client.create(new WorkspaceSpec(), null, options);
        OpenSandboxState state = (OpenSandboxState) sandbox.getState();

        String json = client.serializeState(state);
        assertFalse(json.contains("onSandboxCreated"));
        assertFalse(json.contains("onSandboxDestroyed"));
        assertFalse(json.contains("secret-must-not-serialize"));

        SandboxState restored = client.deserializeState(json);
        OpenSandboxState restoredOpen = (OpenSandboxState) restored;
        assertEquals("http://127.0.0.1:8099", restoredOpen.getDomain());
    }
}
