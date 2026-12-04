package com.agentscope.platform.application;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import com.agentscope.platform.chat.ChatContextAssembler;
import com.agentscope.platform.chat.ChatModel;
import com.agentscope.platform.chat.ChatSubagentRouter;
import com.agentscope.platform.common.exception.ApiRequestException;
import com.agentscope.platform.config.PlatformProperties;
import com.agentscope.platform.dto.AgentViews.AgentBindingView;
import com.agentscope.platform.dto.AgentViews.AgentView;
import com.agentscope.platform.dto.ChatDtos.ChatMessageRequest;
import com.agentscope.platform.dto.ChatDtos.ConversationView;
import com.agentscope.platform.dto.RuntimeRequests.SessionCreateRequest;
import com.agentscope.platform.dto.SessionViews.AgentSessionView;
import com.agentscope.platform.dto.SessionViews.AgentStageResultView;
import com.agentscope.platform.persistence.mapper.JngChatConversationMapper;
import com.agentscope.platform.persistence.mapper.JngChatMessageMapper;
import com.agentscope.platform.persistence.repository.AgentQueryRepository;
import com.agentscope.platform.persistence.repository.ChatRepository;
import com.agentscope.platform.persistence.repository.SessionQueryRepository;
import com.agentscope.platform.service.ChatService;
import com.agentscope.platform.service.ModelCatalogService;
import com.agentscope.platform.service.RuntimeCommandService;
import com.agentscope.platform.support.MybatisTestSupport;

import io.agentscope.core.message.Msg;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.datasource.DataSourceTransactionManager;
import org.springframework.jdbc.datasource.DriverManagerDataSource;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;

class ChatServiceTest {

    private static final String SUPER_AGENT = ChatSubagentRouter.SUPER_AGENT_ID;
    private static final String OPINION_AGENT = "11111111-1111-4111-8111-111111111111";

    private ChatRepository repository;
    private JdbcTemplate jdbc;
    private RuntimeCommandService runtime;
    private AgentQueryRepository agents;
    private SessionQueryRepository sessions;
    private PlatformProperties properties;
    private List<List<Msg>> calls;
    private ChatService service;

    @BeforeEach
    void setup() {
        DriverManagerDataSource dataSource =
                new DriverManagerDataSource(
                        "jdbc:h2:mem:" + UUID.randomUUID() + ";MODE=MySQL;DB_CLOSE_DELAY=-1",
                        "sa",
                        "");
        jdbc = new JdbcTemplate(dataSource);
        jdbc.execute(
                """
                CREATE TABLE jng_chat_conversation (
                    id VARCHAR(36) PRIMARY KEY, title VARCHAR(300), model_name VARCHAR(128), summary_text CLOB,
                    summary_through INT DEFAULT 0, active_request_id VARCHAR(36), active_since TIMESTAMP,
                    created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP, updated_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP)
                """);
        jdbc.execute(
                """
                CREATE TABLE jng_chat_message (
                    id VARCHAR(36) PRIMARY KEY, conversation_id VARCHAR(36), sequence_no INT, role VARCHAR(20),
                    content CLOB, request_id VARCHAR(36), agent_id VARCHAR(36), task_session_id VARCHAR(36),
                    model_name VARCHAR(128), status VARCHAR(20), error_message VARCHAR(500),
                    created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
                    UNIQUE(conversation_id, sequence_no), UNIQUE(conversation_id, request_id, role),
                    FOREIGN KEY(conversation_id) REFERENCES jng_chat_conversation(id))
                """);
        repository =
                new ChatRepository(
                        MybatisTestSupport.mapper(JngChatConversationMapper.class, dataSource),
                        MybatisTestSupport.mapper(JngChatMessageMapper.class, dataSource));
        runtime = mock(RuntimeCommandService.class);
        agents = mock(AgentQueryRepository.class);
        sessions = mock(SessionQueryRepository.class);
        properties = new PlatformProperties();
        properties.setLlmModel("test-model");
        calls = new ArrayList<>();
        service =
                service(
                        (name, history) -> {
                            calls.add(history);
                            return "记住了：" + history.get(history.size() - 1).getTextContent();
                        });
    }

    private ChatService service(ChatModel model) {
        return new ChatService(
                repository,
                sessions,
                runtime,
                new ModelCatalogService(properties),
                model,
                new ChatContextAssembler(model),
                new ChatSubagentRouter(properties, agents, model),
                new org.springframework.transaction.support.TransactionTemplate(
                        new DataSourceTransactionManager(jdbc.getDataSource())),
                Runnable::run);
    }

    @Test
    void ordinaryChatPersistsHistoryAcrossServiceRecreationWithoutAnAgent() {
        String id = service.create(null).id();
        ChatMessageRequest first = request("我叫小李", null);
        service.send(id, first);
        ChatService reopened =
                service(
                        (name, history) -> {
                            assertThat(history.stream().map(Msg::getTextContent))
                                    .contains("我叫小李", "记住了：我叫小李", "我叫什么？");
                            return "小李";
                        });
        ConversationView response = reopened.send(id, request("我叫什么？", null));
        assertThat(response.messages()).hasSize(4);
        assertThat(response.messages().get(3).content()).isEqualTo("小李");
        assertThat(response.status()).isEqualTo("idle");
        verifyNoInteractions(runtime);
    }

    @Test
    void duplicatesAreIdempotentAndPayloadReuseIsRejected() {
        String id = service.create(null).id();
        ChatMessageRequest request = request("hello", null);
        service.send(id, request);
        assertThat(service.send(id, request).messages()).hasSize(2);
        assertThat(calls).hasSize(1);
        assertThatThrownBy(
                        () ->
                                service.send(
                                        id,
                                        new ChatMessageRequest(
                                                request.requestId(), "different", null, null)))
                .isInstanceOf(ApiRequestException.class);
    }

    @Test
    void failedGenerationCanRetryWithoutDuplicatingTheUserMessage() {
        String id = service.create(null).id();
        ChatMessageRequest request = request("hello", null);
        ChatService failing =
                service(
                        (name, history) -> {
                            throw new IllegalStateException("provider unavailable");
                        });
        assertThat(failing.send(id, request).messages().get(0).status()).isEqualTo("failed");
        assertThat(service.send(id, request).messages()).hasSize(2);
        assertThat(service.get(id).status()).isEqualTo("idle");
        assertThat(service.get(id).messages().get(0).status()).isEqualTo("succeeded");
    }

    @Test
    void modelValidationAndAgentCreationFailureDoNotLeavePartialTurns() {
        String id = service.create(null).id();
        assertThatThrownBy(
                        () ->
                                service.send(
                                        id,
                                        new ChatMessageRequest(
                                                UUID.randomUUID().toString(),
                                                "hello",
                                                null,
                                                "unavailable")))
                .isInstanceOf(ApiRequestException.class);
        when(runtime.createSession(any()))
                .thenThrow(new ApiRequestException(HttpStatus.CONFLICT, "cutover blocked"));
        assertThatThrownBy(() -> service.send(id, request("analyze", "agent")))
                .isInstanceOf(ApiRequestException.class);
        assertThat(service.get(id).messages()).isEmpty();
        assertThat(service.get(id).status()).isEqualTo("idle");
    }

    @Test
    void explicitAgentStartsOneTaskAndCompletedReportIsAvailableToNormalFollowup() {
        String id = service.create(null).id();
        when(runtime.createSession(any())).thenReturn(task("running"));
        when(sessions.findById("task")).thenReturn(Optional.of(task("running")));
        ChatMessageRequest request = request("分析这条新闻", "agent");
        assertThat(service.send(id, request).messages().get(1).taskSessionId()).isEqualTo("task");
        service.send(id, request);
        when(sessions.findById("task")).thenReturn(Optional.of(task("succeeded")));
        service.send(id, request("通俗解释结论", null));
        assertThat(calls).hasSize(1);
        assertThat(calls.get(0).stream().map(Msg::getTextContent)).contains("完整报告：风险较低");
        assertThat(service.get(id).messages().get(3).agentId()).isNull();
        org.mockito.Mockito.verify(runtime, org.mockito.Mockito.times(1)).createSession(any());
    }

    @Test
    void supervisorDelegatesOneAllowedTaskAndPreservesTheConversationLinkOnReplay() {
        String id = service.create(null).id();
        enableOpinionAgent();
        ChatService supervisor = service((name, messages) -> OPINION_AGENT);
        assertThat(supervisor.agentOptions()).extracting(option -> option.id()).containsExactly(SUPER_AGENT);
        when(runtime.createSession(any())).thenReturn(task("running"));
        when(sessions.findById("task")).thenReturn(Optional.of(task("running")));
        ChatMessageRequest request = request("分析该舆情对银行客户的风险", SUPER_AGENT);

        ConversationView result = supervisor.send(id, request);

        assertThat(result.messages().get(0).agentId()).isEqualTo(SUPER_AGENT);
        assertThat(result.messages().get(1).taskSessionId()).isEqualTo("task");
        assertThat(supervisor.send(id, request).messages()).hasSize(2);
        verify(runtime, times(1))
                .createSession(new SessionCreateRequest(OPINION_AGENT, request.content(), "test-model"));

        when(sessions.findById("task")).thenReturn(Optional.of(task("succeeded")));
        assertThat(supervisor.get(id).messages().get(1).content()).isEqualTo("完整报告：风险较低");
    }

    @Test
    void supervisorAnswersOrdinaryQuestionsAndRejectsChoicesOutsideTheAllowlist() {
        String id = service.create(null).id();
        enableOpinionAgent();
        ChatModel model = mock(ChatModel.class);
        when(model.generate(any(), any())).thenReturn("reply", "直接回答", "unauthorized-id");
        ChatService supervisor = service(model);

        assertThat(supervisor.send(id, request("你好", SUPER_AGENT)).messages().get(1).content())
                .isEqualTo("直接回答");
        assertThat(supervisor.send(id, request("换一个智能体", SUPER_AGENT)).messages().get(2).status())
                .isEqualTo("failed");
        verifyNoInteractions(runtime);
    }

    @Test
    void supervisorRetryCanLinkATaskOnAnExistingPartialReply() {
        String id = service.create(null).id();
        enableOpinionAgent();
        ChatModel model = mock(ChatModel.class);
        when(model.generate(any(), any())).thenReturn("reply", OPINION_AGENT);
        when(model.stream(any(), any(), any()))
                .thenAnswer(
                        invocation -> {
                            java.util.function.Consumer<String> delta = invocation.getArgument(2);
                            delta.accept("未完成回复");
                            throw new IllegalStateException("provider disconnected");
                        });
        ChatService supervisor = service(model);
        ChatMessageRequest request = request("分析新闻", SUPER_AGENT);
        assertThat(supervisor.complete(supervisor.prepare(id, request), text -> {}).messages())
                .hasSize(2);
        when(runtime.createSession(any())).thenReturn(task("running"));
        when(sessions.findById("task")).thenReturn(Optional.of(task("running")));

        ConversationView retried = supervisor.send(id, request);

        assertThat(retried.messages()).hasSize(2);
        assertThat(retried.messages().get(1).taskSessionId()).isEqualTo("task");
    }

    private void enableOpinionAgent() {
        properties.setSuperAgentSubagentIds(List.of(OPINION_AGENT));
        AgentBindingView binding =
                new AgentBindingView(
                        "binding", "skill", "version", true,
                        "orchestrator", "orchestrator", "opinion", "舆情风险", 1);
        AgentView agent =
                new AgentView(
                        OPINION_AGENT, "舆情分析", "分析银行客户的舆情风险", "", "openai", "test-model",
                        0.5, 10, "active", null, null, List.of(binding), List.of());
        when(agents.findAll()).thenReturn(List.of(agent));
    }

    @Test
    void concurrentTurnIsRejectedWhileDuplicateRequestCanPoll() throws Exception {
        String id = service.create(null).id();
        CountDownLatch entered = new CountDownLatch(1);
        CountDownLatch release = new CountDownLatch(1);
        ChatService slow =
                service(
                        (name, history) -> {
                            entered.countDown();
                            try {
                                if (!release.await(5, TimeUnit.SECONDS)) {
                                    throw new IllegalStateException("timeout");
                                }
                            } catch (InterruptedException exception) {
                                throw new IllegalStateException(exception);
                            }
                            return "done";
                        });
        var executor = Executors.newSingleThreadExecutor();
        ChatMessageRequest first = request("first", null);
        try {
            var running = executor.submit(() -> slow.send(id, first));
            assertThat(entered.await(5, TimeUnit.SECONDS)).isTrue();
            assertThat(slow.send(id, first).status()).isEqualTo("running");
            assertThatThrownBy(() -> service.send(id, request("second", null)))
                    .isInstanceOf(ApiRequestException.class);
            release.countDown();
            assertThat(running.get(5, TimeUnit.SECONDS).messages()).hasSize(2);
        } finally {
            release.countDown();
            executor.shutdownNow();
        }
    }

    @Test
    void expiredTurnBecomesRetryableAndCannotOverwriteANewerTurn() {
        String id = service.create(null).id();
        ChatMessageRequest old = request("old", null);
        var transaction =
                new org.springframework.transaction.support.TransactionTemplate(
                        new DataSourceTransactionManager(jdbc.getDataSource()));
        transaction.executeWithoutResult(status -> repository.begin(id, old, "test-model", false));
        jdbc.update(
                "UPDATE jng_chat_conversation SET active_since = ? WHERE id = ?",
                LocalDateTime.now(java.time.ZoneOffset.UTC).minusMinutes(6),
                id);
        assertThat(service.get(id).messages().get(0).status()).isEqualTo("failed");
        service.send(id, request("new", null));
        assertThatThrownBy(
                        () ->
                                transaction.executeWithoutResult(
                                        status ->
                                                repository.finish(
                                                        id,
                                                        old,
                                                        "test-model",
                                                        "stale",
                                                        "",
                                                        0,
                                                        null)))
                .isInstanceOf(ApiRequestException.class);
        assertThat(service.get(id).messages()).hasSize(3);
    }

    @Test
    void streamingPersistsPartialBeforeCompletionAndRetainsItAfterProviderFailure() {
        String id = service.create(null).id();
        ChatMessageRequest request = request("流式问题", null);
        ChatService streaming =
                service(
                        new ChatModel() {
                            @Override
                            public String generate(String name, List<Msg> history) {
                                return "unused";
                            }

                            @Override
                            public String stream(
                                    String name,
                                    List<Msg> history,
                                    java.util.function.Consumer<String> delta) {
                                delta.accept("已经生成的部分回复");
                                ConversationView saved = service.get(id);
                                assertThat(saved.status()).isEqualTo("running");
                                assertThat(saved.messages().get(1).content())
                                        .isEqualTo("已经生成的部分回复");
                                assertThat(saved.messages().get(1).status()).isEqualTo("pending");
                                throw new IllegalStateException("provider disconnected");
                            }
                        });
        List<String> deltas = new ArrayList<>();
        ConversationView failed = streaming.complete(streaming.prepare(id, request), deltas::add);
        assertThat(deltas).containsExactly("已经生成的部分回复");
        assertThat(failed.messages()).hasSize(2);
        assertThat(failed.messages().get(1).content()).isEqualTo("已经生成的部分回复");
        assertThat(failed.messages().get(1).status()).isEqualTo("failed");
        ConversationView retry = service.send(id, request);
        assertThat(retry.messages()).hasSize(2);
        assertThat(retry.messages().get(1).status()).isEqualTo("succeeded");
        assertThat(retry.messages().get(1).content()).isEqualTo("记住了：流式问题");
    }

    private ChatMessageRequest request(String text, String agent) {
        return new ChatMessageRequest(UUID.randomUUID().toString(), text, agent, null);
    }

    private AgentSessionView task(String status) {
        var report =
                new AgentStageResultView(
                        "report",
                        "run",
                        1,
                        "report_generation",
                        "报告",
                        "succeeded",
                        "summary",
                        "完整报告：风险较低",
                        null,
                        null);
        return new AgentSessionView(
                "task",
                "agent",
                "分析",
                status,
                null,
                "news",
                "简短完成回复",
                null,
                null,
                null,
                null,
                null,
                null,
                List.of(),
                List.of(report),
                List.of(),
                "test-model");
    }
}
