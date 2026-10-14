package com.agentscope.platform.runtime;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.agentscope.platform.config.PlatformProperties;
import com.agentscope.platform.runtime.RuntimeModels.McpBinding;

import io.agentscope.core.tool.mcp.McpClientWrapper;
import io.modelcontextprotocol.spec.McpSchema;

import org.junit.jupiter.api.Test;
import org.springframework.core.env.Environment;

import reactor.core.publisher.Mono;

import java.util.List;
import java.util.Map;

class McpClientFactoryTest {

    @Test
    void shouldReturnAllowedToolsAndCloseClientAfterSuccess() {
        McpClientWrapper client = mock(McpClientWrapper.class);
        when(client.initialize()).thenReturn(Mono.empty());
        when(client.listTools())
                .thenReturn(
                        Mono.just(
                                List.of(
                                        tool("allowed", "Allowed tool"),
                                        tool("hidden", "Hidden tool"))));
        McpClientFactory factory = factory(client);

        assertThat(factory.testConnection(binding(List.of("allowed"))))
                .extracting(tool -> tool.name())
                .containsExactly("allowed");
        verify(client).close();
    }

    @Test
    void shouldCloseClientWhenListingToolsFails() {
        McpClientWrapper client = mock(McpClientWrapper.class);
        when(client.initialize()).thenReturn(Mono.empty());
        when(client.listTools()).thenReturn(Mono.error(new IllegalStateException("failed")));
        McpClientFactory factory = factory(client);

        assertThatThrownBy(() -> factory.testConnection(binding(List.of())))
                .isInstanceOf(RuntimeException.class);
        verify(client).close();
    }

    @Test
    void shouldCloseClientWhenInitializationFails() {
        McpClientWrapper client = mock(McpClientWrapper.class);
        when(client.initialize()).thenReturn(Mono.error(new IllegalStateException("failed")));
        McpClientFactory factory = factory(client);

        assertThatThrownBy(() -> factory.testConnection(binding(List.of())))
                .isInstanceOf(RuntimeException.class);
        verify(client).close();
    }

    @Test
    void shouldRejectRemovedPythonPlaceholder() {
        McpClientFactory factory =
                new McpClientFactory(new PlatformProperties(), mock(Environment.class));
        McpBinding pythonBinding =
                new McpBinding(
                        "server-1",
                        "legacy",
                        "stdio",
                        "{python}",
                        List.of("-m", "legacy.server"),
                        null,
                        null,
                        Map.of(),
                        Map.of(),
                        List.of(),
                        30.0);

        assertThatThrownBy(() -> factory.build(pythonBinding))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("不支持 MCP 占位符 {python}");
    }

    private McpClientFactory factory(McpClientWrapper client) {
        return new McpClientFactory(new PlatformProperties(), mock(Environment.class)) {
            @Override
            protected McpClientWrapper build(McpBinding ignored) {
                return client;
            }
        };
    }

    private McpBinding binding(List<String> tools) {
        return new McpBinding(
                "server-1",
                "server",
                "stdio",
                "java",
                List.of(),
                null,
                null,
                Map.of(),
                Map.of(),
                tools,
                30.0);
    }

    private McpSchema.Tool tool(String name, String description) {
        return McpSchema.Tool.builder().name(name).description(description).build();
    }
}
