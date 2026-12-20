package com.hzbank.risk.newsagent.runtime;

import com.hzbank.risk.newsagent.util.LogSupport;

import com.hzbank.risk.newsagent.util.MdcUtils;

import com.hzbank.risk.newsagent.common.platform.constant.ErrorMessages;
import com.hzbank.risk.newsagent.common.platform.constant.McpTransports;
import com.hzbank.risk.newsagent.common.platform.constant.RuntimeLimits;
import com.hzbank.risk.newsagent.config.platform.PlatformProperties;
import com.hzbank.risk.newsagent.dto.platform.McpTestResult.McpToolView;
import com.hzbank.risk.newsagent.runtime.RuntimeModels.McpBinding;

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
@lombok.extern.slf4j.Slf4j
public class McpClientFactory {

    /** HTTP 请求头：用户对话会话 ID（jng_chat_conversation），直连 /sessions 接口与 debug run 为空。 */
    public static final String HEADER_CONVERSATION_ID = "X-Conversation-Id";

    /** HTTP 请求头：智能体任务会话 ID（jng_agent_session）。 */
    public static final String HEADER_AGENT_SESSION_ID = "X-Agent-Session-Id";

    /** HTTP 请求头：任务执行段 ID（jng_agent_run）。 */
    public static final String HEADER_AGENT_RUN_ID = "X-Agent-Run-Id";

    private final PlatformProperties properties;

    private final Environment environment;

    /**
     * 按三级 ID 为每个 MCP 绑定建立连接并注册到 toolkit。
     *
     * <p>conversationId/sessionId/runId 经 per-request customizer 注入到每次 HTTP 请求头，
     * 供平台侧 {@code McpToolInvokeAspect} 留痕落库；三值在该 run 生命周期内恒定（闭包捕获 final 变量）。
     */
    public ConnectedMcps connect(
            List<McpBinding> bindings,
            Toolkit toolkit,
            String conversationId,
            String sessionId,
            String runId) {
        List<McpClientWrapper> clients = new ArrayList<>();
        try {
            for (McpBinding binding : bindings) {
                long startNanos = System.nanoTime();
                try {
                    McpClientWrapper client = build(binding, conversationId, sessionId, runId);
                    clients.add(client);
                    Toolkit.ToolRegistration registration = toolkit.registration().mcpClient(client);
                    if (!binding.enabledTools().isEmpty()) {
                        registration.enableTools(binding.enabledTools());
                    }
                    registration.apply();
                } catch (RuntimeException failure) {
                    // 只记录服务名、传输类型与脱敏后的异常摘要，不输出 URL 凭据、请求头或环境变量值
                    log.error("[MCP] 连接外部工具服务失败 server={} transport={} costMs={} error={}",
                            binding.name(), binding.transport(), LogSupport.costMs(startNanos),
                            LogSupport.error(failure));
                    throw failure;
                }
                log.info("[MCP] 连接外部工具服务成功 server={} transport={} allowToolsCount={} costMs={}",
                        binding.name(), binding.transport(), binding.enabledTools().size(),
                        LogSupport.costMs(startNanos));
            }
            return new ConnectedMcps(clients);
        } catch (RuntimeException exception) {
            closeReverse(clients);
            throw exception;
        }
    }

    /** 处理 testConnection 对应的业务逻辑。测试连接无会话上下文，不注入三级 ID 请求头。 */
    public List<McpToolView> testConnection(McpBinding binding) {
        McpClientWrapper client = null;
        try {
            client = build(binding, null, null, null);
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

    /** 处理 build 对应的业务逻辑。HTTP 分支追加 per-request customizer 注入三级 ID 请求头。 */
    protected McpClientWrapper build(
            McpBinding binding, String conversationId, String sessionId, String runId) {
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
            // 客户端回调可能运行在 SDK 自有线程，建连时固定本次运行的追踪标识。
            String trace = MdcUtils.getTraceId() == null ? MdcUtils.newTraceId() : MdcUtils.getTraceId();
            String span = MdcUtils.getSpanId() == null ? MdcUtils.newSpanId() : MdcUtils.getSpanId();
            builder.streamableHttpTransport(expand(binding.url()))
                    .headers(resolveReferences(binding.headerEnvironmentReferences()))
                    // per-request 动态注入三级 ID：customizer 闭包直接捕获 final 参数，
                    // 不依赖 ThreadLocal，并发 run 各自持有独立 client 互不串号。
                    // 注：header 仅作用于 agent→MCP server 这一跳；外部 MCP server 回调平台 REST 时
                    // 不会透传该 header，故留痕主通道为 tool arguments 中的 sessionId（见 system prompt），
                    // 此处 header 保留供直连场景使用。
                    .httpRequestCustomizer(
                            (reqBuilder, method, uri, body, ctx) -> {
                                reqBuilder.setHeader("traceparent", MdcUtils.getTraceparent(trace, span));
                                reqBuilder.setHeader("X-B3-TraceId", trace);
                                reqBuilder.setHeader("X-B3-SpanId", span);
                                reqBuilder.setHeader("X-B3-Sampled", "1");
                                if (conversationId != null) {
                                    reqBuilder.header(HEADER_CONVERSATION_ID, conversationId);
                                }
                                if (sessionId != null) {
                                    reqBuilder.header(HEADER_AGENT_SESSION_ID, sessionId);
                                }
                                if (runId != null) {
                                    reqBuilder.header(HEADER_AGENT_RUN_ID, runId);
                                }
                            });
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
