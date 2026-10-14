package com.agentscope.platform.mcp;

import com.agentscope.mcp.McpStdioConfiguration;
import com.agentscope.platform.common.constant.ErrorMessages;
import com.agentscope.platform.mcp.business.BusinessFundRelationMcpServer;
import com.agentscope.platform.mcp.customer.CustomerRelationMcpServer;
import com.agentscope.platform.mcp.exposure.RiskExposureMcpServer;
import com.fasterxml.jackson.databind.ObjectMapper;

import io.modelcontextprotocol.json.jackson.JacksonMcpJsonMapper;
import io.modelcontextprotocol.server.McpServer;
import io.modelcontextprotocol.server.McpSyncServer;
import io.modelcontextprotocol.server.transport.StdioServerTransportProvider;

import org.springframework.boot.Banner;
import org.springframework.boot.WebApplicationType;
import org.springframework.boot.builder.SpringApplicationBuilder;
import org.springframework.context.ConfigurableApplicationContext;
import org.springframework.context.event.ContextClosedEvent;

import java.io.InputStream;
import java.io.OutputStream;
import java.io.PrintStream;
import java.nio.charset.StandardCharsets;
import java.util.Arrays;
import java.util.Optional;

/** McpServerLauncher 类型，封装当前模块的数据与行为。 */
public final class McpServerLauncher {

    private static final String MODE_ARGUMENT = "--platform.mcp-server=";

    /** 创建业务对象并返回处理结果。 */
    private McpServerLauncher() {}

    /** 处理 mode 对应的业务逻辑。 */
    public static Optional<String> mode(String[] arguments) {
        return Arrays.stream(arguments)
                .filter(argument -> argument.startsWith(MODE_ARGUMENT))
                .map(argument -> argument.substring(MODE_ARGUMENT.length()))
                .findFirst();
    }

    /** 处理 run 对应的业务逻辑。 */
    public static void run(
            String mode,
            String[] arguments,
            InputStream protocolInput,
            OutputStream protocolOutput) {
        if (!mode.equals("customer-relations")
                && !mode.equals("business-fund-relations")
                && !mode.equals("risk-exposures")) {
            throw new IllegalArgumentException(ErrorMessages.UNKNOWN_BUSINESS_MCP_SERVER + mode);
        }
        System.setOut(new PrintStream(System.err, true, StandardCharsets.UTF_8));
        ConfigurableApplicationContext context =
                new SpringApplicationBuilder(McpStdioConfiguration.class)
                        .web(WebApplicationType.NONE)
                        .properties("spring.config.name=application-mcp")
                        .bannerMode(Banner.Mode.OFF)
                        .logStartupInfo(false)
                        .run(arguments);
        ObjectMapper objectMapper = context.getBean(ObjectMapper.class);
        JacksonMcpJsonMapper jsonMapper = new JacksonMcpJsonMapper(objectMapper);
        StdioServerTransportProvider transport =
                new StdioServerTransportProvider(jsonMapper, protocolInput, protocolOutput);
        McpSyncServer server =
                switch (mode) {
                    case "customer-relations" -> customerRelations(context, transport);
                    case "business-fund-relations" -> businessFundRelations(context, transport);
                    case "risk-exposures" -> riskExposures(context, transport);
                    default ->
                            throw new IllegalStateException(
                                    ErrorMessages.VALIDATED_MCP_SERVER_MODE_IS_UNAVAILABLE);
                };
        context.addApplicationListener((ContextClosedEvent event) -> server.closeGracefully());
    }

    /** 处理 businessFundRelations 对应的业务逻辑。 */
    private static McpSyncServer businessFundRelations(
            ConfigurableApplicationContext context, StdioServerTransportProvider transport) {
        BusinessFundRelationMcpServer server = context.getBean(BusinessFundRelationMcpServer.class);
        return McpServer.sync(transport)
                .serverInfo(BusinessFundRelationMcpServer.SERVER_NAME, "1.0.0")
                .instructions(BusinessFundRelationMcpServer.INSTRUCTIONS)
                .tools(server.tools())
                .build();
    }

    /** 处理 customerRelations 对应的业务逻辑。 */
    private static McpSyncServer customerRelations(
            ConfigurableApplicationContext context, StdioServerTransportProvider transport) {
        CustomerRelationMcpServer server = context.getBean(CustomerRelationMcpServer.class);
        return McpServer.sync(transport)
                .serverInfo(CustomerRelationMcpServer.SERVER_NAME, "1.0.0")
                .instructions(CustomerRelationMcpServer.INSTRUCTIONS)
                .tools(server.tools())
                .build();
    }

    /** 处理 riskExposures 对应的业务逻辑。 */
    private static McpSyncServer riskExposures(
            ConfigurableApplicationContext context, StdioServerTransportProvider transport) {
        RiskExposureMcpServer server = context.getBean(RiskExposureMcpServer.class);
        return McpServer.sync(transport)
                .serverInfo(RiskExposureMcpServer.SERVER_NAME, "1.0.0")
                .instructions(RiskExposureMcpServer.INSTRUCTIONS)
                .tools(server.tools())
                .build();
    }
}
