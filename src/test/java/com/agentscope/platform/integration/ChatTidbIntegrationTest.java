package com.agentscope.platform.integration;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.agentscope.platform.PlatformApplication;
import com.agentscope.platform.chat.ChatModel;
import com.agentscope.platform.chat.ChatSubagentRouter;
import com.agentscope.platform.config.PlatformProperties;
import com.agentscope.platform.runtime.RuntimeRecoveryService;
import com.agentscope.platform.runtime.SessionExecutionCoordinator;
import com.fasterxml.jackson.databind.JsonNode;

import io.agentscope.core.message.Msg;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.client.TestRestTemplate;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.bean.override.mockito.MockitoBean;

import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.CopyOnWriteArrayList;

/** Real HTTP and TiDB; model and task dispatch are mocked, existing data is untouched. */
@SpringBootTest(
        classes = PlatformApplication.class,
        webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT,
        properties = {"platform.cutover-mode=FULL", "platform.cutover-enforce-readiness=false"})
@EnabledIfEnvironmentVariable(named = "RUN_CHAT_TIDB_INTEGRATION_TESTS", matches = "true")
class ChatTidbIntegrationTest {

    @Autowired private TestRestTemplate http;

    @Autowired private JdbcTemplate jdbc;

    @Autowired private PlatformProperties properties;

    @MockitoBean private ChatModel model;

    @MockitoBean private SessionExecutionCoordinator coordinator;

    @MockitoBean private RuntimeRecoveryService recovery;

    private String conversationId;
    private String taskId;

    @AfterEach
    void cleanup() {
        if (conversationId != null) {
            // Capture a task even if an assertion failed immediately after its creation.
            List<String> tasks =
                    jdbc.queryForList(
                            """
                            SELECT task_session_id FROM jng_chat_message
                            WHERE conversation_id = ? AND task_session_id IS NOT NULL
                            """,
                            String.class,
                            conversationId);
            jdbc.update("DELETE FROM jng_chat_conversation WHERE id = ?", conversationId);
            for (String task : tasks) {
                jdbc.update("DELETE FROM jng_agent_session WHERE id = ?", task);
            }
        }
    }

    @Test
    void persistsNormalTurnsAndLinksAgentReportsThroughRealHttpAndTidb() {
        List<List<Msg>> calls = new CopyOnWriteArrayList<>();
        when(model.generate(any(), any()))
                .thenAnswer(
                        invocation -> {
                            List<Msg> history = invocation.getArgument(1);
                            calls.add(history);
                            return "普通聊天回复";
                        });
        JsonNode created = http.postForObject("/api/v1/conversations", Map.of(), JsonNode.class);
        assertThat(created.has("id")).isTrue();
        conversationId = created.path("id").asText();
        String firstRequest = UUID.randomUUID().toString();
        JsonNode first = send(Map.of("request_id", firstRequest, "content", "我叫小李"));
        assertThat(first.path("messages")).hasSize(2);
        JsonNode duplicate = send(Map.of("request_id", firstRequest, "content", "我叫小李"));
        assertThat(duplicate.path("messages")).hasSize(2);
        send(Map.of("request_id", UUID.randomUUID().toString(), "content", "我叫什么？"));
        assertThat(calls).hasSize(2);
        assertThat(calls.get(1).stream().map(Msg::getTextContent)).contains("我叫小李", "我叫什么？");
        JsonNode reloaded =
                http.getForObject("/api/v1/conversations/" + conversationId, JsonNode.class);
        assertThat(reloaded.path("messages")).hasSize(4);

        String agent = activeAgent();
        JsonNode analysis =
                send(
                        Map.of(
                                "request_id",
                                UUID.randomUUID().toString(),
                                "content",
                                "chat-integration-test: 分析新闻",
                                "agent_id",
                                agent));
        assertThat(analysis.path("messages")).hasSize(6);
        taskId = analysis.path("messages").get(5).path("task_session_id").asText();
        assertThat(taskId).isNotBlank();
        verify(coordinator, times(1)).submit(any());
        assertThat(
                        jdbc.queryForObject(
                                "SELECT input_text FROM jng_agent_session WHERE id = ?",
                                String.class,
                                taskId))
                .contains("我叫小李", "分析新闻");

        String runId =
                jdbc.queryForObject(
                        "SELECT id FROM jng_agent_run WHERE session_id = ?", String.class, taskId);
        jdbc.update(
                """
                INSERT INTO jng_agent_stage_result (id, session_id, run_id, sequence_no, stage_code,
                    stage_name, status, summary, content_markdown, data_json)
                VALUES (?, ?, ?, 1, 'report_generation', '报告', 'succeeded', 'summary', '完整分析报告：风险较低', '{}')
                """,
                UUID.randomUUID().toString(),
                taskId,
                runId);
        jdbc.update(
                "UPDATE jng_agent_session SET status = 'succeeded', output_text = '任务完成' WHERE id ="
                    + " ?",
                taskId);
        jdbc.update("UPDATE jng_agent_run SET status = 'succeeded' WHERE id = ?", runId);
        JsonNode followup =
                send(Map.of("request_id", UUID.randomUUID().toString(), "content", "解释刚才的结论"));
        assertThat(followup.path("messages")).hasSize(8);
        assertThat(calls).hasSize(3);
        assertThat(calls.get(2).stream().map(Msg::getTextContent)).contains("完整分析报告：风险较低");
        assertThat(followup.path("messages").get(7).path("agent_id").isNull()).isTrue();
    }

    @Test
    void supervisorDelegationPersistsTheWorkerAndReplaysWithOneSession() {
        List<String> previous = properties.getSuperAgentSubagentIds();
        String agent = previous.isEmpty() ? activeAgent() : previous.get(0);
        if (previous.isEmpty()) {
            properties.setSuperAgentSubagentIds(List.of(agent));
        }
        try {
            String supervisor = ChatSubagentRouter.SUPER_AGENT_ID;
            JsonNode options =
                    http.getForObject("/api/v1/conversations/agent-options", JsonNode.class);
            assertThat(options).hasSize(1);
            assertThat(options.get(0).path("id").asText()).isEqualTo(supervisor);
            when(model.generate(any(), any())).thenReturn(agent);
            conversationId =
                    http.postForObject("/api/v1/conversations", Map.of(), JsonNode.class)
                            .path("id").asText();
            Map<String, String> request =
                    Map.of(
                            "request_id", UUID.randomUUID().toString(),
                            "content", "chat-integration-test: 通过主智能体分析舆情",
                            "agent_id", supervisor);

            JsonNode messages = send(request).path("messages");

            assertThat(messages).hasSize(2);
            assertThat(messages.get(0).path("agent_id").asText()).isEqualTo(supervisor);
            JsonNode worker = messages.get(1).path("task");
            assertThat(worker.path("agent_id").asText()).isEqualTo(agent);
            assertThat(send(request).path("messages").get(1).path("task_session_id"))
                    .isEqualTo(worker.path("id"));
            verify(coordinator, times(1)).submit(any());
        } finally {
            properties.setSuperAgentSubagentIds(previous);
        }
    }

    private String activeAgent() {
        return jdbc.queryForObject(
                """
                SELECT agent.id FROM pmg_agent agent
                JOIN pmg_agent_skill_binding binding ON binding.agent_id = agent.id
                WHERE agent.status = 'active'
                  AND binding.binding_role = 'orchestrator' AND binding.enabled = TRUE
                ORDER BY agent.created_at DESC LIMIT 1
                """,
                String.class);
    }

    @Test
    void streamsAndPersistsFirstDeltaBeforeCompletionOverRealHttp() throws Exception {
        var release = new java.util.concurrent.CountDownLatch(1);
        when(model.stream(any(), any(), any()))
                .thenAnswer(
                        invocation -> {
                            java.util.function.Consumer<String> delta = invocation.getArgument(2);
                            delta.accept("第一段");
                            if (!release.await(5, java.util.concurrent.TimeUnit.SECONDS)) {
                                throw new IllegalStateException("test release timeout");
                            }
                            delta.accept("第二段");
                            return "第一段第二段";
                        });
        JsonNode created = http.postForObject("/api/v1/conversations", Map.of(), JsonNode.class);
        conversationId = created.path("id").asText();
        String requestId = UUID.randomUUID().toString();
        var request =
                java.net.http.HttpRequest.newBuilder(
                                java.net.URI.create(
                                        http.getRootUri()
                                                + "/api/v1/conversations/"
                                                + conversationId
                                                + "/messages/stream"))
                        .header("Content-Type", "application/json")
                        .timeout(java.time.Duration.ofSeconds(15))
                        .POST(
                                java.net.http.HttpRequest.BodyPublishers.ofString(
                                        "{\"request_id\":\""
                                                + requestId
                                                + "\",\"content\":\"流式验证\"}"))
                        .build();
        var response =
                java.net.http.HttpClient.newHttpClient()
                        .send(request, java.net.http.HttpResponse.BodyHandlers.ofInputStream());
        assertThat(response.statusCode()).isEqualTo(200);
        try (var lines =
                new java.io.BufferedReader(
                        new java.io.InputStreamReader(
                                response.body(), java.nio.charset.StandardCharsets.UTF_8))) {
            String line;
            boolean firstDelta = false;
            while ((line = lines.readLine()) != null) {
                if ("event: delta".equals(line)) {
                    assertThat(lines.readLine()).contains("第一段");
                    firstDelta = true;
                    break;
                }
            }
            assertThat(firstDelta).isTrue();
            assertThat(
                            jdbc.queryForObject(
                                    """
                                    SELECT content FROM jng_chat_message
                                    WHERE conversation_id = ? AND role = 'assistant'
                                    """,
                                    String.class,
                                    conversationId))
                    .isEqualTo("第一段");
            release.countDown();
            StringBuilder remaining = new StringBuilder();
            while ((line = lines.readLine()) != null) {
                remaining.append(line);
            }
            assertThat(remaining).contains("第二段", "event: complete");
        } finally {
            release.countDown();
        }
        assertThat(
                        jdbc.queryForObject(
                                """
                                SELECT content FROM jng_chat_message WHERE conversation_id = ? AND role = 'assistant'
                                """,
                                String.class,
                                conversationId))
                .isEqualTo("第一段第二段");
        assertThat(
                        jdbc.queryForObject(
                                """
                                SELECT status FROM jng_chat_message WHERE conversation_id = ? AND role = 'assistant'
                                """,
                                String.class,
                                conversationId))
                .isEqualTo("succeeded");
    }

    @Test
    void browserDisconnectDoesNotDiscardTheGeneratedReply() throws Exception {
        var release = new java.util.concurrent.CountDownLatch(1);
        when(model.stream(any(), any(), any()))
                .thenAnswer(
                        invocation -> {
                            java.util.function.Consumer<String> delta = invocation.getArgument(2);
                            delta.accept("断线前");
                            if (!release.await(5, java.util.concurrent.TimeUnit.SECONDS)) {
                                throw new IllegalStateException("test release timeout");
                            }
                            delta.accept("断线后仍保存");
                            return "断线前断线后仍保存";
                        });
        conversationId =
                http.postForObject("/api/v1/conversations", Map.of(), JsonNode.class)
                        .path("id")
                        .asText();
        var request =
                java.net.http.HttpRequest.newBuilder(
                                java.net.URI.create(
                                        http.getRootUri()
                                                + "/api/v1/conversations/"
                                                + conversationId
                                                + "/messages/stream"))
                        .header("Content-Type", "application/json")
                        .POST(
                                java.net.http.HttpRequest.BodyPublishers.ofString(
                                        "{\"request_id\":\""
                                                + UUID.randomUUID()
                                                + "\",\"content\":\"断线验证\"}"))
                        .build();
        var response =
                java.net.http.HttpClient.newHttpClient()
                        .send(request, java.net.http.HttpResponse.BodyHandlers.ofInputStream());
        try (var lines =
                new java.io.BufferedReader(
                        new java.io.InputStreamReader(
                                response.body(), java.nio.charset.StandardCharsets.UTF_8))) {
            String line;
            while ((line = lines.readLine()) != null && !"event: delta".equals(line)) {
                // Wait for the first actual model delta, then close the client connection.
            }
            assertThat(line).isEqualTo("event: delta");
        } finally {
            release.countDown();
        }
        org.awaitility.Awaitility.await()
                .atMost(java.time.Duration.ofSeconds(5))
                .untilAsserted(
                        () -> {
                            assertThat(
                                            jdbc.queryForObject(
                                                    """
                                                    SELECT status FROM jng_chat_message
                                                    WHERE conversation_id = ? AND role = 'assistant'
                                                    """,
                                                    String.class,
                                                    conversationId))
                                    .isEqualTo("succeeded");
                            assertThat(
                                            jdbc.queryForObject(
                                                    """
                                                    SELECT content FROM jng_chat_message
                                                    WHERE conversation_id = ? AND role = 'assistant'
                                                    """,
                                                    String.class,
                                                    conversationId))
                                    .isEqualTo("断线前断线后仍保存");
                        });
    }

    private JsonNode send(Map<String, String> body) {
        var response =
                http.postForEntity(
                        "/api/v1/conversations/" + conversationId + "/messages",
                        body,
                        JsonNode.class);
        assertThat(response.getStatusCode().is2xxSuccessful())
                .withFailMessage("%s", response.getBody())
                .isTrue();
        return response.getBody();
    }
}
