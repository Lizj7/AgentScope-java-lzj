package com.agentscope.platform.runtime;

import com.agentscope.platform.config.PlatformProperties;
import com.agentscope.platform.api.dto.McpTestResult.McpToolView;
import com.agentscope.platform.runtime.RuntimeModels.McpBinding;
import io.agentscope.core.tool.Toolkit;
import io.agentscope.core.tool.mcp.McpClientBuilder;
import io.agentscope.core.tool.mcp.McpClientWrapper;
import java.nio.file.Path;
import java.time.Duration;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.springframework.core.env.Environment;
import org.springframework.stereotype.Component;

@Component
public class McpClientFactory {

    private final PlatformProperties properties;

    private final Environment environment;

    public McpClientFactory(PlatformProperties properties, Environment environment) {
        this.properties = properties;
        this.environment = environment;
    }

    public ConnectedMcps connect(List<McpBinding> bindings, Toolkit toolkit) {
        List<McpClientWrapper> clients = new ArrayList<>();
        try {
            for (McpBinding binding : bindings) {
                McpClientWrapper client = build(binding);
                clients.add(client);
                Toolkit.ToolRegistration registration = toolkit.registration().mcpClient(client);
                if (!binding.enabledTools().isEmpty()) {
                    registration.enableTools(binding.enabledTools());
                }
                registration.apply();
            }
            return new ConnectedMcps(clients);
        } catch (RuntimeException exception) {
            closeReverse(clients);
            throw exception;
        }
    }

    public List<McpToolView> testConnection(McpBinding binding) {
        McpClientWrapper client = null;
        try {
            client = build(binding);
            client.initialize().block();
            List<io.modelcontextprotocol.spec.McpSchema.Tool> tools = client.listTools().block();
            java.util.Set<String> allowlist = java.util.Set.copyOf(binding.enabledTools());
            return (tools == null ? List.<io.modelcontextprotocol.spec.McpSchema.Tool>of() : tools)
                    .stream()
                    .filter(tool -> allowlist.isEmpty() || allowlist.contains(tool.name()))
                    .map(tool -> new McpToolView(
                            tool.name(),
                            tool.description() == null ? "" : tool.description()))
                    .toList();
        } finally {
            if (client != null) {
                client.close();
            }
        }
    }

    protected McpClientWrapper build(McpBinding binding) {
        McpClientBuilder builder = McpClientBuilder.create(binding.name())
                .timeout(Duration.ofMillis((long) (binding.timeoutSeconds() * 1000)));
        if ("stdio".equals(binding.transport())) {
            if (binding.command() == null || binding.command().isBlank()) {
                throw new IllegalStateException("MCP '" + binding.name() + "' has no stdio command");
            }
            Map<String, String> childEnvironment = resolveReferences(binding.environmentReferences());
            Path pythonPath = Path.of(properties.getProjectRoot())
                    .toAbsolutePath()
                    .normalize()
                    .resolve("apps/api/src");
            String configuredPythonPath = childEnvironment.get("PYTHONPATH");
            childEnvironment.put(
                    "PYTHONPATH",
                    configuredPythonPath == null || configuredPythonPath.isBlank()
                            ? pythonPath.toString()
                            : pythonPath + java.io.File.pathSeparator + configuredPythonPath);
            builder.stdioTransport(
                    expand(binding.command()),
                    binding.arguments().stream().map(this::expand).toList(),
                    childEnvironment);
        } else if ("http".equals(binding.transport())) {
            if (binding.url() == null || binding.url().isBlank()) {
                throw new IllegalStateException("MCP '" + binding.name() + "' has no HTTP URL");
            }
            builder.streamableHttpTransport(expand(binding.url()))
                    .headers(resolveReferences(binding.headerEnvironmentReferences()));
        } else {
            throw new IllegalStateException("Unsupported MCP transport: " + binding.transport());
        }
        return builder.buildAsync().block();
    }

    private Map<String, String> resolveReferences(Map<String, String> references) {
        Map<String, String> values = new LinkedHashMap<>();
        List<String> missing = new ArrayList<>();
        references.forEach((target, source) -> {
            String value = environment.getProperty(source);
            if (value == null || value.isBlank()) {
                missing.add(source);
            } else {
                values.put(target, value);
            }
        });
        if (!missing.isEmpty()) {
            throw new IllegalStateException(
                    "Missing MCP environment variables: " + String.join(", ", missing.stream().sorted().toList()));
        }
        return values;
    }

    private String expand(String value) {
        return value.replace(
                        "{python}",
                        Path.of(properties.getLegacyPythonExecutable())
                                .toAbsolutePath().normalize().toString())
                .replace(
                        "{project_root}",
                        Path.of(properties.getProjectRoot()).toAbsolutePath().normalize().toString());
    }

    private static void closeReverse(List<McpClientWrapper> clients) {
        for (int index = clients.size() - 1; index >= 0; index--) {
            clients.get(index).close();
        }
    }

    public static final class ConnectedMcps implements AutoCloseable {

        private final List<McpClientWrapper> clients;

        private ConnectedMcps(List<McpClientWrapper> clients) {
            this.clients = List.copyOf(clients);
        }

        @Override
        public void close() {
            closeReverse(clients);
        }
    }
}
