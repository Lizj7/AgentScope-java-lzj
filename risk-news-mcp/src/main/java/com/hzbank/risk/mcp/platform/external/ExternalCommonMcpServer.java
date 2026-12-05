package com.hzbank.risk.mcp.platform.external;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.hzbank.risk.mcp.PlatformDataClient;
import io.modelcontextprotocol.server.McpServerFeatures;
import io.modelcontextprotocol.spec.McpSchema;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * 外网/本地回归测试专用通用 MCP Server，暴露为 {@code /mcp/ext-common-mcp} 端点：
 * <ul>
 *   <li>{@code ext_web_search} - 外网免 Key 公开新闻与网页检索（替代行内 {@code bd_search}）</li>
 *   <li>{@code ext_lookup_customer_by_name} - 基于本地 TiDB 宽表按客户名模糊查号（替代行内 {@code lookup_customer_by_name}）</li>
 * </ul>
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class ExternalCommonMcpServer {

    public static final String SERVER_NAME = "ext-common-mcp";

    public static final String INSTRUCTIONS =
            "External/local regression common toolset. Provides keyless public web/news search "
                    + "(ext_web_search) and local TiDB customer wide-table fuzzy lookup "
                    + "(ext_lookup_customer_by_name).";

    private static final String SESSION_ID_DESC =
            "The agent session id from <runtime-context> current_session_id, passed for invoke tracing. Optional.";

    private final PlatformDataClient client;
    private final ObjectMapper objectMapper;

    /** 返回外网通用 MCP 的全部工具定义。 */
    public List<McpServerFeatures.SyncToolSpecification> tools() {
        return List.of(extWebSearch(), extLookupCustomerByName());
    }

    /** 工具 1：外网免 Key 公开联网检索。 */
    private McpServerFeatures.SyncToolSpecification extWebSearch() {
        Map<String, Object> properties = new LinkedHashMap<>();
        properties.put("query", schemaString("Search query keywords for news or general web information."));
        properties.put(
                "recency",
                schemaStringOptional("Optional recency filter: day, week, month, or year."));
        properties.put("sessionId", schemaStringOptional(SESSION_ID_DESC));

        McpSchema.Tool tool =
                buildTool(
                        "ext_web_search",
                        "Search public news and web pages without intranet dependencies. "
                                + "Returns structured references[] with title, content, url, date, website.",
                        properties,
                        List.of("query"));

        return McpServerFeatures.SyncToolSpecification.builder()
                .tool(tool)
                .callHandler((exchange, callToolRequest) -> {
                    Map<String, Object> arguments = callToolRequest.arguments();
                    try {
                        String query = requiredString(arguments, "query");
                        if (query.isBlank()) {
                            return error("query must not be blank");
                        }
                        String recency = optionalString(arguments, "recency");
                        String sessionId = optionalString(arguments, "sessionId");
                        Map<String, Object> result =
                                client.extWebSearch(query.trim(), recency, 8, sessionId);
                        return success(result);
                    } catch (Exception e) {
                        log.error("ext_web_search tool failed", e);
                        return error(e.getMessage());
                    }
                })
                .build();
    }

    /** 工具 2：本地 TiDB 宽表按客户名模糊查号。 */
    private McpServerFeatures.SyncToolSpecification extLookupCustomerByName() {
        Map<String, Object> properties = new LinkedHashMap<>();
        properties.put(
                "keyword",
                schemaString("Customer name keyword or customer code to fuzzy-match against local TiDB snapshot."));
        properties.put("sessionId", schemaStringOptional(SESSION_ID_DESC));

        McpSchema.Tool tool =
                buildTool(
                        "ext_lookup_customer_by_name",
                        "Fuzzy search customers by name in local TiDB bsg_news_cust_profile_snapshot "
                                + "and return matching customer_no, customer_name, customer_type, industry_agg.",
                        properties,
                        List.of("keyword"));

        return McpServerFeatures.SyncToolSpecification.builder()
                .tool(tool)
                .callHandler((exchange, callToolRequest) -> {
                    Map<String, Object> arguments = callToolRequest.arguments();
                    try {
                        String keyword = requiredString(arguments, "keyword");
                        if (keyword.isBlank()) {
                            return error("keyword must not be blank");
                        }
                        String sessionId = optionalString(arguments, "sessionId");
                        Map<String, Object> result =
                                client.extSearchCustomerByName(keyword.trim(), sessionId);
                        return success(result);
                    } catch (Exception e) {
                        log.error("ext_lookup_customer_by_name tool failed", e);
                        return error(e.getMessage());
                    }
                })
                .build();
    }

    private static Map<String, Object> schemaString(String description) {
        return Map.of("type", "string", "description", description);
    }

    private static Map<String, Object> schemaStringOptional(String description) {
        Map<String, Object> schema = new LinkedHashMap<>();
        schema.put("type", "string");
        schema.put("description", description);
        return schema;
    }

    private static McpSchema.Tool buildTool(
            String name,
            String description,
            Map<String, Object> properties,
            List<String> required) {
        McpSchema.ToolAnnotations readOnly =
                new McpSchema.ToolAnnotations(null, true, false, true, null, null);
        return McpSchema.Tool.builder()
                .name(name)
                .description(description)
                .inputSchema(
                        new McpSchema.JsonSchema("object", properties, required, false, null, null))
                .outputSchema(Map.of("type", "object", "additionalProperties", true))
                .annotations(readOnly)
                .build();
    }

    private static String requiredString(Map<String, Object> arguments, String name) {
        Object value = arguments.get(name);
        if (!(value instanceof String text)) {
            throw new IllegalArgumentException("Argument '" + name + "' must be a string.");
        }
        return text;
    }

    private static String optionalString(Map<String, Object> arguments, String name) {
        Object value = arguments.get(name);
        if (value == null) {
            return null;
        }
        if (!(value instanceof String text)) {
            throw new IllegalArgumentException("Argument '" + name + "' must be a string.");
        }
        return text;
    }

    private McpSchema.CallToolResult success(Object value) {
        try {
            return McpSchema.CallToolResult.builder()
                    .structuredContent(objectMapper.convertValue(value, Object.class))
                    .addTextContent(objectMapper.writeValueAsString(value))
                    .isError(false)
                    .build();
        } catch (JsonProcessingException e) {
            throw new IllegalStateException("Failed to serialize MCP tool result", e);
        }
    }

    private McpSchema.CallToolResult error(String message) {
        return McpSchema.CallToolResult.builder()
                .isError(true)
                .addTextContent(message != null ? message : "Unknown error")
                .build();
    }
}
