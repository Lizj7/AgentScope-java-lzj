package com.hzbank.risk.mcp.platform.common;

import com.hzbank.risk.mcp.PlatformDataClient;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;

import io.modelcontextprotocol.server.McpServerFeatures;
import io.modelcontextprotocol.spec.McpSchema;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * 风险通用 MCP Server
 * <p>
 * 封装百度千帆AI智能搜索、客户名模糊检索与AIGC风险问答，暴露为 /mcp/risk-common-mcp 端点：
 * <ul>
 *   <li>bd_search - 百度千帆AI智能搜索召回网页</li>
 *   <li>lookup_customer_by_name - 客户名模糊检索客户号</li>
 *   <li>risk_qa_ask - AIGC风险问答（上游 SSE 长连接，单次耗时最长可达 2 分钟）</li>
 *   <li>image_recognize - AIGC图像识别（Base64图片解码后执行AIGC识别）</li>
 * </ul>
 * 关联图谱查询、客户舆情排查宽表与舆情排查报表落库（news_save_data）已归入 {@link
 * com.hzbank.risk.mcp.platform.opinion.PublicOpinionAnalyzerMcpServer}
 * （/mcp/public-opinion-analyzer）。
 *
 * @author cbow
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class RiskCommonMcpServer {

    public static final String SERVER_NAME = "risk-common-mcp";

    /** sessionId 参数统一描述：来自 <runtime-context> current_session_id，用于调用留痕溯源。 */
    private static final String SESSION_ID_DESC =
            "The agent session id from <runtime-context> current_session_id, passed for invoke tracing. Optional.";

    public static final String INSTRUCTIONS =
            "Risk common toolset. Provides Baidu Qianfan AI-powered web search for "
                    + "recalling relevant pages, customer name-to-code lookup via internal fuzzy search, "
                    + "AIGC risk Q&A (risk_qa_ask), and AIGC image recognition (image_recognize).";

    private final PlatformDataClient client;
    private final ObjectMapper objectMapper;

    /**
     * 返回所有工具定义
     */
    public List<McpServerFeatures.SyncToolSpecification> tools() {
        return List.of(bdSearch(), lookupCustomerByName(), riskQaAsk(), imageRecognize());
    }

    // ==================== Tool: bd_search ====================

    private McpServerFeatures.SyncToolSpecification bdSearch() {
        Map<String, Object> properties = new LinkedHashMap<>();
        properties.put("query", schemaString("Search query text to recall web pages."));
        properties.put(
                "sessionId",
                schemaStringOptional(SESSION_ID_DESC));

        McpSchema.Tool tool =
                buildTool(
                        "bd_search",
                        "Search the web via Baidu AI engine and return relevant page results.",
                        properties,
                        List.of("query"));

        return McpServerFeatures.SyncToolSpecification.builder()
                .tool(tool)
                .callHandler((exchange, callToolRequest) -> {
                    Map<String, Object> arguments = callToolRequest.arguments();
                    try {
                        String query = requiredString(arguments, "query");
                        String sessionId = optionalString(arguments, "sessionId");

                        // 平台侧 BdSearchMcpRequest 仅接受 params.messages[].content 与 sessionId，
                        // 准入约定字段（productNo、appId 等）由服务端统一填充。
                        Map<String, Object> body = new LinkedHashMap<>();
                        body.put("params", Map.of("messages", List.of(Map.of("content", query))));
                        putIfNotNull(body, "sessionId", sessionId);

                        Map<String, Object> result = client.bdSearch(body);
                        return success(result);
                    } catch (Exception e) {
                        log.error("bd_search tool failed", e);
                        return error(e.getMessage());
                    }
                })
                .build();
    }

    // ==================== Tool: lookup_customer_by_name ====================

    /**
     * 客户名模糊搜索 → 客户号
     * <p>
     * custType 固定不传，由远端按全部客户类型匹配。
     */
    private McpServerFeatures.SyncToolSpecification lookupCustomerByName() {
        Map<String, Object> properties = new LinkedHashMap<>();
        properties.put(
                "keyword",
                schemaString(
                        "Customer name keyword for fuzzy matching (Chinese name, short name, or customer code)."));
        properties.put("sessionId", schemaStringOptional(SESSION_ID_DESC));

        McpSchema.Tool tool =
                buildTool(
                        "lookup_customer_by_name",
                        "Fuzzy search customers by name and return their customer numbers with basic info.",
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
                        Map<String, Object> result = client.searchCustomer(keyword.trim(), sessionId);
                        return success(result);
                    } catch (Exception e) {
                        log.error("lookup_customer_by_name tool failed", e);
                        return error(e.getMessage());
                    }
                })
                .build();
    }

    // ==================== Tool: risk_qa_ask ====================

    /**
     * AIGC 风险问答：透传平台 /whiteList/mcp/riskQa/ask，返回答案文本。
     * <p>
     * 上游为 SSE 长连接流式（AIGCS001 获取会话 → AIGCQ006 问答），单次耗时最长可达 2 分钟，
     * MCP 侧 request-timeout / platform-data timeout 已同步放宽至 120s。
     */
    private McpServerFeatures.SyncToolSpecification riskQaAsk() {
        Map<String, Object> properties = new LinkedHashMap<>();
        properties.put(
                "query",
                schemaString("The question to ask the AIGC risk Q&A agent (Chinese or English)."));
        properties.put("sessionId", schemaStringOptional(SESSION_ID_DESC));

        McpSchema.Tool tool =
                buildTool(
                        "risk_qa_ask",
                        "Ask the AIGC risk Q&A agent a question and return the answer text. "
                                + "Long-running: may take up to 2 minutes.",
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
                        String sessionId = optionalString(arguments, "sessionId");
                        Map<String, Object> result = client.riskQaAsk(query.trim(), sessionId);
                        return success(result);
                    } catch (Exception e) {
                        log.error("risk_qa_ask tool failed", e);
                        return error(e.getMessage());
                    }
                })
                .build();
    }

    // ==================== Tool: image_recognize ====================

    /**
     * AIGC 图像识别：透传平台 /whiteList/mcp/imageParse/recognize，返回识别文本。
     * <p>
     * 入参 fileBase64 为 Base64 编码的图片数据（可含 data:image/xxx;base64, 前缀），
     * 由平台侧解码后调用 ImageParseService 完成 上传→获取会话→识别。
     */
    private McpServerFeatures.SyncToolSpecification imageRecognize() {
        Map<String, Object> properties = new LinkedHashMap<>();
        properties.put(
                "fileBase64",
                schemaString("Base64-encoded image data (may include data:image/xxx;base64, prefix). Required."));
        properties.put("sessionId", schemaStringOptional(SESSION_ID_DESC));

        McpSchema.Tool tool =
                buildTool(
                        "image_recognize",
                        "Recognize text in an image via AIGC and return the recognized text. "
                                + "Long-running: may take up to 30 seconds.",
                        properties,
                        List.of("fileBase64"));

        return McpServerFeatures.SyncToolSpecification.builder()
                .tool(tool)
                .callHandler((exchange, callToolRequest) -> {
                    Map<String, Object> arguments = callToolRequest.arguments();
                    try {
                        String fileBase64 = requiredString(arguments, "fileBase64");
                        if (fileBase64.isBlank()) {
                            return error("fileBase64 must not be blank");
                        }
                        String sessionId = optionalString(arguments, "sessionId");

                        Map<String, Object> body = new LinkedHashMap<>();
                        body.put("fileBase64", fileBase64);
                        putIfNotNull(body, "sessionId", sessionId);

                        Map<String, Object> result = client.imageParseRecognize(body);
                        return success(result);
                    } catch (Exception e) {
                        log.error("image_recognize tool failed", e);
                        return error(e.getMessage());
                    }
                })
                .build();
    }

    // ==================== Schema helpers ====================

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

    // ==================== Argument helpers ====================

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

    /** 仅当值非 null 时写入请求体，避免把缺省当作有效值下发。 */
    private static void putIfNotNull(Map<String, Object> body, String key, Object value) {
        if (value != null) {
            body.put(key, value);
        }
    }

    // ==================== Result helpers ====================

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
