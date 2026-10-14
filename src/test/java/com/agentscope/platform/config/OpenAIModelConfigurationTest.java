package com.agentscope.platform.config;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.sun.net.httpserver.HttpServer;

import io.agentscope.core.message.Msg;
import io.agentscope.core.message.MsgRole;
import io.agentscope.core.message.ToolUseBlock;
import io.agentscope.core.model.GenerateOptions;
import io.agentscope.core.model.ToolSchema;

import org.junit.jupiter.api.Test;

import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CopyOnWriteArrayList;

class OpenAIModelConfigurationTest {

    @Test
    void shouldPreserveLegacyDefaultsAndNeverSendLegacyKeyToCustomGateway() {
        PlatformProperties properties = new PlatformProperties();
        properties.setDeepseekApiKey("legacy-secret");
        assertThat(properties.getLlmBaseUrl()).isEqualTo("https://api.deepseek.com");
        assertThat(properties.getLlmModel()).isEqualTo("deepseek-chat");
        assertThat(properties.getLlmFormat()).isEqualTo("openai");
        assertThat(properties.isModelConfigured()).isTrue();
        properties.setLlmBaseUrl("http://gateway.internal/v1");
        assertThat(properties.getLlmFormat()).isEqualTo("openai");
        assertThat(properties.isModelConfigured()).isFalse();
        assertThatThrownBy(() -> OpenAIModelFactory.create(properties, "model-a", 0.2, false))
                .isInstanceOf(IllegalStateException.class);
        properties.setLlmApiKey("gateway-secret");
        properties.setLlmModel("model-default");
        assertThat(properties.getLlmApiKey()).isEqualTo("gateway-secret");
        assertThat(OpenAIModelFactory.create(properties, "", 0.2, false).getModelName())
                .isEqualTo("model-default");
    }

    @Test
    void shouldRouteModelNamesAndToolCallsThroughConfiguredOpenAIEndpoint() throws Exception {
        ObjectMapper mapper = new ObjectMapper();
        List<JsonNode> requests = new CopyOnWriteArrayList<>();
        List<String> authorization = new CopyOnWriteArrayList<>();
        HttpServer server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        server.createContext(
                "/v1/chat/completions",
                exchange -> {
                    try (exchange) {
                        JsonNode request = mapper.readTree(exchange.getRequestBody());
                        requests.add(request);
                        authorization.add(exchange.getRequestHeaders().getFirst("Authorization"));
                        String body;
                        if (request.path("stream").asBoolean()) {
                            exchange.getResponseHeaders().add("Content-Type", "text/event-stream");
                            body =
                                    "data:"
                                        + " {\"id\":\"test\",\"object\":\"chat.completion.chunk\",\"created\":1,"
                                        + "\"model\":\"model-b\",\"choices\":[{\"index\":0,\"delt" +
                                                "a\":{\"role\":\"assistant\",\"content\":\"ok\"},\"finis" +
                                                "h_reason\":null}]}\n\n"
                                        + "data: [DONE]\n\n";
                        } else {
                            exchange.getResponseHeaders().add("Content-Type", "application/json");
                            body =
                                    "{\"id\":\"test\",\"object\":\"chat.completion\",\"crea" +
                                            "ted\":1,\"model\":\"model-a\","
                                        + "\"choices\":[{\"index\":0,\"message\":{\"role\":\"assi" +
                                                "stant\",\"content\":null,"
                                        + "\"tool_calls\":[{\"id\":\"call-1\",\"type\":\"function\",\"function\":{"
                                        + "\"name\":\"screen_bank_credit_customers\",\"arguments\":\"{}\"}}]},"
                                        + "\"finish_reason\":\"tool_calls\"}]}";
                        }
                        byte[] bytes = body.getBytes(StandardCharsets.UTF_8);
                        exchange.sendResponseHeaders(200, bytes.length);
                        exchange.getResponseBody().write(bytes);
                    }
                });
        server.start();
        try {
            PlatformProperties properties = new PlatformProperties();
            properties.setLlmBaseUrl("http://127.0.0.1:" + server.getAddress().getPort() + "/v1");
            properties.setLlmApiKey("test-gateway-key");
            properties.setLlmModel("default-model");
            List<Msg> messages =
                    List.of(Msg.builder().role(MsgRole.USER).textContent("check").build());
            ToolSchema tool =
                    ToolSchema.builder()
                            .name("screen_bank_credit_customers")
                            .description("screen")
                            .parameters(Map.of("type", "object", "properties", Map.of()))
                            .build();
            var response =
                    OpenAIModelFactory.create(properties, "model-a", 0.2, false).stream(
                                    messages,
                                    List.of(tool),
                                    GenerateOptions.builder().stream(false).build())
                            .collectList()
                            .block(Duration.ofSeconds(10));
            assertThat(response).isNotEmpty();
            assertThat(response.get(0).getContent()).anyMatch(ToolUseBlock.class::isInstance);
            var streamed =
                    OpenAIModelFactory.create(properties, "model-b", 0.2, true).stream(
                                    messages,
                                    List.of(),
                                    GenerateOptions.builder().stream(true).build())
                            .collectList()
                            .block(Duration.ofSeconds(10));
            assertThat(streamed).isNotEmpty();
            assertThat(requests).hasSize(2);
            assertThat(requests.get(0).path("model").asText()).isEqualTo("model-a");
            assertThat(requests.get(1).path("model").asText()).isEqualTo("model-b");
            assertThat(requests.get(0).path("tools").get(0).path("function").path("name").asText())
                    .isEqualTo("screen_bank_credit_customers");
            assertThat(authorization).containsOnly("Bearer test-gateway-key");
        } finally {
            server.stop(0);
        }
    }
}
