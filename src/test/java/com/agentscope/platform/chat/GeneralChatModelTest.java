package com.agentscope.platform.chat;

import static org.assertj.core.api.Assertions.assertThat;

import com.agentscope.platform.config.PlatformProperties;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.sun.net.httpserver.HttpServer;

import io.agentscope.core.message.MsgRole;

import org.junit.jupiter.api.Test;

import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;

class GeneralChatModelTest {

    @Test
    void sendsPriorTurnsToConfiguredGatewayWithoutTools() throws Exception {
        ObjectMapper mapper = new ObjectMapper();
        List<JsonNode> requests = new CopyOnWriteArrayList<>();
        HttpServer server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        server.createContext(
                "/v1/chat/completions",
                exchange -> {
                    try (exchange) {
                        requests.add(mapper.readTree(exchange.getRequestBody()));
                        byte[] body =
                                """
                                {"id":"reply","object":"chat.completion","created":1,"model":"selected-model",
                                 "choices":[{"index":0,"message":{"role":"assistant","content":"你叫小李。"},
                                 "finish_reason":"stop"}]}
                                """
                                        .getBytes(StandardCharsets.UTF_8);
                        exchange.getResponseHeaders().add("Content-Type", "application/json");
                        exchange.sendResponseHeaders(200, body.length);
                        exchange.getResponseBody().write(body);
                    }
                });
        server.start();
        try {
            PlatformProperties properties = new PlatformProperties();
            properties.setLlmApiKey("test-key");
            properties.setLlmBaseUrl("http://127.0.0.1:" + server.getAddress().getPort() + "/v1");
            String reply =
                    new GeneralChatModel(properties)
                            .generate(
                                    "selected-model",
                                    List.of(
                                            ChatContextAssembler.msg(MsgRole.SYSTEM, "通用助手"),
                                            ChatContextAssembler.msg(MsgRole.USER, "我叫小李"),
                                            ChatContextAssembler.msg(MsgRole.ASSISTANT, "你好小李"),
                                            ChatContextAssembler.msg(MsgRole.USER, "我叫什么？")));
            assertThat(reply).isEqualTo("你叫小李。");
            assertThat(requests).hasSize(1);
            JsonNode request = requests.get(0);
            assertThat(request.path("model").asText()).isEqualTo("selected-model");
            assertThat(request.path("messages")).hasSize(4);
            assertThat(request.path("messages").get(1).path("content").asText()).isEqualTo("我叫小李");
            assertThat(request.path("tools").isMissingNode() || request.path("tools").isEmpty())
                    .isTrue();
        } finally {
            server.stop(0);
        }
    }

    @Test
    void receivesRealGatewayDeltasBeforeTheProviderFinishes() throws Exception {
        ObjectMapper mapper = new ObjectMapper();
        var observed = new java.util.concurrent.CountDownLatch(1);
        var deliveredEarly = new java.util.concurrent.atomic.AtomicBoolean();
        List<String> deltas = new CopyOnWriteArrayList<>();
        HttpServer server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        server.createContext(
                "/v1/chat/completions",
                exchange -> {
                    try (exchange) {
                        JsonNode request = mapper.readTree(exchange.getRequestBody());
                        assertThat(request.path("stream").asBoolean()).isTrue();
                        exchange.getResponseHeaders().add("Content-Type", "text/event-stream");
                        exchange.sendResponseHeaders(200, 0);
                        String prefix =
                                "data:"
                                    + " {\"id\":\"r\",\"object\":\"chat.completion.chunk\",\"created\":1,"
                                    + "\"model\":\"selected-model\",\"choices\":[{\"index\":" +
                                            "0,\"delta\":{\"content\":\"";
                        String suffix = "\"},\"finish_reason\":null}]}\n\n";
                        exchange.getResponseBody()
                                .write((prefix + "第一段" + suffix).getBytes(StandardCharsets.UTF_8));
                        exchange.getResponseBody().flush();
                        try {
                            deliveredEarly.set(
                                    observed.await(5, java.util.concurrent.TimeUnit.SECONDS));
                        } catch (InterruptedException exception) {
                            Thread.currentThread().interrupt();
                        }
                        exchange.getResponseBody()
                                .write(
                                        (prefix + "第二段" + suffix + "data: [DONE]\n\n")
                                                .getBytes(StandardCharsets.UTF_8));
                    }
                });
        server.start();
        try {
            PlatformProperties properties = new PlatformProperties();
            properties.setLlmApiKey("test-key");
            properties.setLlmBaseUrl("http://127.0.0.1:" + server.getAddress().getPort() + "/v1");
            String output =
                    new GeneralChatModel(properties)
                            .stream(
                                    "selected-model",
                                    List.of(ChatContextAssembler.msg(MsgRole.USER, "hello")),
                                    text -> {
                                        deltas.add(text);
                                        observed.countDown();
                                    });
            assertThat(deliveredEarly).isTrue();
            assertThat(deltas).containsExactly("第一段", "第二段");
            assertThat(output).isEqualTo("第一段第二段");
        } finally {
            server.stop(0);
        }
    }
}
