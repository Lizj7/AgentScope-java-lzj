package com.hzbank.risk.mcp.platform.opinion;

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
 * 舆情分析 MCP Server
 * <p>
 * 合并关联图谱查询（原 WebSearchMcpServer#query_rela_data）、客户舆情排查宽表查询
 * （原 RiskProfileMcpServer）与舆情排查报表落库（news_save_data），
 * 暴露为 /mcp/public-opinion-analyzer 端点：
 * <ul>
 *   <li>query_rela_data - 查询中心客户的关联图谱</li>
 *   <li>search_risk_profile_by_industry - 按行业检索词模糊匹配客户</li>
 *   <li>query_cust_info_by_cust_no - 按客户号查客户相关信息（各币种敞口+行业/机构/团队等）</li>
 *   <li>query_cust_updown_relations - 按客户号批量查询客户上下游关系</li>
 *   <li>news_save_data - 新增舆情排查分析报表及客户名单（写操作）</li>
 * </ul>
 * 百度千帆AI智能搜索与客户名模糊检索已归入 {@link
 * com.hzbank.risk.mcp.platform.common.RiskCommonMcpServer}（/mcp/risk-common-mcp）。
 *
 * @author cbow
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class PublicOpinionAnalyzerMcpServer {

    public static final String SERVER_NAME = "public-opinion-analyzer";

    /** sessionId 参数统一描述：来自 <runtime-context> current_session_id，用于调用留痕溯源。 */
    private static final String SESSION_ID_DESC =
            "The agent session id from <runtime-context> current_session_id, passed for invoke tracing. Optional.";

    public static final String INSTRUCTIONS =
            "Public opinion analysis toolset. Provides corporate relationship atlas queries for "
                    + "exploring equity, control, and affiliation links around a center customer, "
                    + "customer risk profile snapshot queries (fuzzy-search by industry keyword, "
                    + "per-currency exposure lookup) from the bsg_news_cust_profile_snapshot "
                    + "wide table, and customer upstream/downstream supplier/customer relations "
                    + "lookup from the bsg_news_cust_updown_relation table.";

    private final PlatformDataClient client;
    private final ObjectMapper objectMapper;

    /**
     * 返回所有工具定义（含行内关联图谱 query_rela_data）。
     */
    public List<McpServerFeatures.SyncToolSpecification> tools() {
        return List.of(
                queryRelaData(),
                searchRiskProfileByIndustry(),
                queryCustInfoByCustNo(),
                batchQueryCustInfoByCustNos(),
                queryCustUpdownRelations(),
                newsSaveData());
    }

    /**
     * 返回外网/本地 TiDB 均可直接运行的 5 个舆情工具（不含依赖行内远程服务的 query_rela_data）。
     */
    public List<McpServerFeatures.SyncToolSpecification> externalLocalTools() {
        return List.of(
                searchRiskProfileByIndustry(),
                queryCustInfoByCustNo(),
                batchQueryCustInfoByCustNos(),
                queryCustUpdownRelations(),
                newsSaveData());
    }

    // ==================== Tool: query_rela_data ====================

    private McpServerFeatures.SyncToolSpecification queryRelaData() {
        Map<String, Object> properties = new LinkedHashMap<>();
        properties.put("objId", schemaString("Center customer code (required)."));
        properties.put("sessionId", schemaStringOptional(SESSION_ID_DESC));

        McpSchema.Tool tool =
                buildTool(
                        "query_rela_data",
                        "Query the relationship atlas for all companies and individuals "
                                + "linked to a center customer.",
                        properties,
                        List.of("objId"));

        return McpServerFeatures.SyncToolSpecification.builder()
                .tool(tool)
                .callHandler((exchange, callToolRequest) -> {
                    Map<String, Object> arguments = callToolRequest.arguments();
                    try {
                        String objId = requiredString(arguments, "objId");
                        String sessionId = optionalString(arguments, "sessionId");

                        Map<String, Object> result =
                                client.queryRelaData(objId, sessionId);
                        return success(result);
                    } catch (Exception e) {
                        log.error("query_rela_data tool failed", e);
                        return error(e.getMessage());
                    }
                })
                .build();
    }

    // ==================== Tool: search_risk_profile_by_industry ====================

    private McpServerFeatures.SyncToolSpecification searchRiskProfileByIndustry() {
        Map<String, Object> properties = new LinkedHashMap<>();
        properties.put(
                "keyword",
                schemaString(
                        "Industry keyword to fuzzy-match against the industry_agg field. "
                                + "Returns deduplicated custNo, custName, and industryAgg sorted by custNo."));
        properties.put("sessionId", schemaStringOptional(SESSION_ID_DESC));

        McpSchema.Tool tool =
                buildTool(
                        "search_risk_profile_by_industry",
                        "Fuzzy-search customers whose aggregated industry set contains the given "
                                + "industry keyword. Returns custNo, custName, and industryAgg.",
                        properties,
                        List.of("keyword"));

        return McpServerFeatures.SyncToolSpecification.builder()
                .tool(tool)
                .callHandler((exchange, callToolRequest) -> {
                    Map<String, Object> arguments = callToolRequest.arguments();
                    try {
                        String keyword = requiredString(arguments, "keyword");
                        String sessionId = optionalString(arguments, "sessionId");
                        Map<String, Object> result =
                                client.searchRiskProfileByIndustry(keyword, sessionId);
                        return success(result);
                    } catch (Exception e) {
                        log.error("search_risk_profile_by_industry tool failed", e);
                        return error(e.getMessage());
                    }
                })
                .build();
    }

    // ==================== Tool: query_cust_info_by_cust_no ====================

    private McpServerFeatures.SyncToolSpecification queryCustInfoByCustNo() {
        Map<String, Object> properties = new LinkedHashMap<>();
        properties.put(
                "custNo",
                schemaString(
                        "Internal customer number used to look up the customer risk profile info."));
        properties.put("sessionId", schemaStringOptional(SESSION_ID_DESC));

        McpSchema.Tool tool =
                buildTool(
                        "query_cust_info_by_cust_no",
                        "Query customer risk profile info for a given internal customer number: "
                                + "exposure by currency, industry, institution, team, business type, "
                                + "used balance, biz line, guarantee mode. Returns one record per "
                                + "currency; exposureAmount may be null (unknown) or zero (confirmed zero).",
                        properties,
                        List.of("custNo"));

        return McpServerFeatures.SyncToolSpecification.builder()
                .tool(tool)
                .callHandler((exchange, callToolRequest) -> {
                    Map<String, Object> arguments = callToolRequest.arguments();
                    try {
                        String custNo = requiredString(arguments, "custNo");
                        String sessionId = optionalString(arguments, "sessionId");
                        Map<String, Object> result =
                                client.queryCustInfoByCustNo(custNo, sessionId);
                        return success(result);
                    } catch (Exception e) {
                        log.error("query_cust_info_by_cust_no tool failed", e);
                        return error(e.getMessage());
                    }
                })
                .build();
    }

    // ==================== Tool: batch_query_cust_info_by_cust_nos ====================

    private McpServerFeatures.SyncToolSpecification batchQueryCustInfoByCustNos() {
        Map<String, Object> properties = new LinkedHashMap<>();
        properties.put(
                "custNos",
                schemaStringArrayRequired(
                        "List of internal customer numbers to query in one deterministic batch "
                                + "(deduplicated and sorted by custNo ascending; prefer this over calling query_cust_info_by_cust_no in a loop)."));
        properties.put("sessionId", schemaStringOptional(SESSION_ID_DESC));

        McpSchema.Tool tool =
                buildTool(
                        "batch_query_cust_info_by_cust_nos",
                        "Batch-query customer risk profile info (industry, institution, team, "
                                + "business type, used balance, biz line, guarantee mode) for a list of "
                                + "internal customer numbers. Returns requestedCount, foundCount, sorted records, "
                                + "and notFoundCustNos.",
                        properties,
                        List.of("custNos"));

        return McpServerFeatures.SyncToolSpecification.builder()
                .tool(tool)
                .callHandler((exchange, callToolRequest) -> {
                    Map<String, Object> arguments = callToolRequest.arguments();
                    try {
                        List<String> custNos = requiredStringList(arguments, "custNos");
                        String sessionId = optionalString(arguments, "sessionId");
                        Map<String, Object> result =
                                client.batchQueryCustInfoByCustNos(custNos, sessionId);
                        return success(result);
                    } catch (Exception e) {
                        log.error("batch_query_cust_info_by_cust_nos tool failed", e);
                        return error(e.getMessage());
                    }
                })
                .build();
    }

    // ==================== Tool: query_cust_updown_relations ====================

    private McpServerFeatures.SyncToolSpecification queryCustUpdownRelations() {
        Map<String, Object> properties = new LinkedHashMap<>();
        properties.put(
                "custNos",
                schemaStringArrayRequired(
                        "Internal customer numbers (row-level primary key). At least one required."));
        properties.put("sessionId", schemaStringOptional(SESSION_ID_DESC));

        McpSchema.Tool tool =
                buildTool(
                        "query_cust_updown_relations",
                        "Query upstream/downstream supplier and customer relations for one or more "
                                + "internal customer numbers. Returns full records including ratio, "
                                + "relation direction, and Chinese descriptions.",
                        properties,
                        List.of("custNos"));

        return McpServerFeatures.SyncToolSpecification.builder()
                .tool(tool)
                .callHandler((exchange, callToolRequest) -> {
                    Map<String, Object> arguments = callToolRequest.arguments();
                    try {
                        List<String> custNos = requiredStringList(arguments, "custNos");
                        String sessionId = optionalString(arguments, "sessionId");
                        Map<String, Object> result =
                                client.queryNewsCustUpdownRelations(custNos, sessionId);
                        return success(result);
                    } catch (Exception e) {
                        log.error("query_cust_updown_relations tool failed", e);
                        return error(e.getMessage());
                    }
                })
                .build();
    }

    // ==================== Tool: news_save_data ====================

    /**
     * 新增舆情排查分析报表，并随其携带的客户名单一并落排查名单表（写操作）。
     * <p>
     * MCP 参数已统一为 camelCase，与平台侧 NewsPatrolReportCreateRequest 同构，直接透传。
     */
    private McpServerFeatures.SyncToolSpecification newsSaveData() {
        Map<String, Object> properties = new LinkedHashMap<>();
        // ---- 报表标量字段 ----
        properties.put(
                "sessionId",
                schemaStringOptional(
                        "The agent session id (current conversation session) that produced this report, "
                                + "from <runtime-context> current_session_id. Optional but required for tracing."));
        properties.put(
                "reportTitle",
                schemaStringOptional("Report title, e.g. '恒大暴雷对杭银影响分析报告'."));
        properties.put(
                "reportSummary",
                schemaStringOptional("Report summary (PublishStageResult.summary)."));
        properties.put(
                "reportMarkdown",
                schemaStringOptional(
                        "Markdown analysis report body (~1000 chars, content_markdown)."));
        properties.put(
                "warningDate",
                schemaStringOptional("Warning date (execution day), format yyyy-MM-dd."));
        properties.put(
                "sourceBatchNo",
                schemaStringOptional("Source data batch no. for processing verification and tracing."));
        // ---- 客户名单明细（可空），每项为对象，属性见 customerItemSchema() ----
        Map<String, Object> customersSchema = new LinkedHashMap<>();
        customersSchema.put("type", "array");
        customersSchema.put(
                "description",
                "Customer list rows to persist into bsg_news_patrol_customers (optional). Each item "
                        + "is an object; reportId and uid are filled server-side.");
        customersSchema.put("items", Map.of("type", "object", "properties", customerItemSchema()));
        properties.put("customers", customersSchema);

        McpSchema.Tool tool =
                buildWriteTool(
                        "news_save_data",
                        "Persist a risk patrol analysis report into bsg_news_patrol_report and, "
                                + "with its carrying customer list, persist each customer row into "
                                + "bsg_news_patrol_customers. Returns the platform response whose "
                                + "'result' is the uid (UUID) shared by the report and its customer rows.",
                        properties,
                        List.of());

        return McpServerFeatures.SyncToolSpecification.builder()
                .tool(tool)
                .callHandler((exchange, callToolRequest) -> {
                    Map<String, Object> arguments = callToolRequest.arguments();
                    log.info("[riskPatrol] MCP 收到 news_save_data 调用，arguments={}", toLogJson(arguments));
                    try {
                        // 组装与 NewsPatrolReportCreateRequest 同构的请求体（camelCase key）
                        Map<String, Object> body = new LinkedHashMap<>();
                        putIfNotNull(body, "sessionId", optionalString(arguments, "sessionId"));
                        if (optionalString(arguments, "sessionId") == null) {
                            log.warn("[riskPatrol] news_save_data 未携带 sessionId，session_id 将为 NULL");
                        }
                        putIfNotNull(body, "reportTitle", optionalString(arguments, "reportTitle"));
                        putIfNotNull(body, "reportSummary", optionalString(arguments, "reportSummary"));
                        putIfNotNull(body, "reportMarkdown", optionalString(arguments, "reportMarkdown"));
                        putIfNotNull(body, "warningDate", optionalString(arguments, "warningDate"));
                        putIfNotNull(body, "sourceBatchNo", optionalString(arguments, "sourceBatchNo"));

                        List<Map<String, Object>> customers =
                                optionalObjectList(arguments, "customers");
                        if (customers != null) {
                            body.put("customers", customers);
                            // 排查名单是本次落库的核心载荷；为 null/空时打 warn，便于区分"消息不属实空名单"与"LLM 漏传"。
                            if (customers.isEmpty()) {
                                log.warn("[riskPatrol] news_save_data customers 为空数组，仅落报表行");
                            }
                        } else {
                            log.warn("[riskPatrol] news_save_data 未携带 customers 参数，仅落报表行");
                        }

                        log.info(
                                "[riskPatrol] 转发平台 API /whiteList/mcp/riskPatrol/newsSaveData，body={}",
                                toLogJson(body));
                        Map<String, Object> result = client.newsSaveData(body);
                        boolean ok = Boolean.TRUE.equals(result.get("success"));
                        log.info(
                                "[riskPatrol] 平台 API 返回 success={} errorCode={} uid({}={})",
                                ok, result.get("errorCode"), "result", result.get("result"));
                        if (!ok) {
                            // 业务失败必须回传 isError=true，避免 Agent 把失败响应当成功继续输出最终答案。
                            log.error(
                                    "[riskPatrol] 平台 API 业务失败，回传工具错误 errorCode={} message={}"
                                            + " result={}",
                                    result.get("errorCode"), result.get("message"),
                                    toLogJson(result.get("result")));
                            return error("news_save_data 落库失败：errorCode="
                                    + result.get("errorCode") + ", message=" + result.get("message"));
                        }
                        return success(result);
                    } catch (Exception e) {
                        log.error("[riskPatrol] news_save_data tool failed", e);
                        return error(e.getMessage());
                    }
                })
                .build();
    }

    /**
     * 客户明细对象属性定义（精简版，与 NewsPatrolCustomerItem 对应）。
     * <p>
     * 客户号必填，传导类型、关联关系和传导路径可选；
     * 其余画像字段由平台侧从 bsg_news_cust_profile_snapshot 按 customerCode 补齐，
     * warningDate / sourceBatchNo / reportId / uid 由服务端从所属报表冗余填充。
     */
    private static Map<String, Object> customerItemSchema() {
        Map<String, Object> props = new LinkedHashMap<>();
        props.put(
                "customerCode",
                schemaString("Customer number (snapshot.cust_no). Required."));
        props.put("conductionType", schemaStringOptional("Conduction type / level (传导类型). Optional."));
        props.put("relationDesc", schemaStringOptional("关联关系（可选，最多 255 个字符）。"));
        props.put("conductionPath", schemaStringOptional("该客户的完整风险传导路径（可选，最多 1000 个字符）。"));
        return props;
    }

    // ==================== Schema helpers ====================

    private static Map<String, Object> schemaString(String description) {
        return Map.of("type", "string", "description", description);
    }

    private static Map<String, Object> schemaStringArrayRequired(String description) {
        Map<String, Object> schema = new LinkedHashMap<>();
        schema.put("type", "array");
        schema.put("items", Map.of("type", "string"));
        schema.put("description", description);
        return schema;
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

    /** 写操作专用：readOnly=false、destructive=true、idempotent=true。 */
    private static McpSchema.Tool buildWriteTool(
            String name,
            String description,
            Map<String, Object> properties,
            List<String> required) {
        McpSchema.ToolAnnotations write =
                new McpSchema.ToolAnnotations(null, false, true, true, null, null);
        return McpSchema.Tool.builder()
                .name(name)
                .description(description)
                .inputSchema(
                        new McpSchema.JsonSchema("object", properties, required, false, null, null))
                .outputSchema(Map.of("type", "object", "additionalProperties", true))
                .annotations(write)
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

    /**
     * 从 MCP tool arguments 中提取必传的字符串数组参数。
     */
    private static List<String> requiredStringList(Map<String, Object> arguments, String name) {
        Object value = arguments.get(name);
        if (!(value instanceof List<?> rawList)) {
            throw new IllegalArgumentException("Argument '" + name + "' must be an array of strings.");
        }
        List<String> result = new java.util.ArrayList<>(rawList.size());
        for (Object item : rawList) {
            if (!(item instanceof String s)) {
                throw new IllegalArgumentException(
                        "Each element of argument '" + name + "' must be a string.");
            }
            result.add(s);
        }
        if (result.isEmpty()) {
            throw new IllegalArgumentException(
                    "Argument '" + name + "' must contain at least one element.");
        }
        return result;
    }

    /** 客户名单对象数组，缺省返回 null；每项须为 object。 */
    @SuppressWarnings("unchecked")
    private static List<Map<String, Object>> optionalObjectList(
            Map<String, Object> arguments, String name) {
        Object value = arguments.get(name);
        if (value == null) {
            return null;
        }
        if (!(value instanceof List<?> rawList)) {
            throw new IllegalArgumentException("Argument '" + name + "' must be an array of objects.");
        }
        List<Map<String, Object>> result = new java.util.ArrayList<>(rawList.size());
        for (Object item : rawList) {
            if (!(item instanceof Map<?, ?> map)) {
                throw new IllegalArgumentException(
                        "Each element of argument '" + name + "' must be an object.");
            }
            result.add((Map<String, Object>) map);
        }
        return result;
    }

    /** 仅当值非 null 时写入请求体，避免把纯空白/缺省当作有效值下发。 */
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

    /** 日志用 JSON 序列化；失败时降级为 toString，不影响主流程。 */
    private String toLogJson(Object value) {
        try {
            return objectMapper.writeValueAsString(value);
        } catch (Exception e) {
            return String.valueOf(value);
        }
    }
}
