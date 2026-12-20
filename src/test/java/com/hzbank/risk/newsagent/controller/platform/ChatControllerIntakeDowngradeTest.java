package com.hzbank.risk.newsagent.controller.platform;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.hzbank.risk.newsagent.common.platform.exception.ApiExceptionHandler;
import com.hzbank.risk.newsagent.common.platform.exception.ApiRequestException;
import com.hzbank.risk.newsagent.common.platform.exception.ResourceNotFoundException;
import com.hzbank.risk.newsagent.config.AgentProperties;
import com.hzbank.risk.newsagent.config.OperBaseInfo;
import com.hzbank.risk.newsagent.config.platform.PlatformProperties;
import com.hzbank.risk.newsagent.config.platform.SupervisorProperties;
import com.hzbank.risk.newsagent.config.platform.WorkflowIntakeGateProperties;
import com.hzbank.risk.newsagent.dto.platform.ChatDtos.ChatMessageRequest;
import com.hzbank.risk.newsagent.dto.platform.RuntimeRequests.SessionCreateRequest;
import com.hzbank.risk.newsagent.dto.platform.SessionViews.AgentSessionView;
import com.hzbank.risk.newsagent.entity.externalCall.RecognizeResult;
import com.hzbank.risk.newsagent.mapper.platform.JngChatConversationMapper;
import com.hzbank.risk.newsagent.repository.platform.ChatRepository.ChatConversation;
import com.hzbank.risk.newsagent.repository.platform.ChatRepository.Message;
import com.hzbank.risk.newsagent.repository.platform.ChatRepository;
import com.hzbank.risk.newsagent.repository.platform.IntentRecognitionLogRepository;
import com.hzbank.risk.newsagent.repository.platform.JngAigcImageParseLogRepository;
import com.hzbank.risk.newsagent.repository.platform.RuntimeConfigurationRepository.AgentOrchestratorProfile;
import com.hzbank.risk.newsagent.repository.platform.RuntimeConfigurationRepository;
import com.hzbank.risk.newsagent.repository.platform.SupervisorTaskRepository;
import com.hzbank.risk.newsagent.service.ExternalCall.ImageParseService;
import com.hzbank.risk.newsagent.service.chat.ChatModel;
import com.hzbank.risk.newsagent.service.platform.AgentRoutingService;
import com.hzbank.risk.newsagent.service.platform.ChatService;
import com.hzbank.risk.newsagent.service.platform.ConversationContext;
import com.hzbank.risk.newsagent.service.platform.ConversationContextFactory;
import com.hzbank.risk.newsagent.service.platform.IntentRecognitionService;
import com.hzbank.risk.newsagent.service.platform.ModelCatalogService;
import com.hzbank.risk.newsagent.service.platform.RuntimeCommandService;
import com.hzbank.risk.newsagent.service.platform.SubagentTaskDispatcher;
import com.hzbank.risk.newsagent.service.platform.SupervisorChatService;
import com.hzbank.risk.newsagent.service.platform.SupervisorContextAssembler;
import com.hzbank.risk.newsagent.service.platform.SupervisorWorkspaceService;
import com.hzbank.risk.newsagent.service.platform.WorkflowIntakeGateService;
import com.hzbank.risk.newsagent.workflow.platform.WorkflowManifestValidator;

import jakarta.servlet.AsyncContext;
import jakarta.servlet.ServletResponse;
import jakarta.servlet.http.HttpServletRequest;

import java.io.PrintWriter;
import java.io.StringWriter;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.mockito.ArgumentCaptor;
import org.springframework.core.task.TaskExecutor;
import org.springframework.http.HttpStatus;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyBoolean;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.contains;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.Mockito.doReturn;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.spy;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** 真实 Controller、聊天服务和门禁，模拟数据库、模型和运行时边界。 */
class ChatControllerIntakeDowngradeTest {
    private static final String CONV_ID = "conv-1";
    private static final String AGENT = "free";
    private final ObjectMapper mapper = new ObjectMapper().findAndRegisterModules();
    private final OperBaseInfo operator = new OperBaseInfo();
    private final SupervisorProperties supervisorProperties = new SupervisorProperties();
    private final AgentProperties properties = new AgentProperties();
    private final ChatRepository chats = mock(ChatRepository.class);
    private final ChatModel model = mock(ChatModel.class);
    private final RuntimeCommandService runtime = mock(RuntimeCommandService.class);
    private final RuntimeConfigurationRepository configuration = mock(RuntimeConfigurationRepository.class);
    private final IntentRecognitionService recognition = mock(IntentRecognitionService.class);
    private final AgentRoutingService routing = mock(AgentRoutingService.class);
    private final SupervisorContextAssembler assembler = mock(SupervisorContextAssembler.class);
    private final SubagentTaskDispatcher dispatcher = mock(SubagentTaskDispatcher.class);
    private final SupervisorWorkspaceService workspace = mock(SupervisorWorkspaceService.class);
    private final ImageParseService images = mock(ImageParseService.class);
    private final JngAigcImageParseLogRepository imageLogs = mock(JngAigcImageParseLogRepository.class);
    private final IntentRecognitionLogRepository logs = mock(IntentRecognitionLogRepository.class);
    private final ConversationContextFactory contexts = mock(ConversationContextFactory.class);
    private ChatService chat;
    private SupervisorChatService supervisor;
    private WorkflowIntakeGateService gate;
    private ChatController controller;

    @BeforeEach
    void setUp() {
        operator.setOperNo("op");
        operator.setNodeNo("node");
        var conversation = mock(ChatConversation.class);
        when(conversation.id()).thenReturn(CONV_ID);
        when(conversation.modelName()).thenReturn("model");
        when(chats.findUser(CONV_ID, "op")).thenReturn(conversation);
        when(chats.findUser(CONV_ID, null)).thenReturn(conversation);
        when(chats.findInternal(eq(CONV_ID), anyBoolean())).thenReturn(conversation);
        var catalog = mock(ModelCatalogService.class);
        when(catalog.catalog()).thenReturn(new ModelCatalogService.ModelCatalog("model", List.of("model")));
        var transactions = new TransactionTemplate(mock(PlatformTransactionManager.class));
        var tasks = mock(SupervisorTaskRepository.class);
        var platform = new PlatformProperties();
        when(configuration.findOrchestratorProfile(AGENT)).thenReturn(Optional.of(new AgentOrchestratorProfile(
                AGENT, "测试助手", "支持表格汇总", "private", "internal", "hidden")));
        gate = new WorkflowIntakeGateService(new WorkflowIntakeGateProperties(), platform,
                configuration, model, mapper);
        chat = spy(new ChatService(chats, null, runtime, catalog, transactions, operator, null,
                imageLogs, null, tasks, configuration,
                new WorkflowManifestValidator(), gate));
        supervisor = new SupervisorChatService(platform, supervisorProperties, chats, chat, catalog, null, assembler,
                workspace, dispatcher, tasks, null, null, null, imageLogs, null, mapper, transactions, gate);
        when(contexts.loadContext(CONV_ID)).thenReturn(new ConversationContext());
        controller = new ChatController(chat, mapper, operator, contexts, recognition, properties, routing,
                logs, images, supervisorProperties,
                supervisor, workspace, mock(JngChatConversationMapper.class));
        ReflectionTestUtils.setField(controller, "chatRuntimeExecutor", (TaskExecutor) Runnable::run);
    }

    @AfterEach
    void close() {
        gate.shutdown();
    }

    @ParameterizedTest
    @ValueSource(booleans = {false, true})
    void explicitCapabilityNeverReturnsToSupervisorEvenOnReplay(boolean enabled) throws Exception {
        supervisorProperties.setEnabled(enabled);
        var req = request(AGENT, "你会什么");
        controller.sendMessage(CONV_ID, req);
        when(chats.listChatMsgByConversationId(CONV_ID)).thenReturn(List.of(
                new Message("u", 1, "user", req.content(), "req", AGENT, null, "model", "succeeded", null, null),
                new Message("a", 2, "assistant", "支持表格汇总", "req", AGENT, null, "model", "succeeded", null, null)));
        assertTrue(stream(req).contains("支持表格汇总"));
        verify(chats).begin(eq(CONV_ID), eq(req), eq("model"), eq(false), anyString());
        verify(chats).finish(eq(CONV_ID), eq(req), eq("model"), contains("支持表格汇总"), isNull(), eq(0), isNull());
        verify(configuration).findOrchestratorProfile(AGENT);
        verifyNoInteractions(model, recognition, routing, assembler, dispatcher, workspace, runtime);
    }

    @ParameterizedTest
    @ValueSource(booleans = {false, true})
    void intentAndFallbackCheckResolvedTargetExactlyOnce(boolean intent) throws Exception {
        supervisorProperties.setEnabled(false);
        properties.setIntentRecognitionEnabled(intent);
        when(recognition.recognizeIntent(anyString(), any())).thenReturn(new IntentRecognitionService.IntentResult(
                IntentRecognitionService.IntentType.GENERAL_CHAT, 1, "test"));
        when(routing.getAgentByIntent(intent ? "GENERAL_CHAT" : "PLATFORM")).thenReturn(Optional.of(AGENT));
        var req = request(null, "你支持哪些文件格式？");
        if (intent) {
            stream(req);
        } else {
            controller.sendMessage(CONV_ID, req);
        }
        verify(configuration).findOrchestratorProfile(AGENT);
        verify(chats).finish(eq(CONV_ID), eq(request(AGENT, req.content())), eq("model"),
                contains("支持表格汇总"), isNull(), eq(0), isNull());
        verifyNoInteractions(model, assembler, dispatcher, workspace, runtime);
    }

    @ParameterizedTest
    @ValueSource(strings = {"你好", "你会什么"})
    void supervisorCompletesPendingPairWithoutConfiguredModelOrTools(String text) throws Exception {
        var req = request(null, text);
        stream(req);
        verify(chats).beginWithPendingAssistant(eq(CONV_ID), eq(req), eq("model"), eq(false), anyString());
        verify(chats).finish(eq(CONV_ID), eq(req), eq("model"), anyString(), isNull(), eq(0), isNull());
        verify(chats, never()).begin(anyString(), any(), anyString(), anyBoolean(), anyString());
        verifyNoInteractions(model, assembler, dispatcher, workspace, runtime);
    }

    @ParameterizedTest
    @ValueSource(strings = {"需要我现在执行吗？", "是否要重试？", "是否继续分析恒大暴雷？", "需要我生成报告吗？"})
    void shortConsentOnlyConfirmsAnImmediateExecutionQuestion(String question) {
        when(chats.listChatMsgByConversationId(CONV_ID)).thenReturn(List.of(
                new Message("a", 1, "assistant", question, "prev", null,
                        null, "model", "succeeded", null, null)));
        var turn = supervisor.prepareSupervisorTurn(CONV_ID, request(null, "好的"), "op", "node", null, null);
        assertNull(turn.intake().supervisorReply());
        assertTrue(turn.intake().evaluateTarget(AGENT).accepted());
        assertFalse(gate.evaluate(AGENT, "好的", false, CONV_ID).accepted());
        verifyNoInteractions(model);
    }

    @ParameterizedTest
    @ValueSource(strings = {"是否要重试？", "是否继续分析恒大暴雷？", "需要我生成报告吗？"})
    void noConsentForStaleFailedOrOtherTargetQuestions(String question) {
        var previous = new Message("a", 1, "assistant", question, "prev", null,
                null, "model", "succeeded", null, null);
        for (var last : List.of(
                new Message("b", 2, "assistant", question, "next", null, null, "model", "failed", null, null),
                new Message("b", 2, "assistant", question, "next", AGENT, null, "model", "succeeded", null, null),
                new Message("b", 2, "assistant", "是否继续聊天？", "next", null, null, "model", "succeeded", null, null),
                new Message("b", 2, "assistant", question, "next", null, "task", "model", "succeeded", null, null),
                new Message("b", 2, "assistant", "还有问题吗？", "next", null, null, "model", "succeeded", null, null))) {
            when(chats.listChatMsgByConversationId(CONV_ID)).thenReturn(List.of(previous, last));
            var turn = supervisor.prepareSupervisorTurn(CONV_ID, request(null, "好的"), "op", "node", null, null);
            assertFalse(turn.intake().evaluateTarget(AGENT).accepted());
        }
    }

    @ParameterizedTest
    @ValueSource(strings = {"你能生成哪些文件格式？", "你能分析哪些文件？", "你能运行什么代码？", "你能导出哪些类型的文档？",
            "你能生成PDF吗？", "你能分析Excel文件吗？", "你能分析PDF文件吗？", "你能生成多少种文件格式？"})
    void scopeQuestionNeverCreatesSessionInSyncOrStream(String text) throws Exception {
        stubSession();
        when(model.generate(anyString(), anyList())).thenThrow(new IllegalStateException("offline"));
        controller.sendMessage(CONV_ID, request(AGENT, text));
        var sse = new ChatMessageRequest("stream", text, AGENT, "model", false, null);
        stream(sse);
        for (var req : List.of(request(AGENT, text), sse)) {
            verify(chats).finish(eq(CONV_ID), eq(req), eq("model"), contains("支持表格汇总"), isNull(), eq(0), isNull());
        }
        verifyNoInteractions(model, runtime, dispatcher, assembler, workspace);
    }

    @ParameterizedTest
    @ValueSource(booleans = {true, false})
    void ownershipIsRequiredBeforeOcrOrRouting(boolean sse) throws Exception {
        setupImage();
        setupRouting();
        when(chats.findUser(CONV_ID, "op")).thenThrow(new ApiRequestException(HttpStatus.NOT_FOUND, "拒绝访问"));
        var req = attachment(null, "请分析附件");
        if (sse) {
            assertThrows(ApiRequestException.class, () -> invokeStream(req, new StringWriter()));
        } else {
            assertThrows(ApiRequestException.class, () -> controller.sendMessage(CONV_ID, req));
        }
        verify(chat, never()).loadLocalFile(anyString());
        verifyNoInteractions(images, imageLogs, contexts, recognition, logs, routing, model, runtime, dispatcher);
    }

    @Test
    void successfulOcrRetainsUserInstructionAndOnlyEnrichesExecution() throws Exception {
        setupImage();
        stubSession();
        var req = attachment(AGENT, "请只分析附件中的第二列");
        stream(req);
        verify(chats).begin(eq(CONV_ID), eq(req), eq("model"), eq(false), anyString());
        var creation = ArgumentCaptor.forClass(SessionCreateRequest.class);
        verify(runtime).createSession(creation.capture(), eq("op"), eq("node"));
        assertEquals(req.content(), creation.getValue().rawInputText());
        assertTrue(creation.getValue().inputText().contains(req.content()));
        assertTrue(creation.getValue().inputText().contains("首轮识别"));
        verifyNoInteractions(model);
    }

    @Test
    void supervisorKeepsRawInputSeparateFromOcr() {
        setupImage();
        var req = attachment(null, "请只分析附件中的第二列");
        controller.sendMessage(CONV_ID, req);
        verify(chats).beginWithPendingAssistant(eq(CONV_ID), eq(req), eq("model"), eq(false), anyString());
    }

    @Test
    void sameRequestReplaysWithoutOcrOrRoutingAndRejectsChangedPayload() throws Exception {
        setupImage();
        setupRouting();
        stubSession();
        var req = attachment(null, "请只分析附件中的第二列");
        controller.sendMessage(CONV_ID, req);
        when(chats.listChatMsgByConversationId(CONV_ID)).thenReturn(List.of(
                new Message("u", 1, "user", req.content(), "req", null, null, "model", "succeeded", null, null),
                new Message("a", 2, "assistant", "已完成", "req", AGENT, null, "model", "succeeded", null, null)));
        when(imageLogs.findFilePathsByConversationAndRequestIds(eq(CONV_ID), anyList()))
                .thenReturn(Map.of("req", "image.png"));
        stream(req);
        controller.sendMessage(CONV_ID, req);
        for (var changed : List.of(request(null, req.content()), attachment(AGENT, req.content()),
                attachment(null, "改为分析第一列"),
                new ChatMessageRequest("req", req.content(), null, "other-model", false, "image.png"),
                new ChatMessageRequest("req", req.content(), null, "model", false, "other.png"))) {
            var error = assertThrows(ApiRequestException.class, () -> controller.sendMessage(CONV_ID, changed));
            assertEquals(HttpStatus.CONFLICT, error.getStatus());
            assertEquals(HttpStatus.CONFLICT,
                    assertThrows(ApiRequestException.class,
                            () -> invokeStream(changed, new StringWriter())).getStatus());
        }
        verify(images).recognizeWithLogId(any(), anyString(), eq(CONV_ID), eq("op"), eq("node"));
        verify(recognition).recognizeIntent(contains(req.content()), any());
        verify(logs).save(any());
        verify(routing).getAgentByIntent("GENERAL_CHAT");
        verify(runtime).createSession(any(), anyString(), anyString());
        verify(chats).begin(eq(CONV_ID), eq(req), eq("model"), eq(false), anyString());
    }

    @Test
    void originalAutoTargetIsNotTheRoutedTargetOnReplay() {
        setupRouting();
        var req = request(null, "你会什么");
        controller.sendMessage(CONV_ID, req);
        var original = ArgumentCaptor.forClass(ChatMessageRequest.class);
        verify(chats).begin(eq(CONV_ID), original.capture(), eq("model"), eq(false), anyString());
        when(chats.listChatMsgByConversationId(CONV_ID)).thenReturn(List.of(
                new Message("u", 1, "user", req.content(), "req", original.getValue().agentId(),
                        null, "model", "succeeded", null, null)));
        controller.sendMessage(CONV_ID, req);
        assertEquals(HttpStatus.CONFLICT, assertThrows(ApiRequestException.class,
                () -> controller.sendMessage(CONV_ID, request(AGENT, req.content()))).getStatus());
        verify(recognition).recognizeIntent(anyString(), any());
        verify(logs).save(any());
        verifyNoInteractions(runtime, dispatcher);
    }

    @ParameterizedTest
    @ValueSource(strings = {"新会话", "你好", "请分析附件"})
    void unreadableOrEmptyImageCannotGrantAdmission(String text) {
        setupImage();
        stubSession();
        when(images.recognizeWithLogId(any(), anyString(), anyString(), anyString(), anyString()))
                .thenReturn(new RecognizeResult(" ", 1L));
        var req = attachment(AGENT, text);
        assertEquals(HttpStatus.UNPROCESSABLE_ENTITY, assertThrows(ApiRequestException.class,
                () -> controller.sendMessage(CONV_ID, req)).getStatus());
        var missing = new ChatMessageRequest("other", text, AGENT, "model", false, "/missing/attachment.png");
        assertThrows(ApiRequestException.class, () -> controller.sendMessage(CONV_ID, missing));
        verifyNoInteractions(runtime, assembler, dispatcher, workspace, model);
    }

    @ParameterizedTest
    @CsvSource({"true,true", "true,false", "false,true", "false,false"})
    void failedLatestAttachmentReusesBoundOcrAndTargetWithoutRouting(boolean withPath, boolean sse) throws Exception {
        setupRouting();
        stubSession();
        String text = "请只分析附件中的第二列";
        var req = withPath ? attachment(null, text) : request(null, text);
        when(chats.listChatMsgByConversationId(CONV_ID)).thenReturn(List.of(
                new Message("u", 1, "user", req.content(), "req", null, null, "model", "failed", null, null),
                new Message("a", 2, "assistant", "", "req", AGENT, null, "model", "failed", null, null)));
        when(imageLogs.findFilePathsByConversationAndRequestIds(eq(CONV_ID), anyList()))
                .thenReturn(Map.of("req", "image.png"));
        when(imageLogs.requireRecognizedText(CONV_ID, "req", "image.png")).thenReturn("首轮识别");
        if (sse) {
            stream(req);
        } else {
            controller.sendMessage(CONV_ID, req);
        }
        verify(chat, never()).loadLocalFile(anyString());
        verify(imageLogs).requireRecognizedText(CONV_ID, "req", "image.png");
        verify(chats).begin(eq(CONV_ID), eq(req), eq("model"), eq(true), anyString());
        var creation = ArgumentCaptor.forClass(SessionCreateRequest.class);
        verify(runtime).createSession(creation.capture(), eq("op"), eq("node"));
        assertEquals(AGENT, creation.getValue().agentId());
        assertEquals(req.content(), creation.getValue().rawInputText());
        assertTrue(creation.getValue().inputText().contains("首轮识别"));
        verifyNoInteractions(recognition, images, routing, logs, model);
    }

    @ParameterizedTest
    @ValueSource(booleans = {true, false})
    void failedPcImageRetryWithSupervisorUsesSavedOcrWithoutReupload(boolean sse) throws Exception {
        supervisorProperties.setEnabled(true);
        var req = request(null, "新会话");
        when(chats.listChatMsgByConversationId(CONV_ID)).thenReturn(List.of(
                new Message("u", 1, "user", req.content(), "req", null, null, "model", "failed", null, null),
                new Message("a", 2, "assistant", "", "req", null, null, "model", "failed", null, null)));
        when(imageLogs.findFilePathsByConversationAndRequestIds(eq(CONV_ID), anyList()))
                .thenReturn(Map.of("req", "image.png"));
        when(imageLogs.requireRecognizedText(CONV_ID, "req", "image.png")).thenReturn("首轮识别");
        if (sse) {
            stream(req);
        } else {
            controller.sendMessage(CONV_ID, req);
        }
        verify(imageLogs).requireRecognizedText(CONV_ID, "req", "image.png");
        verify(chats).beginWithPendingAssistant(eq(CONV_ID), eq(req), eq("model"), eq(true), anyString());
        verifyNoInteractions(images, recognition, routing, logs, runtime);
    }

    @Test
    void missingPathExceptionDoesNotAuthorizeChangedStaleOrForeignRetries() {
        var req = request(null, "新会话");
        var failed = new Message("u", 1, "user", req.content(), "req", null, null, "model", "failed", null, null);
        when(chats.listChatMsgByConversationId(CONV_ID)).thenReturn(List.of(failed));
        when(imageLogs.findFilePathsByConversationAndRequestIds(eq(CONV_ID), anyList()))
                .thenReturn(Map.of("req", "image.png"));
        for (var changed : List.of(request(AGENT, req.content()), request(null, "另一条消息"),
                new ChatMessageRequest("req", req.content(), null, "other", false, null),
                new ChatMessageRequest("req", req.content(), null, "model", false, "another.png"))) {
            assertPreflightFailure(changed, HttpStatus.CONFLICT);
        }
        when(chats.listChatMsgByConversationId(CONV_ID)).thenReturn(List.of(failed,
                new Message("u2", 2, "user", "新消息", "next", null, null, "model", "succeeded", null, null)));
        assertPreflightFailure(req, HttpStatus.CONFLICT);
        when(chats.findUser(CONV_ID, "op")).thenThrow(new ApiRequestException(HttpStatus.NOT_FOUND, "拒绝访问"));
        assertPreflightFailure(req, HttpStatus.NOT_FOUND);
        verify(imageLogs, never()).requireRecognizedText(anyString(), anyString(), anyString());
        verifyNoInteractions(images, contexts, recognition, routing, runtime, dispatcher, workspace);
    }

    @ParameterizedTest
    @ValueSource(booleans = {true, false})
    void disabledSupervisorRejectsTargetlessRetryBeforeStartingTurn(boolean sse) {
        setupRouting();
        var req = request(null, "恒大暴雷");
        when(chats.listChatMsgByConversationId(CONV_ID)).thenReturn(List.of(
                new Message("u", 1, "user", req.content(), "req", null, null, "model", "failed", null, null)));
        var failure = assertThrows(ApiRequestException.class, () -> {
            if (sse) {
                invokeStream(req, new StringWriter());
            } else {
                controller.sendMessage(CONV_ID, req);
            }
        });
        assertEquals(HttpStatus.CONFLICT, failure.getStatus());
        assertTrue(failure.getMessage().contains("主智能体"));
        verify(chats, never()).beginWithPendingAssistant(anyString(), any(), anyString(), anyBoolean(), anyString());
        verify(chats, never()).begin(anyString(), any(), anyString(), anyBoolean(), anyString());
        verifyNoInteractions(model, assembler, dispatcher, runtime, workspace, recognition, routing);
    }

    private void assertPreflightFailure(ChatMessageRequest req, HttpStatus expected) {
        assertEquals(expected, assertThrows(ApiRequestException.class,
                () -> controller.sendMessage(CONV_ID, req)).getStatus());
        assertEquals(expected, assertThrows(ApiRequestException.class,
                () -> invokeStream(req, new StringWriter())).getStatus());
    }

    @Test
    void invalidImageInStreamReportsErrorAndReleasesPreparation() throws Exception {
        setupRouting();
        var body = new StringWriter();
        verify(invokeStream(attachment(null, "你好"), body)).complete();
        assertTrue(body.toString().contains("event: error"));
        assertFalse(body.toString().contains("event: accepted"));
        var claim = ArgumentCaptor.forClass(String.class);
        verify(chats).claimPreparation(eq(CONV_ID), claim.capture());
        verify(chats).releasePreparation(CONV_ID, claim.getValue());
        verifyNoInteractions(recognition, images, routing, logs, model, runtime, dispatcher);
    }

    @Test
    void progressQueryWithActiveTaskShortCircuitsOnBothTransports() throws Exception {
        setupRouting();
        var context = new ConversationContext();
        context.setActiveTaskSessionId("active");
        when(contexts.loadContext(CONV_ID)).thenReturn(context);
        when(recognition.recognizeIntent(anyString(), any())).thenReturn(new IntentRecognitionService.IntentResult(
                IntentRecognitionService.IntentType.FOLLOWUP_QUERY, 1, "progress"));
        controller.sendMessage(CONV_ID, request(null, "任务进度如何？"));
        stream(new ChatMessageRequest("stream", "进度如何？", null, "model", false, null));
        verify(chats, times(2)).releasePreparation(eq(CONV_ID), anyString());
        verify(chats, never()).begin(anyString(), any(), anyString(), anyBoolean(), anyString());
        verifyNoInteractions(routing, runtime, dispatcher, workspace, model);
    }

    @Test
    void capabilityOverridesMisclassifiedFollowupOnBothTransports() throws Exception {
        setupRouting();
        var context = new ConversationContext();
        context.setActiveTaskSessionId("active");
        when(contexts.loadContext(CONV_ID)).thenReturn(context);
        when(recognition.recognizeIntent(anyString(), any())).thenReturn(new IntentRecognitionService.IntentResult(
                IntentRecognitionService.IntentType.FOLLOWUP_QUERY, 1, "misclassified"));
        when(routing.getAgentByIntent("FOLLOWUP_QUERY")).thenReturn(Optional.of(AGENT));
        var req = request(null, "你会什么");
        controller.sendMessage(CONV_ID, req);
        stream(new ChatMessageRequest("stream", req.content(), null, "model", false, null));
        verify(chats, times(2)).finish(eq(CONV_ID), any(), eq("model"),
                contains("支持表格汇总"), isNull(), eq(0), isNull());
        verifyNoInteractions(runtime, dispatcher, workspace);
    }

    @Test
    void ssePreflightRejectsConflictsAndUnauthorizedRequestsBeforeStartingStream() throws Exception {
        var mvc = MockMvcBuilders.standaloneSetup(controller).setControllerAdvice(new ApiExceptionHandler()).build();
        when(chats.listChatMsgByConversationId(CONV_ID)).thenReturn(List.of(
                new Message("u", 1, "user", "你好", "req", AGENT, null, "model", "succeeded", null, null)));
        String message = """
                {"agent_id":"free","request_id":"req","content":"你会什么","model_name":"model","file_path":"image.png"}
                """;
        String url = "/api/v1/conversations/conv-1/messages/stream";
        mvc.perform(post(url).accept("text/event-stream").contentType("application/json").content(message))
                .andExpect(status().isConflict())
                .andExpect(r -> assertTrue(r.getResponse().getContentAsString().contains("detail")));
        when(chats.findUser(CONV_ID, "op")).thenThrow(new ResourceNotFoundException("拒绝访问"));
        mvc.perform(post(url).accept("text/event-stream").contentType("application/json").content(message))
                .andExpect(status().isNotFound());
        verifyNoInteractions(images, contexts, recognition, logs, routing, model, runtime, dispatcher);
    }

    @Test
    void missingOperatorCannotStartAnyConversationBoundRequest() {
        operator.setOperNo(null);
        var sessions = new SessionQueryController(null, operator, gate, chats);
        sessions.setCommandService(runtime);
        var request = attachment(AGENT, "分析图片");
        assertThrows(ApiRequestException.class, () -> controller.sendMessage(CONV_ID, request));
        assertThrows(ApiRequestException.class, () -> invokeStream(request, new StringWriter()));
        assertThrows(ApiRequestException.class, () -> sessions.createSession(
                new SessionCreateRequest(AGENT, "计算1+1", "model", null, CONV_ID)));
        verifyNoInteractions(chats, images, configuration, contexts, recognition, logs, routing, model, runtime);
    }

    @Test
    void preparedConversationOnlyAdmitsItsCurrentOwner() {
        var repository = new ChatRepository(null, null);
        var conversation = mock(ChatConversation.class);
        when(conversation.activeRequestId()).thenReturn("current");
        repository.requirePreparation(conversation, "current");
        for (String token : new String[] {"expired", null}) {
            var failure = assertThrows(ApiRequestException.class,
                    () -> repository.requirePreparation(conversation, token));
            assertEquals(HttpStatus.CONFLICT, failure.getStatus());
        }
    }

    @Test
    void snakeCaseHttpPayloadUsesOriginalQuestionForStandaloneAndChat() throws Exception {
        var sessions = new SessionQueryController(null, operator, gate, chats);
        sessions.setCommandService(runtime);
        var mvc = MockMvcBuilders.standaloneSetup(sessions, controller)
                .setControllerAdvice(new ApiExceptionHandler()).build();
        mvc.perform(post("/api/v1/sessions").contentType("application/json").content("""
                {"agent_id":"free","input_text":"执行脚本","raw_input_text":"你会什么","conversation_id":"conv-1"}
                """)).andExpect(status().isUnprocessableEntity())
                .andExpect(result -> assertTrue(result.getResponse().getContentAsString(
                        java.nio.charset.StandardCharsets.UTF_8).contains("支持表格汇总")));
        mvc.perform(post("/api/v1/conversations/conv-1/messages").contentType("application/json").content("""
                {"agent_id":"free","request_id":"req","content":"你会什么","model_name":"model"}
                """)).andExpect(status().isOk());
        verifyNoInteractions(runtime, dispatcher);
    }

    @ParameterizedTest
    @ValueSource(strings = {"你能查恒大什么报告？", "能帮我查万科什么数据？", "你能分析恒大什么内容？",
            "可以帮我查恒大什么材料？", "能把表格转成什么格式？", "你能分析这份Excel文件吗？", "请生成PDF"})
    void businessQuestionsAndSpecificFormatTasksReachRuntimeOnBothTransports(String text) throws Exception {
        stubSession();
        when(model.generate(anyString(), anyList())).thenReturn("{\"accepted\":true}");
        controller.sendMessage(CONV_ID, request(AGENT, text));
        setupRouting();
        stream(new ChatMessageRequest("stream", text, null, "model", false, null));
        verify(runtime, times(2)).createSession(
                new SessionCreateRequest(AGENT, text, "model", text, CONV_ID), "op", "node");
        verifyNoInteractions(assembler, dispatcher);
    }

    @Test
    void concreteRequestCreatesOnlyOneSession() throws Exception {
        stubSession();
        when(model.generate(anyString(), anyList())).thenReturn("{\"accepted\":true}");
        stream(request(AGENT, "恒大暴雷"));
        verify(model).generate(anyString(), anyList());
        verify(runtime).createSession(
                new SessionCreateRequest(AGENT, "恒大暴雷", "model", "恒大暴雷", CONV_ID), "op", "node");
        verifyNoInteractions(assembler, dispatcher);
    }

    private void stubSession() {
        var task = mock(AgentSessionView.class);
        when(task.id()).thenReturn("session");
        when(task.status()).thenReturn("running");
        when(runtime.createSession(any(), eq("op"), eq("node"))).thenReturn(task);
    }

    private void setupImage() {
        doReturn(new MockMultipartFile("upload", "image.png", "image/png", new byte[] {1}))
                .when(chat).loadLocalFile("image.png");
        when(images.recognizeWithLogId(any(), anyString(), anyString(), anyString(), anyString()))
                .thenReturn(new RecognizeResult("首轮识别", 1L), new RecognizeResult("漂移识别", 2L));
    }

    private void setupRouting() {
        supervisorProperties.setEnabled(false);
        properties.setIntentRecognitionEnabled(true);
        when(recognition.recognizeIntent(anyString(), any())).thenReturn(new IntentRecognitionService.IntentResult(
                IntentRecognitionService.IntentType.GENERAL_CHAT, 1, "test"));
        when(routing.getAgentByIntent("GENERAL_CHAT")).thenReturn(Optional.of(AGENT), Optional.of("drift"));
    }

    private ChatMessageRequest attachment(String agent, String text) {
        return new ChatMessageRequest("req", text, agent, "model", false, "image.png");
    }

    @Test
    void unauthorizedConversationStopsBeforeProfileOrReply() {
        when(chats.findUser(CONV_ID, "op")).thenThrow(new ApiRequestException(HttpStatus.NOT_FOUND, "拒绝访问"));
        assertThrows(ApiRequestException.class, () -> controller.sendMessage(CONV_ID, request(AGENT, "你会什么")));
        verifyNoInteractions(configuration, model, runtime, dispatcher);
        verify(chats, never()).begin(anyString(), any(), anyString(), anyBoolean(), anyString());
    }

    @Test
    void failedTurnCanRetryInPlace() {
        var req = request(AGENT, "计算 6*7");
        when(chats.listChatMsgByConversationId(CONV_ID)).thenReturn(List.of(new Message(
                "u", 1, "user", req.content(), "req", AGENT, null, "model", "failed", null, null)));
        var task = mock(AgentSessionView.class);
        when(task.id()).thenReturn("task");
        when(task.status()).thenReturn("running");
        when(runtime.createSession(any(), eq("op"), eq("node"))).thenReturn(task);
        controller.sendMessage(CONV_ID, req);
        verify(chats).begin(eq(CONV_ID), eq(req), eq("model"), eq(true), anyString());
        verify(chats).finish(eq(CONV_ID), eq(req), eq("model"), anyString(), isNull(), eq(0), eq("task"));
        verifyNoInteractions(model, dispatcher);
    }

    @Test
    void standaloneCreationRejectsBeforeRuntimeAndPrefersOriginalInput() {
        var sessions = new SessionQueryController(null, operator, gate, chats);
        sessions.setCommandService(runtime);
        var failure = assertThrows(ApiRequestException.class, () -> sessions.createSession(
                new SessionCreateRequest(AGENT, "运行脚本", "model", "你会什么", CONV_ID)));
        assertEquals(HttpStatus.UNPROCESSABLE_ENTITY, failure.getStatus());
        assertTrue(failure.getMessage().contains("支持表格汇总"));
        verify(chats).findUser(CONV_ID, "op");
        verifyNoInteractions(model, runtime, dispatcher);
    }

    private ChatMessageRequest request(String agent, String text) {
        return new ChatMessageRequest("req", text, agent, "model", false, null);
    }

    private String stream(ChatMessageRequest req) throws Exception {
        var body = new StringWriter();
        verify(invokeStream(req, body)).complete();
        String sse = body.toString();
        assertTrue(sse.startsWith("event: accepted\n"), sse);
        assertTrue(sse.contains("event: complete\n"), sse);
        assertFalse(sse.contains("event: error"));
        assertFalse(sse.contains("task_dispatched"));
        return sse;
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

}
