package com.agentscope.platform.runtime;

import com.agentscope.platform.common.constant.ErrorMessages;
import com.agentscope.platform.common.constant.McpTransports;
import com.agentscope.platform.common.constant.RuntimeLimits;
import com.agentscope.platform.config.PlatformProperties;
import com.agentscope.platform.dto.McpTestResult.McpToolView;
import com.agentscope.platform.runtime.RuntimeModels.McpBinding;

import io.agentscope.core.tool.Toolkit;
import io.agentscope.core.tool.mcp.McpClientBuilder;
import io.agentscope.core.tool.mcp.McpClientWrapper;

import org.springframework.core.env.Environment;
import org.springframework.stereotype.Component;

import java.nio.file.Path;
import java.time.Duration;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** McpClientFactory 类型，封装当前模块的数据与行为。 */
@Component
@lombok.RequiredArgsConstructor
public class McpClientFactory {

    private final PlatformProperties properties;

    private final Environment environment;

    /** 处理 connect 对应的业务逻辑。 */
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

    /** 处理 testConnection 对应的业务逻辑。 */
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
                            .map(
                                    tool ->
                                            new McpToolView(
                                                    tool.name(),
                                                    tool.description() == null
                                                            ? ""
                                                            : tool.description()))
                            .toList();
        } finally {
            if (client != null) {
                client.close();
            }
        }
    }

    /** 处理 build 对应的业务逻辑。 */
    protected McpClientWrapper build(McpBinding binding) {
        McpClientBuilder builder =
                McpClientBuilder.create(binding.name())
                        .timeout(
                                Duration.ofMillis(
                                        (long)
                                                (binding.timeoutSeconds()
                                                        * RuntimeLimits.MILLIS_PER_SECOND)));
        if (McpTransports.STDIO.equals(binding.transport())) {
            if (binding.command() == null || binding.command().isBlank()) {
                throw new IllegalStateException(
                        ErrorMessages.MCP + binding.name() + ErrorMessages.HAS_NO_STDIO_COMMAND);
            }
            Map<String, String> childEnvironment = stdioEnvironment(binding);
            builder.stdioTransport(
                    expand(binding.command()),
                    binding.arguments().stream().map(this::expand).toList(),
                    childEnvironment);
        } else if (McpTransports.HTTP.equals(binding.transport())) {
            if (binding.url() == null || binding.url().isBlank()) {
                throw new IllegalStateException(
                        ErrorMessages.MCP + binding.name() + ErrorMessages.HAS_NO_HTTP_URL);
            }
            builder.streamableHttpTransport(expand(binding.url()))
                    .headers(resolveReferences(binding.headerEnvironmentReferences()));
        } else {
            throw new IllegalStateException(
                    ErrorMessages.UNSUPPORTED_MCP_TRANSPORT + binding.transport());
        }
        return builder.buildAsync().block();
    }

    /** 处理 stdioEnvironment 对应的业务逻辑。 */
    private Map<String, String> stdioEnvironment(McpBinding binding) {
        boolean businessMcp =
                binding.arguments().stream()
                        .anyMatch(
                                argument ->
                                        List.of(
                                                        "--platform.mcp-server=customer-relations",
                                                        "--platform.mcp-server=business-fund-relations",
                                                        "--platform.mcp-server=risk-exposures")
                                                .contains(argument));
        if (!businessMcp) {
            return resolveReferences(binding.environmentReferences());
        }
        // Old immutable snapshots reference database variables. The current adapter needs only the
        // data API.
        Map<String, String> references = new LinkedHashMap<>(binding.environmentReferences());
        references.keySet().removeIf(key -> key.startsWith("TIDB_"));
        Map<String, String> values = resolveReferences(references);
        String host = environment.getProperty("server.address", "127.0.0.1");
        if ("0.0.0.0".equals(host) || "::".equals(host)) {
            host = "127.0.0.1";
        }
        if (host.contains(":")) {
            host = "[" + host + "]";
        }
        String port =
                environment.getProperty(
                        "local.server.port", environment.getProperty("server.port", "8000"));
        values.put(
                "MCP_PLATFORM_BASE_URL",
                environment.getProperty("MCP_PLATFORM_BASE_URL", "http://" + host + ":" + port));
        String token =
                environment.getProperty(
                        "platform.data-api.token",
                        environment.getProperty("PLATFORM_DATA_API_TOKEN", ""));
        if (token.isBlank()) {
            throw new IllegalStateException(
                    ErrorMessages.MISSING_MCP_ENVIRONMENT_VARIABLES_PLATFORM_DATA_API_TOKEN);
        }
        values.put("MCP_PLATFORM_DATA_TOKEN", token);
        return values;
    }

    /** 解析资源或业务标识对应的内容。 */
    private Map<String, String> resolveReferences(Map<String, String> references) {
        Map<String, String> values = new LinkedHashMap<>();
        List<String> missing = new ArrayList<>();
        references.forEach(
                (target, source) -> {
                    String value = environment.getProperty(source);
                    if (value == null || value.isBlank()) {
                        missing.add(source);
                    } else {
                        values.put(target, value);
                    }
                });
        if (!missing.isEmpty()) {
            throw new IllegalStateException(
                    ErrorMessages.MISSING_MCP_ENVIRONMENT_VARIABLES
                            + String.join(", ", missing.stream().sorted().toList()));
        }
        return values;
    }

    /** 处理 expand 对应的业务逻辑。 */
    private String expand(String value) {
        if (value.contains("{python}")) {
            throw new IllegalStateException(ErrorMessages.PYTHON_MCP_PLACEHOLDER_UNSUPPORTED);
        }
        return value.replace(
                        "{java}",
                        Path.of(System.getProperty("java.home"), "bin", "java")
                                .toAbsolutePath()
                                .normalize()
                                .toString())
                .replace("{application_root}", applicationRoot().toString())
                .replace("{application_jar}", applicationJar().toString());
    }

    /** 处理 applicationRoot 对应的业务逻辑。 */
    private Path applicationRoot() {
        return Path.of(properties.getApplicationRoot()).toAbsolutePath().normalize();
    }

    /** 处理 applicationJar 对应的业务逻辑。 */
    private Path applicationJar() {
        Path configured = Path.of(properties.getApplicationJar());
        return (configured.isAbsolute() ? configured : applicationRoot().resolve(configured))
                .normalize();
    }

    /** 处理 closeReverse 对应的业务逻辑。 */
    private static void closeReverse(List<McpClientWrapper> clients) {
        for (int index = clients.size() - 1; index >= 0; index--) {
            clients.get(index).close();
        }
    }

    /** ConnectedMcps 类型，封装当前模块的数据与行为。 */
    public static final class ConnectedMcps implements AutoCloseable {

        private final List<McpClientWrapper> clients;

        /** 创建业务对象并返回处理结果。 */
        private ConnectedMcps(List<McpClientWrapper> clients) {
            this.clients = List.copyOf(clients);
        }

        /** 处理 close 对应的业务逻辑。 */
        @Override
        public void close() {
            closeReverse(clients);
        }
    }
}
