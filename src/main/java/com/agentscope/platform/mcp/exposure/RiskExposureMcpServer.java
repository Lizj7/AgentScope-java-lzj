package com.agentscope.platform.mcp.exposure;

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
public class RiskExposureMcpServer {

    public static final String SERVER_NAME = "risk-exposures";

    public static final String INSTRUCTIONS = "Read-only customer risk exposure service. Current records are "
            + "simulation-only demonstration data and must never be represented as real credit exposure.";

    private final RiskExposureService service;

    private final McpToolResultFactory resultFactory;

    public RiskExposureMcpServer(
            RiskExposureService service,
            McpToolResultFactory resultFactory) {
        this.service = service;
        this.resultFactory = resultFactory;
    }

    public List<McpServerFeatures.SyncToolSpecification> tools() {
        return List.of(getCustomerExposures(), aggregateRiskExposure());
    }

    private McpServerFeatures.SyncToolSpecification getCustomerExposures() {
        Map<String, Object> properties = new LinkedHashMap<>();
        properties.put("customer", McpToolSchemas.string(
                "Customer code or exact/partial Chinese company name."));
        Map<String, Object> role = new LinkedHashMap<>(McpToolSchemas.string(
                "owner, counterparty, or either."));
        role.put("default", "either");
        properties.put("role", role);
        properties.put("exposure_types", McpToolSchemas.stringArray(
                "Optional exposure type allow-list."));
        McpSchema.Tool tool = McpToolSchemas.tool(
                "get_customer_exposures",
                "Get simulated exposure records for one customer.",
                properties,
                List.of("customer"));
        return new McpServerFeatures.SyncToolSpecification(tool, (exchange, arguments) ->
                resultFactory.success(service.getCustomerExposures(
                        McpArguments.requiredString(arguments, "customer"),
                        McpArguments.optionalString(arguments, "role", "either"),
                        McpArguments.optionalStringList(arguments, "exposure_types"))));
    }

    private McpServerFeatures.SyncToolSpecification aggregateRiskExposure() {
        Map<String, Object> properties = new LinkedHashMap<>();
        properties.put("customers", McpToolSchemas.requiredStringArray(
                "Confirmed customer codes or names included in the investigation."));
        McpSchema.Tool tool = McpToolSchemas.tool(
                "aggregate_risk_exposure",
                "Aggregate simulated exposure metrics for selected customer codes or names.",
                properties,
                List.of("customers"));
        return new McpServerFeatures.SyncToolSpecification(tool, (exchange, arguments) ->
                resultFactory.success(service.aggregateRiskExposure(
                        McpArguments.requiredStringList(arguments, "customers"))));
    }
}
