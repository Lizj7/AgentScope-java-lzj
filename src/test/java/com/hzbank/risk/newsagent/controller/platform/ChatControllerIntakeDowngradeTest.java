package com.hzbank.risk.newsagent.controller.platform;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.hzbank.risk.newsagent.config.AgentProperties;
import com.hzbank.risk.newsagent.config.OperBaseInfo;
import com.hzbank.risk.newsagent.config.platform.SupervisorProperties;
import com.hzbank.risk.newsagent.dto.platform.ChatDtos.ChatMessageRequest;
import com.hzbank.risk.newsagent.dto.platform.ChatDtos.ConversationView;
import com.hzbank.risk.newsagent.mapper.platform.JngChatConversationMapper;
import com.hzbank.risk.newsagent.repository.platform.IntentRecognitionLogRepository;
import com.hzbank.risk.newsagent.service.ExternalCall.ImageParseService;
import com.hzbank.risk.newsagent.service.platform.AgentRoutingService;
import com.hzbank.risk.newsagent.service.platform.ChatService;
import com.hzbank.risk.newsagent.service.platform.ConversationContextFactory;
import com.hzbank.risk.newsagent.service.platform.IntentRecognitionService;
import com.hzbank.risk.newsagent.service.platform.SupervisorChatService;
import com.hzbank.risk.newsagent.service.platform.SupervisorChatService.PreparedSupervisorTurn;
import com.hzbank.risk.newsagent.service.platform.SupervisorWorkspaceService;
import com.hzbank.risk.newsagent.service.platform.WorkflowIntakeGateService;
import com.hzbank.risk.newsagent.service.platform.WorkflowIntakeGateService.IntakeDecision;
import jakarta.servlet.AsyncContext;
import jakarta.servlet.ServletResponse;
import jakarta.servlet.http.HttpServletRequest;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.core.task.TaskExecutor;
import org.springframework.test.util.ReflectionTestUtils;

import java.io.PrintWriter;
import java.io.StringWriter;
import java.util.List;
import java.util.Map;
import java.util.function.BiConsumer;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyBoolean;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

class ChatControllerIntakeDowngradeTest {

    private static final String CONV_ID = "conv-intake-1";
    private static final String WORKFLOW_AGENT_ID = "agent-risk-patrol-analyst-v2";

    private final ObjectMapper mapper = new ObjectMapper().findAndRegisterModules();

    private ChatService chatService;
    private OperBaseInfo operBaseInfo;
    private SupervisorProperties supervisorProperties;
    private SupervisorChatService supervisorChatService;
    private WorkflowIntakeGateService workflowIntakeGateService;
    private AgentProperties agentProperties;
    private ChatController controller;

    @BeforeEach
    void setUp() {
        chatService = mock(ChatService.class);
        operBaseInfo = new OperBaseInfo();
        operBaseInfo.setOperNo("oper-1");
        operBaseInfo.setNodeNo("node-1");
        operBaseInfo.setToken("tok-1");
        supervisorProperties = new SupervisorProperties();
        supervisorProperties.setEnabled(true);
        supervisorChatService = mock(SupervisorChatService.class);
        workflowIntakeGateService = mock(WorkflowIntakeGateService.class);
        agentProperties = new AgentProperties();
        agentProperties.setIntentRecognitionEnabled(false);

        when(workflowIntakeGateService.buildGuidanceMessage(anyString()))
                .thenAnswer(
                        invocation ->
                                "您好！【" + invocation.getArgument(0) + "】需要具体的任务对象才能启动处理。");

        controller =
                new ChatController(
                        chatService,
                        mapper,
                        operBaseInfo,
                        mock(ConversationContextFactory.class),
                        mock(IntentRecognitionService.class),
                        agentProperties,
                        mock(AgentRoutingService.class),
                        mock(IntentRecognitionLogRepository.class),
                        mock(ImageParseService.class),
                        supervisorProperties,
                        supervisorChatService,
                        mock(SupervisorWorkspaceService.class),
                        mock(JngChatConversationMapper.class),
                        workflowIntakeGateService);
        ReflectionTestUtils.setField(controller, "chatRuntimeExecutor", (TaskExecutor) Runnable::run);
    }

    @Test
    void syncMessageDowngradesRejectedWorkflowChitchatToSupervisorWithoutCreatingSession() {
        ChatMessageRequest req =
                new ChatMessageRequest("req-1", "你好", WORKFLOW_AGENT_ID, "deepseek-chat", false, null);
        ConversationView supervisorView = emptyView();
        when(workflowIntakeGateService.evaluate(WORKFLOW_AGENT_ID, "你好", false, CONV_ID))
                .thenReturn(new IntakeDecision(true, false, "舆情分析智能体", "命中纯寒暄或测试短语", 1L));
        when(supervisorChatService.handleSync(
                        eq(CONV_ID), any(ChatMessageRequest.class), eq("oper-1"), eq("node-1"), eq("tok-1"), isNull()))
                .thenReturn(supervisorView);

        ConversationView result = controller.sendMessage(CONV_ID, req);

        assertEquals(supervisorView, result);
        ArgumentCaptor<ChatMessageRequest> reqCaptor = ArgumentCaptor.forClass(ChatMessageRequest.class);
        verify(supervisorChatService)
                .handleSync(eq(CONV_ID), reqCaptor.capture(), eq("oper-1"), eq("node-1"), eq("tok-1"), isNull());
        assertNull(reqCaptor.getValue().agentId());
        assertEquals("req-1", reqCaptor.getValue().requestId());
        assertEquals("你好", reqCaptor.getValue().content());
        verify(chatService, never()).prepareMessageTurn(anyString(), any(), anyString(), anyString(), any());
        verify(chatService, never()).sendMessage(anyString(), any(), any());
        verify(chatService, never()).recordDirectReply(anyString(), any(), anyString(), anyString(), any());
    }

    @Test
    void streamMessageDowngradesRejectedWorkflowChitchatToSupervisorWithStandardSseEvents()
            throws Exception {
        ChatMessageRequest req =
                new ChatMessageRequest("req-2", "你好", WORKFLOW_AGENT_ID, "deepseek-chat", false, null);
        ConversationView initialView = emptyView();
        ConversationView finalView = emptyView();
        PreparedSupervisorTurn mockTurn = mock(PreparedSupervisorTurn.class);

        when(workflowIntakeGateService.evaluate(WORKFLOW_AGENT_ID, "你好", false, CONV_ID))
                .thenReturn(new IntakeDecision(true, false, "舆情分析智能体", "命中纯寒暄或测试短语", 1L));
        when(supervisorChatService.prepareSupervisorTurn(
                        eq(CONV_ID), any(ChatMessageRequest.class), eq("oper-1"), eq("node-1"), eq("tok-1"), isNull()))
                .thenReturn(mockTurn);
        when(supervisorChatService.loadInitialConversation(mockTurn)).thenReturn(initialView);
        when(supervisorChatService.executeSupervisorTurn(eq(mockTurn), any()))
                .thenAnswer(
                        invocation -> {
                            @SuppressWarnings("unchecked")
                            BiConsumer<String, Object> emitter = invocation.getArgument(1);
                            emitter.accept("delta", Map.of("request_id", "req-2", "text", "您好，有什么可以帮您？"));
                            return finalView;
                        });

        StringWriter body = new StringWriter();
        AsyncContext asyncContext = invokeStream(req, body);

        ArgumentCaptor<ChatMessageRequest> reqCaptor = ArgumentCaptor.forClass(ChatMessageRequest.class);
        verify(supervisorChatService)
                .prepareSupervisorTurn(
                        eq(CONV_ID), reqCaptor.capture(), eq("oper-1"), eq("node-1"), eq("tok-1"), isNull());
        assertNull(reqCaptor.getValue().agentId());
        assertEquals("req-2", reqCaptor.getValue().requestId());
        verify(chatService, never()).prepareMessageTurn(anyString(), any(), anyString(), anyString(), any());
        verify(chatService, never()).recordDirectReply(anyString(), any(), anyString(), anyString(), any());
        verify(asyncContext).complete();

        String sse = body.toString();
        assertTrue(sse.contains("event: accepted\n"));
        assertTrue(sse.contains("event: delta\n"));
        assertTrue(sse.contains("您好，有什么可以帮您？"));
        assertTrue(sse.contains("event: complete\n"));
    }

    @Test
    void acceptedConcreteEventProceedsDirectlyToAgentSessionCreation() throws Exception {
        ChatMessageRequest req =
                new ChatMessageRequest("req-3", "恒大暴雷事件影响", WORKFLOW_AGENT_ID, "deepseek-chat", false, null);
        ConversationView taskView = emptyView();
        ChatService.PreparedTurn preparedTurn = mock(ChatService.PreparedTurn.class);

        when(workflowIntakeGateService.evaluate(WORKFLOW_AGENT_ID, "恒大暴雷事件影响", false, CONV_ID))
                .thenReturn(new IntakeDecision(true, true, "舆情分析智能体", "包含具体事件", 120L));
        when(chatService.sendMessage(CONV_ID, req, null)).thenReturn(taskView);
        when(chatService.prepareMessageTurn(CONV_ID, req, "oper-1", "node-1", null)).thenReturn(preparedTurn);
        when(chatService.loadInitialConversation(preparedTurn)).thenReturn(taskView);
        when(chatService.completeMessageTurn(eq(preparedTurn), any())).thenReturn(taskView);

        assertEquals(taskView, controller.sendMessage(CONV_ID, req));
        verify(chatService).sendMessage(CONV_ID, req, null);

        StringWriter body = new StringWriter();
        AsyncContext asyncContext = invokeStream(req, body);
        verify(chatService).prepareMessageTurn(CONV_ID, req, "oper-1", "node-1", null);
        verify(asyncContext).complete();
        verifyNoInteractions(supervisorChatService);
        assertTrue(body.toString().contains("event: accepted\n"));
        assertTrue(body.toString().contains("event: complete\n"));
    }

    @Test
    void whenSupervisorDisabledRejectedWorkflowInputReturnsDirectGuidanceInSyncAndStream()
            throws Exception {
        supervisorProperties.setEnabled(false);
        ChatMessageRequest req =
                new ChatMessageRequest("req-4", "你好", WORKFLOW_AGENT_ID, "deepseek-chat", false, null);
        ConversationView guidanceView = emptyView();

        when(workflowIntakeGateService.evaluate(WORKFLOW_AGENT_ID, "你好", false, CONV_ID))
                .thenReturn(new IntakeDecision(true, false, "舆情分析智能体", "命中纯寒暄或测试短语", 1L));
        when(chatService.recordDirectReply(eq(CONV_ID), eq(req), anyString(), eq("oper-1"), isNull()))
                .thenReturn(guidanceView);

        ConversationView syncResult = controller.sendMessage(CONV_ID, req);
        assertEquals(guidanceView, syncResult);

        StringWriter body = new StringWriter();
        AsyncContext asyncContext = invokeStream(req, body);
        verify(asyncContext).complete();
        assertTrue(body.toString().contains("event: accepted\n"));
        assertTrue(body.toString().contains("event: complete\n"));

        verify(chatService, never()).prepareMessageTurn(anyString(), any(), anyString(), anyString(), any());
        verify(chatService, never()).sendMessage(anyString(), any(), any());
        verifyNoInteractions(supervisorChatService);
    }

    @Test
    void attachmentRequestPassesHasAttachmentsTrueToIntakeGate() {
        ChatMessageRequest req =
                new ChatMessageRequest(
                        "req-5", "新会话", WORKFLOW_AGENT_ID, "deepseek-chat", false, "/tmp/demo.png");
        ConversationView taskView = emptyView();
        when(chatService.loadLocalFile("/tmp/demo.png")).thenThrow(new RuntimeException("skip ocr in unit test"));
        when(workflowIntakeGateService.evaluate(eq(WORKFLOW_AGENT_ID), anyString(), eq(true), eq(CONV_ID)))
                .thenReturn(new IntakeDecision(true, true, "舆情分析智能体", "包含附件直接放行", 0L));
        when(chatService.sendMessage(CONV_ID, req, null)).thenReturn(taskView);

        ConversationView result = controller.sendMessage(CONV_ID, req);

        assertEquals(taskView, result);
        verify(workflowIntakeGateService).evaluate(WORKFLOW_AGENT_ID, "新会话", true, CONV_ID);
        verify(workflowIntakeGateService, never()).evaluate(eq(WORKFLOW_AGENT_ID), anyString(), eq(false), eq(CONV_ID));
        verify(chatService).sendMessage(CONV_ID, req, null);
        verifyNoInteractions(supervisorChatService);
    }

    private AsyncContext invokeStream(ChatMessageRequest req, StringWriter body) throws Exception {
        HttpServletRequest httpRequest = mock(HttpServletRequest.class);
        ServletResponse servletResponse = mock(ServletResponse.class);
        AsyncContext asyncContext = mock(AsyncContext.class);
        when(httpRequest.startAsync()).thenReturn(asyncContext);
        when(servletResponse.getWriter()).thenReturn(new PrintWriter(body));
        controller.streamMessage(httpRequest, servletResponse, CONV_ID, req);
        return asyncContext;
    }

    private ConversationView emptyView() {
        return new ConversationView(
                CONV_ID,
                "测试对话",
                "deepseek-chat",
                "idle",
                null,
                null,
                null,
                null,
                List.of(),
                0,
                true,
                false,
                null,
                false,
                0,
                0,
                0,
                0);
    }
}
