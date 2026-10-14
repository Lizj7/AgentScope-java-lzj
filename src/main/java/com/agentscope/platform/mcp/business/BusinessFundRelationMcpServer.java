package com.agentscope.platform.mcp.business;

import com.agentscope.platform.common.constant.RelationLimits;
import com.agentscope.platform.mcp.McpArguments;
import com.agentscope.platform.mcp.McpToolResultFactory;
import com.agentscope.platform.mcp.McpToolSchemas;

import io.modelcontextprotocol.server.McpServerFeatures;
import io.modelcontextprotocol.spec.McpSchema;

import org.springframework.stereotype.Component;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** BusinessFundRelationMcpServer 类型，封装当前模块的数据与行为。 */
@Component
@lombok.RequiredArgsConstructor
public class BusinessFundRelationMcpServer {

    public static final String SERVER_NAME = "business-fund-relations";

    public static final String INSTRUCTIONS =
            "Read-only due-diligence relationship graph for business partners and fund flows."
                + " Upstream/downstream roles are derived relative to the queried entity. All"
                + " current records are simulation data.";

    private final BusinessFundRelationQueries service;

    private final McpToolResultFactory resultFactory;

    /** 处理 tools 对应的业务逻辑。 */
    public List<McpServerFeatures.SyncToolSpecification> tools() {
        return List.of(
                searchBusinessEntities(),
                getBusinessPartners(),
                getFundFlows(),
                getBusinessRelationPath());
    }

    /** 处理 searchBusinessEntities 对应的业务逻辑。 */
    private McpServerFeatures.SyncToolSpecification searchBusinessEntities() {
        Map<String, Object> properties = new LinkedHashMap<>();
        properties.put("keyword", McpToolSchemas.string("Entity code or company name."));
        properties.put(
                "limit",
                McpToolSchemas.integer(
                        "Maximum number of candidates, between 1 and 50.",
                        RelationLimits.DEFAULT_SEARCH_LIMIT));
        McpSchema.Tool tool =
                McpToolSchemas.tool(
                        "search_business_entities",
                        "Search entities appearing in due-diligence business or fund-flow"
                            + " relations.",
                        properties,
                        List.of("keyword"));
        return new McpServerFeatures.SyncToolSpecification(
                tool,
                (exchange, arguments) ->
                        resultFactory.query(
                                () ->
                                        service.searchBusinessEntities(
                                                McpArguments.requiredString(arguments, "keyword"),
                                                McpArguments.optionalInteger(
                                                        arguments,
                                                        "limit",
                                                        RelationLimits.DEFAULT_SEARCH_LIMIT))));
    }

    /** 读取当前对象的配置或业务属性。 */
    private McpServerFeatures.SyncToolSpecification getBusinessPartners() {
        Map<String, Object> properties = new LinkedHashMap<>();
        properties.put("customer", McpToolSchemas.string("Entity code or company name."));
        properties.put(
                "role",
                McpToolSchemas.string(
                        "Partner role relative to customer: upstream, downstream, or either."));
        properties.put(
                "relation_types",
                McpToolSchemas.stringArray("Optional business relationship type allow-list."));
        McpSchema.Tool tool =
                McpToolSchemas.tool(
                        "get_business_partners",
                        "Get upstream, downstream, and funding counterparties from due-diligence"
                            + " reports.",
                        properties,
                        List.of("customer"));
        return new McpServerFeatures.SyncToolSpecification(
                tool,
                (exchange, arguments) ->
                        resultFactory.query(
                                () ->
                                        service.getBusinessPartners(
                                                McpArguments.requiredString(arguments, "customer"),
                                                McpArguments.optionalString(
                                                        arguments, "role", "either"),
                                                McpArguments.optionalStringList(
                                                        arguments, "relation_types"))));
    }

    /** 读取当前对象的配置或业务属性。 */
    private McpServerFeatures.SyncToolSpecification getFundFlows() {
        Map<String, Object> properties = new LinkedHashMap<>();
        properties.put("customer", McpToolSchemas.string("Entity code or company name."));
        properties.put(
                "direction",
                McpToolSchemas.string(
                        "Fund direction relative to customer: inflow, outflow, or either."));
        properties.put(
                "relation_types",
                McpToolSchemas.stringArray("Optional business relationship type allow-list."));
        McpSchema.Tool tool =
                McpToolSchemas.tool(
                        "get_fund_flows",
                        "Get fund inflows and outflows extracted from due-diligence reports.",
                        properties,
                        List.of("customer"));
        return new McpServerFeatures.SyncToolSpecification(
                tool,
                (exchange, arguments) ->
                        resultFactory.query(
                                () ->
                                        service.getFundFlows(
                                                McpArguments.requiredString(arguments, "customer"),
                                                McpArguments.optionalString(
                                                        arguments, "direction", "either"),
                                                McpArguments.optionalStringList(
                                                        arguments, "relation_types"))));
    }

    /** 读取当前对象的配置或业务属性。 */
    private McpServerFeatures.SyncToolSpecification getBusinessRelationPath() {
        Map<String, Object> properties = new LinkedHashMap<>();
        properties.put("source_customer", McpToolSchemas.string("Source entity code or name."));
        properties.put("target_customer", McpToolSchemas.string("Target entity code or name."));
        properties.put(
                "max_depth",
                McpToolSchemas.integer(
                        "Maximum relationship depth, limited to 1 through 4.",
                        RelationLimits.DEFAULT_SEARCH_DEPTH));
        McpSchema.Tool tool =
                McpToolSchemas.tool(
                        "get_business_relation_path",
                        "Find a path using only due-diligence business and fund-flow relations.",
                        properties,
                        List.of("source_customer", "target_customer"));
        return new McpServerFeatures.SyncToolSpecification(
                tool,
                (exchange, arguments) ->
                        resultFactory.query(
                                () ->
                                        service.getBusinessRelationPath(
                                                McpArguments.requiredString(
                                                        arguments, "source_customer"),
                                                McpArguments.requiredString(
                                                        arguments, "target_customer"),
                                                McpArguments.optionalInteger(
                                                        arguments,
                                                        "max_depth",
                                                        RelationLimits.DEFAULT_SEARCH_DEPTH))));
    }
}
