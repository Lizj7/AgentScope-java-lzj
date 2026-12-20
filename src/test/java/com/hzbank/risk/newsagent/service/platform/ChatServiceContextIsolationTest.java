package com.hzbank.risk.newsagent.service.platform;

import com.baomidou.mybatisplus.core.MybatisConfiguration;
import com.baomidou.mybatisplus.core.metadata.TableInfoHelper;
import com.hzbank.risk.newsagent.common.platform.constant.ChatLimits;
import com.hzbank.risk.newsagent.common.platform.constant.MessageRoles;
import com.hzbank.risk.newsagent.common.platform.constant.RecordStatus;
import com.hzbank.risk.newsagent.common.platform.exception.ApiRequestException;
import com.hzbank.risk.newsagent.config.OperBaseInfo;
import com.hzbank.risk.newsagent.dto.platform.ChatDtos.ChatMessageRequest;
import com.hzbank.risk.newsagent.dto.platform.ChatDtos.ConversationView;
import com.hzbank.risk.newsagent.dto.platform.RuntimeRequests.SessionCreateRequest;
import com.hzbank.risk.newsagent.dto.platform.SessionViews.AgentSessionView;
import com.hzbank.risk.newsagent.entity.platform.JngAgentSessionEntity;
import com.hzbank.risk.newsagent.entity.platform.PmgAgentEntity;
import com.hzbank.risk.newsagent.entity.platform.PmgAgentSkillBindingEntity;
import com.hzbank.risk.newsagent.mapper.platform.JngAgentSessionMapper;
import com.hzbank.risk.newsagent.mapper.platform.JngChatMessageMapper;
import com.hzbank.risk.newsagent.mapper.platform.PmgAgentMapper;
import com.hzbank.risk.newsagent.mapper.platform.PmgAgentMcpBindingMapper;
import com.hzbank.risk.newsagent.mapper.platform.PmgAgentSkillBindingMapper;
import com.hzbank.risk.newsagent.mapper.platform.PmgMcpServerMapper;
import com.hzbank.risk.newsagent.mapper.platform.PmgSkillAssetMapper;
import com.hzbank.risk.newsagent.mapper.platform.PmgSkillVersionMapper;
import com.hzbank.risk.newsagent.mapper.platform.projection.PinnedSkillProjection;
import com.hzbank.risk.newsagent.mapper.platform.support.JsonColumnMapper;
import com.hzbank.risk.newsagent.service.platform.ModelCatalogService.ModelCatalog;
import com.hzbank.risk.newsagent.storage.SkillObjectStorage;
import com.hzbank.risk.newsagent.repository.platform.ChatRepository;
import com.hzbank.risk.newsagent.repository.platform.ChatRepository.ChatConversation;
import com.hzbank.risk.newsagent.repository.platform.ChatRepository.Message;
import com.hzbank.risk.newsagent.repository.platform.JngAigcImageParseLogRepository;
import com.hzbank.risk.newsagent.repository.platform.RuntimeConfigurationRepository;
import com.hzbank.risk.newsagent.repository.platform.RuntimeConfigurationRepository.AgentOrchestratorProfile;
import com.hzbank.risk.newsagent.repository.platform.SessionQueryRepository;
import com.hzbank.risk.newsagent.repository.platform.SupervisorTaskRepository;
import com.hzbank.risk.newsagent.repository.platform.SupervisorTaskRepository.ActiveTaskCounts;
import com.hzbank.risk.newsagent.runtime.SessionExecutionCoordinator;
import com.hzbank.risk.newsagent.workflow.platform.WorkflowManifestValidator;
import org.apache.ibatis.builder.MapperBuilderAssistant;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.http.HttpStatus;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.transaction.TransactionStatus;
import org.springframework.transaction.support.TransactionCallback;
import org.springframework.transaction.support.TransactionTemplate;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.function.Consumer;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyBoolean;
import static org.mockito.ArgumentMatchers.anyCollection;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class ChatServiceContextIsolationTest {

    private static final String CONV_ID = "conv-isolation-1";
    private static final String WORKFLOW_AGENT_ID = "agent-workflow-v2";
    private static final String FREE_AGENT_ID = "agent-free-runner";
    private static final String OTHER_AGENT_ID = "agent-other-free";

    private static final String WORKFLOW_MARKDOWN = """
            ---
            name: workflow-orch
            workflow:
              version: 1
              initial: step_1
              stages:
                step_1:
                  next: [step_2]
                  exit_requires:
                    tools: [tool_x]
                    stage_output: true
                step_2:
                  terminal: true
                  exit_requires:
                    stage_output: true
            ---
            # Workflow
            """;

    private static final String FREE_MARKDOWN = """
            ---
            name: free-orch
            ---
            # Free mode
            """;

    private ChatRepository chatRepository;
    private SessionQueryRepository sessionQueryRepository;
    private RuntimeCommandService runtimeCommandService;
    private ModelCatalogService modelCatalogService;
    private TransactionTemplate transactionTemplate;
    private OperBaseInfo operBaseInfo;
    private JngChatMessageMapper chatMessageMapper;
    private JngAigcImageParseLogRepository imageParseLogRepository;
    private TitleGenerateService titleGenerateService;
    private SupervisorTaskRepository supervisorTaskRepository;
    private RuntimeConfigurationRepository configurationRepository;
    private WorkflowManifestValidator workflowValidator;
    private SessionExecutionCoordinator executionCoordinator;
    private ChatService chatService;
    private final WorkflowIntakeGateService intakeGate = mock(WorkflowIntakeGateService.class);

    @BeforeEach
    void setUp() {
        chatRepository = mock(ChatRepository.class);
        sessionQueryRepository = mock(SessionQueryRepository.class);
        runtimeCommandService = mock(RuntimeCommandService.class);
        modelCatalogService = mock(ModelCatalogService.class);
        transactionTemplate = mock(TransactionTemplate.class);
        operBaseInfo = new OperBaseInfo();
        operBaseInfo.setOperNo("oper-1");
        operBaseInfo.setNodeNo("node-1");
        chatMessageMapper = mock(JngChatMessageMapper.class);
        imageParseLogRepository = mock(JngAigcImageParseLogRepository.class);
        titleGenerateService = mock(TitleGenerateService.class);
        supervisorTaskRepository = mock(SupervisorTaskRepository.class);
        configurationRepository = mock(RuntimeConfigurationRepository.class);
        workflowValidator = new WorkflowManifestValidator();
        executionCoordinator = mock(SessionExecutionCoordinator.class);

        when(transactionTemplate.execute(any()))
                .thenAnswer(
                        invocation -> {
                            TransactionCallback<?> callback = invocation.getArgument(0);
                            return callback.doInTransaction(mock(TransactionStatus.class));
                        });
        doAnswer(
                        invocation -> {
                            Consumer<TransactionStatus> action = invocation.getArgument(0);
                            action.accept(mock(TransactionStatus.class));
                            return null;
                        })
                .when(transactionTemplate)
                .executeWithoutResult(any());

        when(modelCatalogService.catalog())
                .thenReturn(new ModelCatalog("deepseek-chat", List.of("deepseek-chat")));
        when(imageParseLogRepository.findFilePathsByConversationAndRequestIds(anyString(), anyList()))
                .thenReturn(Map.of());
        when(supervisorTaskRepository.findTasksByMessageIds(anyCollection())).thenReturn(Map.of());
        when(supervisorTaskRepository.countActiveTasksByConversationIds(anyCollection()))
                .thenReturn(Map.of(CONV_ID, ActiveTaskCounts.ZERO));

        when(configurationRepository.findOrchestratorProfile(WORKFLOW_AGENT_ID))
                .thenReturn(
                        Optional.of(
                                new AgentOrchestratorProfile(
                                        WORKFLOW_AGENT_ID,
                                        "受控工作流智能体",
                                        "专职分析",
                                        "workflow-orch",
                                        "工作流总控",
                                        WORKFLOW_MARKDOWN)));
        when(configurationRepository.findOrchestratorProfile(FREE_AGENT_ID))
                .thenReturn(
                        Optional.of(
                                new AgentOrchestratorProfile(
                                        FREE_AGENT_ID,
                                        "自由模式智能体",
                                        "脚本助手",
                                        "free-orch",
                                        "自由总控",
                                        FREE_MARKDOWN)));

        AgentSessionView createdSession =
                new AgentSessionView(
                        "session-new-1",
                        WORKFLOW_AGENT_ID,
                        "新任务",
                        RecordStatus.RUNNING,
                        null,
                        "",
                        null,
                        LocalDateTime.now(),
                        null,
                        null,
                        null,
                        LocalDateTime.now(),
                        null,
                        LocalDateTime.now(),
                        null,
                        null,
                        null,
                        List.of(),
                        List.of(),
                        List.of(),
                        "deepseek-chat",
                        null);
        when(runtimeCommandService.createSession(any(SessionCreateRequest.class), anyString(), anyString()))
                .thenReturn(createdSession);

        when(intakeGate.evaluate(anyString(), anyString(), anyBoolean(), anyString()))
                .thenReturn(new WorkflowIntakeGateService.IntakeDecision(true, "任务", null));
        chatService =
                new ChatService(
                        chatRepository,
                        sessionQueryRepository,
                        runtimeCommandService,
                        modelCatalogService,
                        transactionTemplate,
                        operBaseInfo,
                        chatMessageMapper,
                        imageParseLogRepository,
                        titleGenerateService,
                        supervisorTaskRepository,
                        configurationRepository,
                        workflowValidator, intakeGate);
        ReflectionTestUtils.setField(chatService, "executionCoordinator", executionCoordinator);
    }

    @Test
    void controlledWorkflowAgentReceivesOnlyCurrentInputWithZeroHistoryOrSummary() {
        ChatConversation conversation = conversationWithSummary("旧摘要：包含已取消的荣梓杉被捕与恒大暴雷");
        List<Message> history =
                List.of(
                        msg("m1", 1, MessageRoles.USER, "恒大暴雷事件影响", "req-1", null, null, RecordStatus.SUCCEEDED),
                        msg(
                                "m2",
                                2,
                                MessageRoles.ASSISTANT,
                                "已为您派发恒大暴雷风险排查任务",
                                "req-1",
                                null,
                                null,
                                RecordStatus.SUCCEEDED),
                        msg("m3", 3, MessageRoles.USER, "荣梓杉被捕", "req-2", null, null, RecordStatus.SUCCEEDED),
                        msg(
                                "m4",
                                4,
                                MessageRoles.ASSISTANT,
                                "| `session-cancelled-1` | 荣梓杉被捕舆情排查 | ⏳ 排队中（第 1 位） |",
                                "req-2",
                                null,
                                "session-cancelled-1",
                                RecordStatus.SUCCEEDED),
                        msg(
                                "m5",
                                5,
                                MessageRoles.USER,
                                "历史同智能体事件",
                                "req-3",
                                WORKFLOW_AGENT_ID,
                                null,
                                RecordStatus.SUCCEEDED),
                        msg(
                                "m6",
                                6,
                                MessageRoles.ASSISTANT,
                                "历史同智能体报告",
                                "req-3",
                                WORKFLOW_AGENT_ID,
                                "session-old-ok",
                                RecordStatus.SUCCEEDED));

        when(chatRepository.findUser(eq(CONV_ID), any())).thenReturn(conversation);
        when(chatRepository.findInternal(eq(CONV_ID), anyBoolean())).thenReturn(conversation);
        when(chatRepository.listChatMsgByConversationId(CONV_ID)).thenReturn(history);

        ChatMessageRequest request =
                new ChatMessageRequest("req-current", "霍尔木兹海峡关闭", WORKFLOW_AGENT_ID, "deepseek-chat", false, null);

        chatService.prepareMessageTurn(CONV_ID, request, "oper-1", "node-1", null);

        ArgumentCaptor<SessionCreateRequest> captor = ArgumentCaptor.forClass(SessionCreateRequest.class);
        verify(runtimeCommandService).createSession(captor.capture(), eq("oper-1"), eq("node-1"));
        assertEquals("霍尔木兹海峡关闭", captor.getValue().inputText());
        assertEquals("霍尔木兹海峡关闭", captor.getValue().rawInputText());
    }

    @Test
    void freeModeAgentFiltersOutCancelledStoppedFailedTasksOtherAgentsAndSupervisorBoards() {
        ChatConversation conversation = conversationWithSummary("跨智能体旧摘要：荣梓杉被捕");
        List<Message> history =
                List.of(
                        msg(
                                "m-sup-u",
                                1,
                                MessageRoles.USER,
                                "荣梓杉被捕",
                                "req-sup",
                                null,
                                null,
                                RecordStatus.SUCCEEDED),
                        msg(
                                "m-sup-a",
                                2,
                                MessageRoles.ASSISTANT,
                                "## 当前对话实时子任务看板\n| `session-c1` | 荣梓杉被捕 | ⏳ 排队中（第 1 位） |",
                                "req-sup",
                                null,
                                null,
                                RecordStatus.SUCCEEDED),
                        msg(
                                "m-other-u",
                                3,
                                MessageRoles.USER,
                                "其他智能体提问",
                                "req-other",
                                null,
                                null,
                                RecordStatus.SUCCEEDED),
                        msg(
                                "m-other-a",
                                4,
                                MessageRoles.ASSISTANT,
                                "其他智能体回答",
                                "req-other",
                                OTHER_AGENT_ID,
                                "session-other-ok",
                                RecordStatus.SUCCEEDED),
                        msg(
                                "m-cancel-u",
                                5,
                                MessageRoles.USER,
                                "已取消的脚本任务",
                                "req-cancel",
                                FREE_AGENT_ID,
                                null,
                                RecordStatus.SUCCEEDED),
                        msg(
                                "m-cancel-a",
                                6,
                                MessageRoles.ASSISTANT,
                                "已取消任务占位文本",
                                "req-cancel",
                                FREE_AGENT_ID,
                                "session-free-cancelled",
                                RecordStatus.SUCCEEDED),
                        msg(
                                "m-stop-u",
                                7,
                                MessageRoles.USER,
                                "已停止的脚本任务",
                                "req-stop",
                                FREE_AGENT_ID,
                                null,
                                RecordStatus.SUCCEEDED),
                        msg(
                                "m-stop-a",
                                8,
                                MessageRoles.ASSISTANT,
                                "已停止任务文本",
                                "req-stop",
                                FREE_AGENT_ID,
                                "session-free-stopped",
                                RecordStatus.SUCCEEDED),
                        msg(
                                "m-fail-u",
                                9,
                                MessageRoles.USER,
                                "已失败的脚本任务",
                                "req-fail",
                                FREE_AGENT_ID,
                                null,
                                RecordStatus.SUCCEEDED),
                        msg(
                                "m-fail-a",
                                10,
                                MessageRoles.ASSISTANT,
                                "已失败任务文本",
                                "req-fail",
                                FREE_AGENT_ID,
                                "session-free-failed",
                                RecordStatus.SUCCEEDED),
                        msg(
                                "m-ok-u",
                                11,
                                MessageRoles.USER,
                                "请帮我计算均值",
                                "req-ok",
                                null,
                                null,
                                RecordStatus.SUCCEEDED),
                        msg(
                                "m-ok-a",
                                12,
                                MessageRoles.ASSISTANT,
                                "均值计算完成，结果为 42.5",
                                "req-ok",
                                FREE_AGENT_ID,
                                "session-free-ok",
                                RecordStatus.SUCCEEDED));

        when(chatRepository.findUser(eq(CONV_ID), any())).thenReturn(conversation);
        when(chatRepository.findInternal(eq(CONV_ID), anyBoolean())).thenReturn(conversation);
        when(chatRepository.listChatMsgByConversationId(CONV_ID)).thenReturn(history);
        when(supervisorTaskRepository.listSessionsByConversation(CONV_ID))
                .thenReturn(
                        List.of(
                                sessionEntity("session-free-cancelled", RecordStatus.CANCELLED),
                                sessionEntity("session-free-stopped", RecordStatus.STOPPED),
                                sessionEntity("session-free-failed", RecordStatus.FAILED),
                                sessionEntity("session-free-ok", RecordStatus.SUCCEEDED)));

        ChatMessageRequest request =
                new ChatMessageRequest("req-next", "继续计算方差", FREE_AGENT_ID, "deepseek-chat", false, null);

        chatService.prepareMessageTurn(CONV_ID, request, "oper-1", "node-1", null);

        ArgumentCaptor<SessionCreateRequest> captor = ArgumentCaptor.forClass(SessionCreateRequest.class);
        verify(runtimeCommandService).createSession(captor.capture(), eq("oper-1"), eq("node-1"));
        String inputText = captor.getValue().inputText();

        assertTrue(inputText.contains("继续计算方差"));
        assertTrue(inputText.contains("请帮我计算均值"));
        assertTrue(inputText.contains("均值计算完成，结果为 42.5"));
        assertFalse(inputText.contains("荣梓杉被捕"));
        assertFalse(inputText.contains("排队中"));
        assertFalse(inputText.contains("其他智能体"));
        assertFalse(inputText.contains("已取消的脚本任务"));
        assertFalse(inputText.contains("已停止的脚本任务"));
        assertFalse(inputText.contains("已失败的脚本任务"));
        assertFalse(inputText.contains("跨智能体旧摘要"));
    }

    @Test
    void freeModeAgentTightensHistoryCharacterBudget() {
        ChatConversation conversation = conversationWithSummary(null);
        String longPayload = "数据".repeat(2500);
        List<Message> history =
                List.of(
                        msg(
                                "m-long-1",
                                1,
                                MessageRoles.ASSISTANT,
                                longPayload,
                                "req-long-1",
                                FREE_AGENT_ID,
                                "session-ok-1",
                                RecordStatus.SUCCEEDED));

        when(chatRepository.findUser(eq(CONV_ID), any())).thenReturn(conversation);
        when(chatRepository.findInternal(eq(CONV_ID), anyBoolean())).thenReturn(conversation);
        when(chatRepository.listChatMsgByConversationId(CONV_ID)).thenReturn(history);
        when(supervisorTaskRepository.listSessionsByConversation(CONV_ID))
                .thenReturn(List.of(sessionEntity("session-ok-1", RecordStatus.SUCCEEDED)));

        ChatMessageRequest request =
                new ChatMessageRequest("req-next", "汇总结果", FREE_AGENT_ID, "deepseek-chat", false, null);

        chatService.prepareMessageTurn(CONV_ID, request, "oper-1", "node-1", null);

        ArgumentCaptor<SessionCreateRequest> captor = ArgumentCaptor.forClass(SessionCreateRequest.class);
        verify(runtimeCommandService).createSession(captor.capture(), eq("oper-1"), eq("node-1"));
        String inputText = captor.getValue().inputText();
        assertTrue(inputText.length() < ChatLimits.FREE_AGENT_MAX_HISTORY_CHARACTERS + 200);
        assertTrue(inputText.contains("已截取"));
    }

    @Test
    void recordDirectReplyPersistsGuidanceWithoutCreatingAgentSession() {
        ChatConversation conversation = conversationWithSummary(null);
        when(chatRepository.findUser(CONV_ID, "oper-1")).thenReturn(conversation);
        when(chatRepository.findInternal(eq(CONV_ID), anyBoolean())).thenReturn(conversation);
        when(chatRepository.listChatMsgByConversationId(CONV_ID)).thenReturn(List.of());

        ChatMessageRequest request =
                new ChatMessageRequest("req-guide", "你好", WORKFLOW_AGENT_ID, "deepseek-chat", false, null);

        when(intakeGate.evaluate(WORKFLOW_AGENT_ID, "你好", false, CONV_ID))
                .thenReturn(new WorkflowIntakeGateService.IntakeDecision(false, "问候", "请提供具体任务对象"));
        ConversationView view = chatService.sendMessage(CONV_ID, request);

        assertEquals(CONV_ID, view.id());
        verify(chatRepository).begin(eq(CONV_ID), eq(request), eq("deepseek-chat"), eq(false), anyString());
        verify(chatRepository)
                .finish(
                        eq(CONV_ID),
                        eq(request),
                        eq("deepseek-chat"),
                        eq("请提供具体任务对象"),
                        isNull(),
                        eq(0),
                        isNull());
        verify(runtimeCommandService, never()).createSession(any(), anyString(), anyString());
    }

    @Test
    void recordDirectReplyRejectsSameRequestIdWithDifferentAgentId() {
        ChatConversation conversation = conversationWithSummary(null);
        List<Message> history =
                List.of(
                        msg(
                                "m-prev",
                                1,
                                MessageRoles.USER,
                                "你好",
                                "req-dup",
                                WORKFLOW_AGENT_ID,
                                null,
                                RecordStatus.SUCCEEDED));
        when(chatRepository.findInternal(eq(CONV_ID), anyBoolean())).thenReturn(conversation);
        when(chatRepository.listChatMsgByConversationId(CONV_ID)).thenReturn(history);

        when(chatRepository.findUser(CONV_ID, "oper-1")).thenReturn(conversation);
        ChatMessageRequest conflicting =
                new ChatMessageRequest("req-dup", "你好", FREE_AGENT_ID, "deepseek-chat", false, null);

        ApiRequestException ex =
                assertThrows(
                        ApiRequestException.class,
                        () -> chatService.sendMessage(CONV_ID, conflicting));
        assertEquals(HttpStatus.CONFLICT, ex.getStatus());
        org.mockito.Mockito.verifyNoInteractions(intakeGate, runtimeCommandService, executionCoordinator);
        verify(chatRepository, never()).begin(anyString(), any(), anyString(), anyBoolean(), anyString());
    }

    @Test
    void orchestratorProfileScopeCachesLookupWithinSingleRequestAndCleansUpAfterClose() {
        TableInfoHelper.initTableInfo(
                new MapperBuilderAssistant(new MybatisConfiguration(), ""),
                PmgAgentSkillBindingEntity.class);
        PmgAgentMapper agentMapper = mock(PmgAgentMapper.class);
        PmgAgentSkillBindingMapper skillBindingMapper = mock(PmgAgentSkillBindingMapper.class);
        PmgSkillVersionMapper skillVersionMapper = mock(PmgSkillVersionMapper.class);

        PmgAgentEntity agent = new PmgAgentEntity();
        agent.setId(WORKFLOW_AGENT_ID);
        agent.setName("受控工作流智能体");
        agent.setDescription("专职分析");
        agent.setStatus(RecordStatus.ACTIVE);
        when(agentMapper.selectById(WORKFLOW_AGENT_ID)).thenReturn(agent);

        PmgAgentSkillBindingEntity binding = new PmgAgentSkillBindingEntity();
        binding.setAgentId(WORKFLOW_AGENT_ID);
        binding.setSkillVersionId("ver-orch");
        when(skillBindingMapper.selectOne(any())).thenReturn(binding);

        PinnedSkillProjection projection = new PinnedSkillProjection();
        projection.setName("workflow-orch");
        projection.setDescription("工作流总控");
        projection.setStatus(RecordStatus.PUBLISHED);
        projection.setMarkdown(WORKFLOW_MARKDOWN);
        when(skillVersionMapper.loadPinnedSkillsByVersionIds(List.of("ver-orch")))
                .thenReturn(List.of(projection));

        RuntimeConfigurationRepository repo =
                new RuntimeConfigurationRepository(
                        agentMapper,
                        mock(JngAgentSessionMapper.class),
                        skillBindingMapper,
                        skillVersionMapper,
                        mock(PmgSkillAssetMapper.class),
                        mock(PmgAgentMcpBindingMapper.class),
                        mock(PmgMcpServerMapper.class),
                        mock(JsonColumnMapper.class),
                        mock(SkillObjectStorage.class));

        try (RuntimeConfigurationRepository.OrchestratorProfileScope ignored =
                RuntimeConfigurationRepository.openOrchestratorProfileScope()) {
            Optional<AgentOrchestratorProfile> first = repo.findOrchestratorProfile(WORKFLOW_AGENT_ID);
            Optional<AgentOrchestratorProfile> second = repo.findOrchestratorProfile(WORKFLOW_AGENT_ID);
            assertTrue(first.isPresent());
            assertEquals(first, second);
            verify(agentMapper, org.mockito.Mockito.times(1)).selectById(WORKFLOW_AGENT_ID);
            verify(skillBindingMapper, org.mockito.Mockito.times(1)).selectOne(any());
            verify(skillVersionMapper, org.mockito.Mockito.times(1))
                    .loadPinnedSkillsByVersionIds(List.of("ver-orch"));
        }

        // 退出作用域后不再命中缓存，确保无 ThreadLocal 残留
        assertTrue(repo.findOrchestratorProfile(WORKFLOW_AGENT_ID).isPresent());
        verify(agentMapper, org.mockito.Mockito.times(2)).selectById(WORKFLOW_AGENT_ID);
    }

    private ChatConversation conversationWithSummary(String summary) {
        LocalDateTime now = LocalDateTime.now();
        return new ChatConversation(
                CONV_ID,
                "已有对话",
                "deepseek-chat",
                summary,
                0,
                null,
                null,
                now,
                now,
                0,
                false,
                null,
                now);
    }

    private Message msg(
            String id,
            int seq,
            String role,
            String content,
            String requestId,
            String agentId,
            String taskSessionId,
            String status) {
        return new Message(
                id,
                seq,
                role,
                content,
                requestId,
                agentId,
                taskSessionId,
                "deepseek-chat",
                status,
                null,
                LocalDateTime.now());
    }

    private JngAgentSessionEntity sessionEntity(String sessionId, String status) {
        JngAgentSessionEntity entity = new JngAgentSessionEntity();
        entity.setId(sessionId);
        entity.setStatus(status);
        return entity;
    }
}
