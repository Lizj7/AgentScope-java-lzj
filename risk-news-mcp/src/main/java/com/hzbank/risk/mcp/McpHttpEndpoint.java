package com.hzbank.risk.mcp;

import com.hzbank.risk.mcp.common.constant.RuntimeLimits;

import io.modelcontextprotocol.json.McpJsonMapper;
import io.modelcontextprotocol.server.McpServer;
import io.modelcontextprotocol.server.McpServerFeatures;
import io.modelcontextprotocol.server.McpSyncServer;
import io.modelcontextprotocol.server.transport.HttpServletStreamableServerTransportProvider;

import org.springframework.boot.web.servlet.ServletRegistrationBean;

import java.time.Duration;
import java.util.List;

/** Owns both protocol server and servlet so Spring closes all MCP sessions on shutdown. */
public final class McpHttpEndpoint
        extends ServletRegistrationBean<HttpServletStreamableServerTransportProvider>
        implements AutoCloseable {

    private final McpSyncServer server;

    /** 创建业务对象并返回处理结果。 */
    public McpHttpEndpoint(
            String name,
            String instructions,
            List<McpServerFeatures.SyncToolSpecification> tools,
            McpJsonMapper mapper,
            Duration requestTimeout) {
        String path = "/mcp/" + name;
        HttpServletStreamableServerTransportProvider transport =
                HttpServletStreamableServerTransportProvider.builder()
                        .jsonMapper(mapper)
                        .mcpEndpoint(path)
                        .keepAliveInterval(Duration.ofSeconds(RuntimeLimits.MCP_KEEP_ALIVE_SECONDS))
                        .build();
        server =
                McpServer.sync(transport)
                        .jsonMapper(mapper)
                        .serverInfo(name, "1.0.0")
                        .instructions(instructions)
                        .requestTimeout(requestTimeout)
                        .tools(tools)
                        .build();
        setServlet(transport);
        addUrlMappings(path);
        setName(name + "-mcp");
        setAsyncSupported(true);
        setLoadOnStartup(1);
    }

    /** 处理 close 对应的业务逻辑。 */
    @Override
    public void close() {
        server.closeGracefully();
    }
}
