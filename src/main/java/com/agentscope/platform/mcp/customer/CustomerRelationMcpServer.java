package com.agentscope.platform.mcp.customer;

import com.agentscope.platform.mcp.McpArguments;
import com.agentscope.platform.mcp.McpToolResultFactory;
import com.agentscope.platform.mcp.McpToolSchemas;
import io.modelcontextprotocol.server.McpServerFeatures;
import io.modelcontextprotocol.spec.McpSchema;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.springframework.stereotype.Component;

@Component
public class CustomerRelationMcpServer {

    public static final String SERVER_NAME = "customer-relations";

    public static final String INSTRUCTIONS = "Read-only corporate relationship graph for equity, control, "
            + "actual-controller, and group-affiliation relations. All current records are simulation data.";

    private final CustomerRelationService service;

    private final McpToolResultFactory resultFactory;

    public CustomerRelationMcpServer(
            CustomerRelationService service,
            McpToolResultFactory resultFactory) {
        this.service = service;
        this.resultFactory = resultFactory;
    }

    public List<McpServerFeatures.SyncToolSpecification> tools() {
        return List.of(searchCustomers(), getRelatedCompanies(), getRelationPath());
    }

    private McpServerFeatures.SyncToolSpecification searchCustomers() {
        Map<String, Object> properties = new LinkedHashMap<>();
        properties.put("keyword", McpToolSchemas.string(
                "Company name, short name, brand, or customer code."));
        properties.put("limit", McpToolSchemas.integer(
                "Maximum number of candidates, between 1 and 50.", 20));
        McpSchema.Tool tool = McpToolSchemas.tool(
                "search_customers",
                "Search customer candidates by code or Chinese name.",
                properties,
                List.of("keyword"));
        return new McpServerFeatures.SyncToolSpecification(tool, (exchange, arguments) ->
                resultFactory.success(service.searchCustomers(
                        McpArguments.requiredString(arguments, "keyword"),
                        McpArguments.optionalInteger(arguments, "limit", 20))));
    }

    private McpServerFeatures.SyncToolSpecification getRelatedCompanies() {
        Map<String, Object> properties = new LinkedHashMap<>();
        properties.put("customer", McpToolSchemas.string("Customer code or Chinese company name."));
        properties.put("max_depth", McpToolSchemas.integer(
                "Traversal depth, limited to 1 through 3.", 2));
        properties.put("relation_types", McpToolSchemas.stringArray(
                "Optional relationship type allow-list."));
        McpSchema.Tool tool = McpToolSchemas.tool(
                "get_related_companies",
                "Traverse customer relationships in both directions.",
                properties,
                List.of("customer"));
        return new McpServerFeatures.SyncToolSpecification(tool, (exchange, arguments) ->
                resultFactory.success(service.getRelatedCompanies(
                        McpArguments.requiredString(arguments, "customer"),
                        McpArguments.optionalInteger(arguments, "max_depth", 2),
                        McpArguments.optionalStringList(arguments, "relation_types"))));
    }

    private McpServerFeatures.SyncToolSpecification getRelationPath() {
        Map<String, Object> properties = new LinkedHashMap<>();
        properties.put("source_customer", McpToolSchemas.string("Source customer code or name."));
        properties.put("target_customer", McpToolSchemas.string("Target customer code or name."));
        properties.put("max_depth", McpToolSchemas.integer(
                "Maximum relationship depth, limited to 1 through 4.", 3));
        McpSchema.Tool tool = McpToolSchemas.tool(
                "get_relation_path",
                "Find the shortest relationship path between two customers.",
                properties,
                List.of("source_customer", "target_customer"));
        return new McpServerFeatures.SyncToolSpecification(tool, (exchange, arguments) ->
                resultFactory.success(service.getRelationPath(
                        McpArguments.requiredString(arguments, "source_customer"),
                        McpArguments.requiredString(arguments, "target_customer"),
                        McpArguments.optionalInteger(arguments, "max_depth", 3))));
    }
}
