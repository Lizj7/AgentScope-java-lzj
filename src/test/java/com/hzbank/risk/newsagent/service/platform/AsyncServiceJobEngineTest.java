package com.hzbank.risk.newsagent.service.platform;

import com.baomidou.mybatisplus.core.MybatisConfiguration;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.hzbank.risk.newsagent.entity.platform.JngAgentRunEventEntity;
import com.baomidou.mybatisplus.core.MybatisSqlSessionFactoryBuilder;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.hzbank.risk.newsagent.common.platform.constant.RecordStatus;
import com.hzbank.risk.newsagent.config.platform.PlatformProperties;
import com.hzbank.risk.newsagent.config.platform.SupervisorProperties;
import com.hzbank.risk.newsagent.dto.platform.SessionViews.AgentSessionView;
import com.hzbank.risk.newsagent.entity.platform.JngAgentRunEntity;
import com.hzbank.risk.newsagent.entity.platform.JngAgentSessionEntity;
import com.hzbank.risk.newsagent.entity.platform.JngAsyncServiceJobEntity;
import com.hzbank.risk.newsagent.entity.platform.JngTaskArtifactEntity;
import com.hzbank.risk.newsagent.mapper.platform.JngAgentRunEventMapper;
import com.hzbank.risk.newsagent.mapper.platform.JngAgentRunMapper;
import com.hzbank.risk.newsagent.mapper.platform.JngAgentSessionMapper;
import com.hzbank.risk.newsagent.mapper.platform.JngAsyncServiceJobMapper;
import com.hzbank.risk.newsagent.mapper.platform.JngChatMessageMapper;
import com.hzbank.risk.newsagent.mapper.platform.JngHumanInteractionMapper;
import com.hzbank.risk.newsagent.mapper.platform.JngRuntimeLockMapper;
import com.hzbank.risk.newsagent.mapper.platform.JngTaskArtifactMapper;
import com.hzbank.risk.newsagent.mapper.platform.PmgAgentMapper;
import com.hzbank.risk.newsagent.mapper.platform.support.JsonColumnMapper;
import com.hzbank.risk.newsagent.repository.platform.AsyncServiceJobRepository;
import com.hzbank.risk.newsagent.repository.platform.ChatRepository;
import com.hzbank.risk.newsagent.repository.platform.CutoverReadinessRepository;
import com.hzbank.risk.newsagent.repository.platform.SessionCommandRepository;
import com.hzbank.risk.newsagent.repository.platform.SessionQueryRepository;
import com.hzbank.risk.newsagent.repository.platform.SupervisorTaskRepository;
import com.hzbank.risk.newsagent.runtime.RuntimeModels.PendingAsyncJob;
import com.hzbank.risk.newsagent.runtime.RuntimeModels.RuntimeCheckpoint;
import com.hzbank.risk.newsagent.runtime.RuntimeModels.RuntimeResult;
import com.hzbank.risk.newsagent.runtime.RuntimeRecoveryService;
import com.hzbank.risk.newsagent.runtime.RuntimeStateCodec;
import com.hzbank.risk.newsagent.runtime.SessionExecutionCoordinator;
import com.hzbank.risk.newsagent.runtime.SkillPackageMaterializer;
import com.hzbank.risk.newsagent.runtime.async.AsyncJobContext;
import com.hzbank.risk.newsagent.runtime.async.AsyncJobOutcome;
import com.hzbank.risk.newsagent.runtime.async.AsyncServiceJobHandler;
import com.hzbank.risk.newsagent.runtime.async.AsyncServiceJobRegistry;
import com.hzbank.risk.newsagent.service.sandbox.opensandbox.OpenSandboxLifecycleManager;
import org.apache.ibatis.builder.xml.XMLMapperBuilder;
import org.apache.ibatis.mapping.Environment;
import org.apache.ibatis.session.SqlSession;
import org.apache.ibatis.transaction.jdbc.JdbcTransactionFactory;
import org.h2.jdbcx.JdbcDataSource;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.scheduling.TaskScheduler;
import org.springframework.scheduling.concurrent.ThreadPoolTaskExecutor;
import org.springframework.transaction.support.SimpleTransactionStatus;
import org.springframework.transaction.support.TransactionCallback;
import org.springframework.transaction.support.TransactionTemplate;

import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.spy;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/** 运行实际 XML、Wrapper 和状态转换。每个用例有独立的内存数据库。 */
public class AsyncServiceJobEngineTest {
    private static final LocalDateTime FIRST_START = LocalDateTime.of(2026, 1, 1, 10, 0);
    private final ObjectMapper mapper = new ObjectMapper();
    private final PlatformProperties properties = new PlatformProperties();
    private final ApplicationEventPublisher publisher = mock(ApplicationEventPublisher.class);
    private final AsyncServiceJobHandler handler = mock(AsyncServiceJobHandler.class);
    private final SessionExecutionCoordinator coordinator = mock(SessionExecutionCoordinator.class);
    private final TransactionTemplate transactions = mock(TransactionTemplate.class);
    private final TaskScheduler scheduler = mock(TaskScheduler.class);
    private final ThreadPoolTaskExecutor pool = mock(ThreadPoolTaskExecutor.class);
    private final RuntimeStateCodec codec = new RuntimeStateCodec(mapper);
    private final RuntimeCheckpoint checkpoint = new RuntimeCheckpoint("s", "r", "a", "c", "op", "go",
            codec.emptyEnvelope(), mapper.createObjectNode(), mapper.createObjectNode().put("stage", "last"),
            mapper.createArrayNode(), null);
    private SqlSession sql;
    private JngAgentSessionMapper sessions;
    private JngAgentRunMapper runs;
    private JngAsyncServiceJobMapper jobMapper;
    private JngAgentRunEventMapper events;
    private JngRuntimeLockMapper locks;
    private AsyncServiceJobRepository jobs;
    private SupervisorTaskRepository tasks;
    private AsyncServiceJobService service;
    private AsyncServiceJobDispatcher dispatcher;
    private RuntimeJournalService journal;
    private RuntimeCommandService commands;
    private SubagentTaskDispatcher subagents;
    private SessionQueryRepository queries;

    @BeforeEach
    void setup() throws Exception {
        var source = new JdbcDataSource();
        source.setURL("jdbc:h2:mem:" + UUID.randomUUID() + ";MODE=MySQL;DATABASE_TO_LOWER=TRUE");
        var config = new MybatisConfiguration();
        config.setEnvironment(new Environment("test", new JdbcTransactionFactory(), source));
        config.setMapUnderscoreToCamelCase(true);
        config.addMapper(JngChatMessageMapper.class);
        for (var type : List.of(JngTaskArtifactMapper.class, JngAgentSessionMapper.class, JngAgentRunMapper.class, JngAgentRunEventMapper.class,
                JngHumanInteractionMapper.class, JngAsyncServiceJobMapper.class, JngRuntimeLockMapper.class)) {
            String path = "mapper/platform/" + type.getSimpleName() + ".xml";
            try (var xml = getClass().getClassLoader().getResourceAsStream(path)) {
                new XMLMapperBuilder(xml, config, path, config.getSqlFragments()).parse();
            }
        }
        sql = new MybatisSqlSessionFactoryBuilder().build(config).openSession();
        String schema = Files.readString(Path.of("scripts/sql/tidb_schema.sql"));
        try (var statement = sql.getConnection().createStatement()) {
            for (String name : List.of("jng_agent_session", "jng_agent_run", "jng_agent_run_event",
                    "jng_human_interaction", "jng_async_service_job", "jng_runtime_lock",
                    "jng_chat_message", "jng_task_artifact")) {
                int start = schema.indexOf("CREATE TABLE IF NOT EXISTS `" + name + "`");
                // H2 的 JSON 列会把字符串再次编码。使用文本模拟 TiDB 驱动的 JSON 字符串读写。
                String ddl = schema.substring(start, schema.indexOf(" ENGINE=", start))
                        .replace(" json ", " varchar ").replace("int(11)", "int")
                        .replace("KEY `", "KEY `" + name + "_");
                statement.execute(ddl);
            }
            statement.execute("INSERT INTO jng_runtime_lock(lock_key) VALUES "
                    + "('async_job_dispatch'),('async_job_recovery'),('subagent_dispatch'),('expired_recovery')");
        }
        sessions = sql.getMapper(JngAgentSessionMapper.class);
        runs = sql.getMapper(JngAgentRunMapper.class);
        jobMapper = sql.getMapper(JngAsyncServiceJobMapper.class);
        events = sql.getMapper(JngAgentRunEventMapper.class);
        locks = sql.getMapper(JngRuntimeLockMapper.class);
        var interactions = sql.getMapper(JngHumanInteractionMapper.class);
        var json = new JsonColumnMapper(mapper);
        jobs = new AsyncServiceJobRepository(jobMapper, locks);
        tasks = new SupervisorTaskRepository(sessions, sql.getMapper(JngChatMessageMapper.class),
                null, sql.getMapper(JngTaskArtifactMapper.class));
        var sessionCommands = new SessionCommandRepository(sessions, interactions, null, null, events, runs, json);
        service = new AsyncServiceJobService(jobs, sessions, runs, events, sessionCommands,
                mapper, properties, publisher);
        journal = new RuntimeJournalService(runs, sessions, null, events, interactions, json, sessionCommands, service);
        queries = new SessionQueryRepository(sessions, events, null, interactions, runs, null, json, null, jobMapper);
        var viewRepository = mock(SessionQueryRepository.class);
        when(viewRepository.findById("s")).thenReturn(java.util.Optional.of(mock(AgentSessionView.class)));
        commands = new RuntimeCommandService(null, null, sessionCommands, viewRepository, null, journal, null,
                codec, coordinator, null, null, mapper, null, null, mock(OpenSandboxLifecycleManager.class));
        when(transactions.execute(any())).thenAnswer(inv ->
                inv.<TransactionCallback<?>>getArgument(0).doInTransaction(new SimpleTransactionStatus()));
        subagents = new SubagentTaskDispatcher(new SupervisorProperties(), tasks, null, sessionCommands, coordinator,
                journal, null, null, null, null, runs, locks, mock(OpenSandboxLifecycleManager.class),
                transactions, publisher);
        var materializer = mock(SkillPackageMaterializer.class);
        when(materializer.resolveTaskWorkDir("c", "s", "op")).thenReturn(Path.of("work"));
        when(pool.getMaxPoolSize()).thenReturn(1);
        doAnswer(inv -> {
            inv.<Runnable>getArgument(0).run();
            return null;
        }).when(pool).execute(any());
        when(handler.toolName()).thenReturn("LongLookup");
        dispatcher = new AsyncServiceJobDispatcher(pool, scheduler, service, jobs, sessions, materializer, properties,
                new AsyncServiceJobRegistry(List.of(handler), List.of()), mapper, subagents, publisher);
        var session = new JngAgentSessionEntity();
        session.setId("s");
        session.setAgentId("a");
        session.setTitle("task");
        session.setInputText("go");
        session.setStatus(RecordStatus.QUEUED);
        session.setCreatedAt(FIRST_START.minusMinutes(1));
        session.setOperNo("op");
        session.setConversationId("c");
        session.setBindingSnapshotJson("[]");
        session.setWorkflowSpecJson("{}");
        sessions.insert(session);
        assertEquals(1, sessions.promoteQueuedToRunning("s", FIRST_START));
        var run = new JngAgentRunEntity();
        run.setId("r");
        run.setAgentId("a");
        run.setSessionId("s");
        run.setStatus(RecordStatus.RUNNING);
        run.setInputText("go");
        run.setModelName("model");
        run.setRunType("workflow");
        run.setCreatedAt(FIRST_START);
        run.setStartedAt(FIRST_START);
        runs.insert(run);
        sql.commit();
        journal.finish(checkpoint, new RuntimeResult(RecordStatus.WAITING_ASYNC_JOB, null, checkpoint.agentState(),
                checkpoint.workflowState(), "last", null, null, List.of(),
                new PendingAsyncJob("reply", "call", "LongLookup", mapper.createObjectNode().put("n", 1))));
        sql.commit();
    }

    @Test
    void workspaceOnlyPublishesSuccessfulRunsAndSupervisorDocuments() {
        var report = new JngTaskArtifactEntity();
        report.setId("art-report");
        report.setConversationId("c");
        report.setTaskSessionId("s");
        report.setRunId("r");
        report.setArtifactType("REPORT_PDF");
        report.setFileName("report.pdf");
        report.setArchiveRelPath("report.pdf");
        tasks.insertArtifact(report);
        var doc = new JngTaskArtifactEntity();
        doc.setId("art-doc");
        doc.setConversationId("c");
        doc.setTaskSessionId("supervisor");
        doc.setArtifactType("SUPERVISOR_DOC");
        doc.setFileName("summary.md");
        doc.setArchiveRelPath("summary.md");
        tasks.insertArtifact(doc);

        // 挂起、停止和失败时，旧索引不能通过列表或产物 ID 访问。
        var session = sessions.selectById("s");
        for (String status : List.of(RecordStatus.WAITING_ASYNC_JOB, RecordStatus.STOPPED, RecordStatus.FAILED)) {
            session.setStatus(status);
            sessions.updateById(session);
            assertEquals(List.of("art-doc"), tasks.listArtifactsByConversation("c").stream()
                    .map(JngTaskArtifactEntity::getId).toList());
            assertTrue(tasks.listArtifactsByTask("s").isEmpty());
            assertTrue(tasks.findOwnedArtifact("art-report", "c", "op").isEmpty());
        }
        session.setStatus(RecordStatus.SUCCEEDED);
        sessions.updateById(session);
        var run = runs.selectById("r");
        run.setStatus(RecordStatus.FAILED);
        runs.updateById(run);
        assertTrue(tasks.listArtifactsByTask("s").isEmpty());
        run.setStatus(RecordStatus.SUCCEEDED);
        runs.updateById(run);
        assertEquals(2, tasks.listArtifactsByConversation("c").size());
        assertEquals("report.pdf", tasks.listArtifactsByTask("s").get(0).getFileName());
        assertTrue(tasks.findOwnedArtifact("art-report", "c", "op").isPresent());
        assertTrue(tasks.findOwnedArtifact("art-report", "other", "op").isEmpty());
    }

    @AfterEach
    void close() {
        if (sql != null) {
            sql.close();
        }
    }

    private JngAsyncServiceJobEntity job() {
        return jobMapper.selectOne(null);
    }

    private AsyncJobOutcome outcome() {
        return new AsyncJobOutcome(mapper.createObjectNode().put("value", 42), "result.json", "a".repeat(64));
    }

    private List<String> eventTypes() {
        return events.selectList(new LambdaQueryWrapper<JngAgentRunEventEntity>()
                .orderByAsc(JngAgentRunEventEntity::getSequenceNo))
                .stream().map(JngAgentRunEventEntity::getEventType).toList();
    }

    @Test
    void checkpointAndActiveCountsAreSeparateFromRunningQuotas() {
        var job = job();
        assertTrue(job.getId().matches("ajob-[0-9]{8}-[a-f0-9]{12}"));
        assertEquals("queued", job.getStatus());
        assertEquals(checkpoint.agentState().toString(), job.getCheckpointStateJson());
        assertEquals(checkpoint.workflowState().toString(), job.getCheckpointWorkflowStateJson());
        assertEquals("last", job.getCheckpointCurrentStage());
        assertEquals(RecordStatus.WAITING_ASYNC_JOB, sessions.selectById("s").getStatus());
        assertEquals(List.of("ASYNC_SERVICE_DISPATCHED"), eventTypes());
        assertEquals(1, tasks.countActiveTasksByConversationIds(List.of("c")).get("c").waitingAsyncJob());
        assertEquals(0, tasks.countGlobalRunning());
        assertEquals(0, tasks.countOperatorRunning("op"));
        assertEquals(0, tasks.countConversationRunning("c"));
    }

    @Test
    void executesOnceReportsProgressAndResumesThroughActualPriorityQueue() throws Exception {
        when(handler.execute(any(), any())).thenAnswer(inv -> {
            var ctx = inv.<AsyncJobContext>getArgument(0);
            assertEquals("r", ctx.runId());
            assertEquals("s", ctx.sessionId());
            assertEquals(Path.of("work"), ctx.taskWorkDir());
            assertEquals(1, inv.<com.fasterxml.jackson.databind.JsonNode>getArgument(1).get("n").asInt());
            ctx.reportProgress("step", 2, 3, "processing");
            var view = mapper.valueToTree(queries.activeJobs(List.of("s")).get("s"));
            assertEquals(ctx.jobId(), view.get("job_id").asText());
            assertEquals(2, view.at("/progress_json/completed").asInt());
            assertEquals("running", view.get("status").asText());
            assertNull(service.claim());
            return outcome();
        });
        dispatcher.dispatch();
        assertEquals(List.of("ASYNC_SERVICE_DISPATCHED", "ASYNC_SERVICE_PROGRESS", "ASYNC_SERVICE_COMPLETED"),
                eventTypes());
        assertEquals("completed", job().getStatus());
        assertEquals(10, sessions.selectById("s").getPriority());
        assertEquals("queued", sessions.selectById("s").getStatus());
        verify(publisher).publishEvent(new AsyncServiceJobService.ResumeQueued("s"));
        var resumed = promote();
        assertTrue(resumed.externalResult().fromAsyncJob());
        assertEquals("call", resumed.externalResult().toolCallId());
        assertEquals("reply", resumed.externalResult().replyId());
        assertEquals("result.json", resumed.externalResult().response().get("result_file_ref").asText());
        assertEquals(42, resumed.externalResult().response().at("/summary_json/value").asInt());
        verify(handler).execute(any(), any());
    }

    private RuntimeCheckpoint promote() {
        when(coordinator.submitCheckpointAsync(any(), eq(true))).thenReturn(true);
        assertEquals(1, subagents.tryDispatchPending());
        var captor = ArgumentCaptor.forClass(RuntimeCheckpoint.class);
        verify(coordinator, org.mockito.Mockito.atLeastOnce()).submitCheckpointAsync(captor.capture(), eq(true));
        var resume = captor.getValue();
        assertEquals(job().getResumeRunId(), resume.runId());
        assertEquals("async_job_resume", runs.selectById(resume.runId()).getRunType());
        assertTrue(journal.claimExecution(resume));
        return resume;
    }

    @Test
    void asyncResumeKeepsInitialStartAndStampsTheNewRunAtClaim() {
        assertEquals(FIRST_START, sessions.selectById("s").getStartedAt());
        service.complete(service.claim(), outcome());
        assertNull(runs.selectById(job().getResumeRunId()).getStartedAt());
        var resume = promote();
        assertEquals(FIRST_START, sessions.selectById("s").getStartedAt());
        assertFalse(tasks.promoteQueuedToRunning("s"));
        assertNotNull(runs.selectById(resume.runId()).getStartedAt());
        assertFalse(journal.claimExecution(resume));
    }

    @Test
    void firstDispatchRollbackClearsStartBeforeAndAfterClaim() {
        var session = sessions.selectById("s");
        session.setId("fresh");
        session.setSandboxId("box");
        session.setStatus(RecordStatus.RUNNING);
        sessions.insert(session);
        assertTrue(tasks.revertRunningToQueued("fresh"));
        assertFalse(tasks.revertRunningToQueued("fresh"));
        assertNull(sessions.selectById("fresh").getStartedAt());
        assertEquals("box", sessions.selectById("fresh").getSandboxId());

        assertTrue(tasks.promoteQueuedToRunning("fresh"));
        assertNotNull(sessions.selectById("fresh").getStartedAt());
        var run = runs.selectById("r");
        run.setId("first");
        run.setSessionId("fresh");
        run.setStatus(RecordStatus.QUEUED);
        run.setFinishedAt(null);
        runs.insert(run);
        assertEquals(1, runs.claimExecution("first", "fresh"));
        assertEquals(FIRST_START, runs.selectById("first").getStartedAt());
        journal.requeueClaimedExecution(new RuntimeCheckpoint("fresh", "first", "a", "c", "op", "go",
                null, null, null, null, null));
        assertEquals("queued", runs.selectById("first").getStatus());
        assertNull(sessions.selectById("fresh").getStartedAt());
        assertNull(sessions.selectById("fresh").getSandboxId());
    }

    @Test
    void resumeRollbackKeepsInitialStartBeforeAndAfterClaim() {
        service.complete(service.claim(), outcome());
        assertTrue(tasks.promoteQueuedToRunning("s"));
        assertTrue(tasks.revertRunningToQueued("s"));
        assertEquals(FIRST_START, sessions.selectById("s").getStartedAt());
        var resume = promote();
        journal.requeueClaimedExecution(resume);
        assertEquals("queued", sessions.selectById("s").getStatus());
        assertEquals(FIRST_START, sessions.selectById("s").getStartedAt());
    }

    @Test
    void humanResumeRollbackAlsoRecognizesSuspendedRunWithoutFinishTime() throws Exception {
        try (var statement = sql.getConnection().createStatement()) {
            statement.execute("UPDATE jng_agent_run SET status='waiting_human', finished_at=NULL WHERE id='r'");
            statement.execute("UPDATE jng_agent_session SET status='queued' WHERE id='s'");
        }
        assertTrue(tasks.promoteQueuedToRunning("s"));
        assertTrue(tasks.revertRunningToQueued("s"));
        assertEquals(FIRST_START, sessions.selectById("s").getStartedAt());
    }

    @Test
    void summariesAndBoardRecoverPriorRunsWithoutCountingSingleRunQueueTime() throws Exception {
        try (var statement = sql.getConnection().createStatement()) {
            statement.execute("""
                    UPDATE jng_agent_session SET status='succeeded', started_at='2026-01-01 10:05:00' WHERE id='s';
                    UPDATE jng_agent_run SET finished_at='2026-01-01 10:05:00' WHERE id='r';
                    INSERT INTO jng_agent_session
                        (id,agent_id,title,status,input_text,binding_snapshot_json,oper_no,conversation_id,
                         created_at,started_at)
                    VALUES
                        ('single','a','task','succeeded','go','[]','op','c','2026-01-01 09:00:00',
                         '2026-01-01 10:05:00'),
                        ('missing','a','task','queued','go','[]','op',NULL,'2026-01-01 09:00:00',NULL),
                        ('queued','a','task','queued','go','[]','op','c','2026-01-01 09:01:00',NULL);
                    INSERT INTO jng_chat_message
                        (id,conversation_id,sequence_no,role,content,request_id,task_session_id,model_name,status)
                    VALUES ('msg','c',1,'user','go','req','missing','model','succeeded');
                    INSERT INTO jng_agent_run
                        (id,session_id,agent_id,run_type,status,input_text,model_name,created_at,started_at,finished_at)
                    VALUES
                        ('r2','s','a','async_job_resume','succeeded','go','model',
                         '2026-01-01 10:05:00',NULL,'2026-01-01 10:05:20'),
                        ('only','single','a','workflow','succeeded','go','model',
                         '2026-01-01 09:00:00','2026-01-01 09:00:00','2026-01-01 10:05:20'),
                        ('old','missing','a','workflow','waiting_human','go','model',
                         '2026-01-01 09:30:00',NULL,'2026-01-01 10:00:00'),
                        ('later','missing','a','resume','waiting_async_job','go','model',
                         '2026-01-01 10:01:00','2026-01-01 10:02:00','2026-01-01 10:03:00')
                    """);
        }
        Map<String, LocalDateTime> expected = new HashMap<>();
        expected.put("s", FIRST_START);
        expected.put("single", FIRST_START.plusMinutes(5));
        expected.put("missing", FIRST_START.minusMinutes(30));
        expected.put("queued", null);
        expected.forEach((id, start) ->
                assertEquals(start, sessions.findSummaryById(id, "op").get(0).getStartedAt()));
        var recent = sessions.findRecentSummaries("op");
        assertEquals(expected.size(), recent.size());
        recent.forEach(row -> assertEquals(expected.get(row.getId()), row.getStartedAt()));
        assertTrue(sessions.findSummaryById("s", "other").isEmpty());

        var repository = spy(tasks);
        var supervisor = new SupervisorChatService(properties, new SupervisorProperties(), mock(ChatRepository.class),
                null, null, null, null, null, subagents, repository, queries, null, null, null,
                mock(PmgAgentMapper.class), mapper, transactions, null);
        var board = supervisor.getConversationTaskBoard("c", "op");
        assertEquals(expected.size(), board.tasks().size());
        var format = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");
        board.tasks().forEach(task -> {
            var start = expected.get(task.sessionId());
            assertEquals(start == null ? null : format.format(start), task.startedAtStr());
        });
        verify(repository).sessionStarts(any());
        verify(repository).queuePositions();
    }

    @Test
    void skipsOrphansAndJobsOfStoppedSessionsBeforeLimitingCandidates() {
        var stopped = sessions.selectById("s");
        stopped.setId("stopped");
        stopped.setStatus(RecordStatus.STOPPED);
        sessions.insert(stopped);
        var valid = job();
        for (String id : List.of("missing", "stopped")) {
            var stale = new JngAsyncServiceJobEntity();
            stale.setId(id);
            stale.setSessionId(id);
            stale.setRunId("old");
            stale.setReplyId("old");
            stale.setToolName("LongLookup");
            stale.setToolCallId("old-" + id);
            stale.setRequestJson("{}");
            stale.setStatus(RecordStatus.QUEUED);
            stale.setCreatedAt(valid.getCreatedAt().minusDays(1));
            jobMapper.insert(stale);
        }
        assertEquals(valid.getId(), service.claim().getId());
        assertNull(service.claim());
        assertEquals("queued", jobMapper.selectById("missing").getStatus());
        assertEquals("queued", jobMapper.selectById("stopped").getStatus());
    }

    // H2 兼容函数只用于执行切流查询的 MySQL JSON 表达式。
    public static String extractRuntime(String json, String path) throws Exception {
        assertEquals("$.runtime", path);
        return new ObjectMapper().readTree(json).path("runtime").toString();
    }

    public static String unquote(String value) throws Exception {
        return new ObjectMapper().readTree(value).asText();
    }

    @Test
    void cutoverListsWaitingJobWithoutCountingItAsRunningOrHuman() throws Exception {
        String owner = AsyncServiceJobEngineTest.class.getName();
        try (var statement = sql.getConnection().createStatement()) {
            statement.execute("CREATE ALIAS JSON_EXTRACT FOR '" + owner + ".extractRuntime'");
            statement.execute("CREATE ALIAS JSON_UNQUOTE FOR '" + owner + ".unquote'");
        }
        var cutover = new CutoverService(properties, new CutoverReadinessRepository(sessions));
        var readiness = cutover.readiness();
        assertEquals(1, readiness.incompleteSessions().size());
        var item = readiness.incompleteSessions().get(0);
        assertEquals("s", item.sessionId());
        assertEquals("agentscope-java", item.runtime());
        assertEquals(RecordStatus.WAITING_ASYNC_JOB, item.status());
        assertEquals(0, readiness.javaWaitingHuman());
        assertEquals(0, readiness.javaRunning());
        commands.stopSession("s");
        assertTrue(cutover.readiness().incompleteSessions().isEmpty());
    }

    @Test
    void concurrentScanReturnsImmediatelyAndExceptionReleasesGuard() throws Exception {
        var claimStarted = new CountDownLatch(1);
        var releaseClaim = new CountDownLatch(1);
        var blocking = mock(AsyncServiceJobService.class);
        when(blocking.claim()).thenAnswer(inv -> {
            claimStarted.countDown();
            assertTrue(releaseClaim.await(10, TimeUnit.SECONDS));
            throw new IllegalStateException("claim failed");
        }).thenReturn(null);
        var local = new AsyncServiceJobDispatcher(pool, scheduler, blocking, jobs, sessions, null,
                properties, null, mapper, subagents, publisher);
        var callers = Executors.newFixedThreadPool(2);
        try {
            var first = callers.submit(local::dispatch);
            assertTrue(claimStarted.await(5, TimeUnit.SECONDS));
            callers.submit(local::dispatch).get(2, TimeUnit.SECONDS);
            verify(blocking).claim();
            releaseClaim.countDown();
            var failure = org.junit.jupiter.api.Assertions.assertThrows(java.util.concurrent.ExecutionException.class,
                    () -> first.get(5, TimeUnit.SECONDS));
            assertEquals("claim failed", failure.getCause().getMessage());
            local.dispatch();
            verify(blocking, times(2)).claim();
        } finally {
            releaseClaim.countDown();
            callers.shutdownNow();
        }
    }

    @Test
    void clearsHandlerInterruptBeforeFailureTransactionAndBeforePoolReuse() throws Exception {
        var workerService = org.mockito.Mockito.spy(service);
        var materializer = mock(SkillPackageMaterializer.class);
        var local = new AsyncServiceJobDispatcher(pool, scheduler, workerService, jobs, sessions, materializer,
                properties, new AsyncServiceJobRegistry(List.of(handler), List.of()), mapper, subagents, publisher);
        when(handler.execute(any(), any())).thenAnswer(inv -> {
            Thread.currentThread().interrupt();
            throw new InterruptedException("interrupted");
        });
        doAnswer(inv -> {
            assertFalse(Thread.currentThread().isInterrupted());
            var result = inv.callRealMethod();
            Thread.currentThread().interrupt();
            return result;
        }).when(workerService).fail(any(), any());
        try {
            local.dispatch();
            assertFalse(Thread.currentThread().isInterrupted());
            assertEquals(RecordStatus.FAILED, job().getStatus());
            verify(workerService).fail(any(), any());
        } finally {
            Thread.interrupted();
        }
    }

    @Test
    void poolRejectionReturnsClaimWithoutFailingSession() throws Exception {
        org.mockito.Mockito.doThrow(new org.springframework.core.task.TaskRejectedException("busy"))
                .when(pool).execute(any());
        dispatcher.dispatch();
        assertEquals("queued", job().getStatus());
        assertNull(job().getOwnerInstance());
        assertNull(job().getLeaseUntil());
        assertEquals(RecordStatus.WAITING_ASYNC_JOB, sessions.selectById("s").getStatus());
        verify(handler, never()).execute(any(), any());
    }

    @Test
    void resultRollbackLeavesDbCheckpointAndAllowsAnotherCompletion() {
        var claimed = service.claim();
        sql.commit();
        service.complete(claimed, outcome());
        sql.rollback();
        assertEquals(RecordStatus.WAITING_ASYNC_JOB, sessions.selectById("s").getStatus());
        assertEquals(1, runs.selectCount(null));
        assertNull(job().getResumeRunId());
        assertEquals("running", job().getStatus());
        service.complete(claimed, outcome());
        service.complete(claimed, outcome());
        assertEquals(2, runs.selectCount(null));
        assertEquals("completed", job().getStatus());
    }

    @Test
    void committedCancellationInterruptsLocalAttemptAndPreventsResume() throws Exception {
        when(handler.execute(any(), any())).thenAnswer(inv -> {
            var ctx = inv.<AsyncJobContext>getArgument(0);
            dispatcher.onCancelled(new AsyncServiceJobService.Cancelled("s"));
            assertTrue(Thread.currentThread().isInterrupted());
            assertTrue(ctx.isCancelled());
            return outcome();
        });
        dispatcher.dispatch();
        assertFalse(Thread.currentThread().isInterrupted());
        verify(handler).execute(any(), any());
        assertNull(job().getResumeRunId());
        verify(publisher, never()).publishEvent(any(AsyncServiceJobService.ResumeQueued.class));
    }

    @Test
    void stopsQueuedJobBeforeClaim() throws Exception {
        commands.stopSession("s");
        dispatcher.dispatch();
        assertEquals("cancelled", job().getStatus());
        assertEquals("stopped", sessions.selectById("s").getStatus());
        verify(handler, never()).execute(any(), any());
    }

    @Test
    void cancelDuringExecutionRejectsLateProgressAndResult() throws Exception {
        when(handler.execute(any(), any())).thenAnswer(inv -> {
            var ctx = inv.<AsyncJobContext>getArgument(0);
            assertFalse(ctx.isCancelled());
            var running = job();
            assertTrue(subagents.cancelSubagentTask("s", "c", "op", "cancel").cancelled());
            assertTrue(ctx.isCancelled());
            service.progress(running, "late", 1, 1, "late");
            service.complete(running, outcome());
            return outcome();
        });
        dispatcher.dispatch();
        assertEquals("cancelled", job().getStatus());
        assertEquals("stopped", sessions.selectById("s").getStatus());
        assertNull(job().getResumeRunId());
        assertEquals(List.of("ASYNC_SERVICE_DISPATCHED"), eventTypes());
        verify(publisher).publishEvent(new AsyncServiceJobService.Cancelled("s"));
    }

    @Test
    void failedJobRetriesSameRequestWithoutStartingModel() throws Exception {
        when(handler.execute(any(), any())).thenThrow(new IllegalStateException("private")).thenReturn(outcome());
        dispatcher.dispatch();
        var failed = job();
        assertEquals("failed", failed.getStatus());
        assertFalse(failed.getErrorMessage().contains("private"));
        assertEquals("failed", sessions.selectById("s").getStatus());
        assertTrue(eventTypes().contains("ASYNC_SERVICE_FAILED"));
        commands.retrySession("s");
        assertEquals("queued", job().getStatus());
        assertEquals(1, runs.selectCount(null));
        assertEquals(RecordStatus.WAITING_ASYNC_JOB, sessions.selectById("s").getStatus());
        verify(publisher).publishEvent(new AsyncServiceJobQueuedEvent("s"));
        dispatcher.dispatch();
        assertEquals("completed", job().getStatus());
        assertEquals(failed.getId(), job().getId());
        assertNotEquals(failed.getOwnerInstance(), job().getOwnerInstance());
        verify(handler, times(2)).execute(any(), any());
    }

    @Test
    void failedResumeRestoresBackupAndNeverReexecutesHandler() throws Exception {
        when(handler.execute(any(), any())).thenReturn(outcome());
        dispatcher.dispatch();
        var resume = promote();
        journal.persistStageUpdate("s", resume.runId(), "partial", mapper.createObjectNode(),
                mapper.createObjectNode());
        journal.fail(resume, "unavailable");
        assertEquals("completed", job().getStatus());
        assertEquals("failed", sessions.selectById("s").getStatus());
        assertEquals("last", sessions.selectById("s").getCurrentStage());
        commands.retrySession("s");
        dispatcher.dispatch();
        var retry = promote();
        assertNotEquals(resume.runId(), retry.runId());
        assertEquals(resume.externalResult(), retry.externalResult());
        assertEquals(checkpoint.agentState(), retry.agentState());
        verify(handler).execute(any(), any());
    }

    @Test
    void recoveryOnlyFailsExpiredAttemptAndFencesOldWorkerAfterRetry() throws Exception {
        var old = service.claim();
        assertTrue(jobs.renew(old, 300));
        assertTrue(service.recoverExpired().isEmpty());
        try (var statement = sql.getConnection().createStatement()) {
            statement.execute("UPDATE jng_async_service_job SET lease_until = TIMESTAMPADD(SECOND, -1, NOW())");
        }
        sql.commit();
        assertFalse(jobs.renew(old, 300));
        var recovery = new RuntimeRecoveryService(mock(JngAgentSessionMapper.class), runs, locks, null,
                properties, transactions,
                publisher, service);
        assertEquals(1, recovery.recoverExpiredExecutions());
        assertEquals("failed", job().getStatus());
        commands.retrySession("s");
        var current = service.claim();
        service.complete(old, outcome());
        assertEquals("running", job().getStatus());
        assertFalse(jobs.active(old));
        assertTrue(jobs.active(current));
        service.complete(current, outcome());
        assertEquals("completed", job().getStatus());
        var latest = jobs.findLatestCompleted("s", "LongLookup");
        assertEquals(current.getId(), latest.getId());
        assertEquals(outcome().resultSha256(), latest.getResultSha256());
        assertNull(jobs.findLatestCompleted("s", "OtherTool"));
    }
}
