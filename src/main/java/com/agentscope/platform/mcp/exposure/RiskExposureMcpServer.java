package com.agentscope.platform.mcp.exposure;

import com.agentscope.platform.mcp.McpArguments;
import com.agentscope.platform.mcp.McpToolResultFactory;
import com.agentscope.platform.mcp.McpToolSchemas;

import io.modelcontextprotocol.server.McpServerFeatures;
import io.modelcontextprotocol.spec.McpSchema;

import org.springframework.stereotype.Component;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** RiskExposureMcpServer 类型，封装当前模块的数据与行为。 */
@Component
@lombok.RequiredArgsConstructor
public class RiskExposureMcpServer {

    public static final String SERVER_NAME = "risk-exposures";

    public static final String INSTRUCTIONS =
            "Read-only customer risk exposure service. Current records are simulation-only"
                + " demonstration data and must never be represented as real credit exposure.";

    private final RiskExposureQueries service;

    private final McpToolResultFactory resultFactory;

    private final BankCreditQueries creditScreening;

    /** 处理 tools 对应的业务逻辑。 */
    public List<McpServerFeatures.SyncToolSpecification> tools() {
        return List.of(
                getCustomerExposures(), aggregateRiskExposure(), screenBankCreditCustomers());
    }

    /** 读取当前对象的配置或业务属性。 */
    private McpServerFeatures.SyncToolSpecification getCustomerExposures() {
        Map<String, Object> properties = new LinkedHashMap<>();
        properties.put(
                "customer",
                McpToolSchemas.string("Customer code or exact/partial Chinese company name."));
        Map<String, Object> role =
                new LinkedHashMap<>(McpToolSchemas.string("owner, counterparty, or either."));
        role.put("default", "either");
        properties.put("role", role);
        properties.put(
                "exposure_types", McpToolSchemas.stringArray("Optional exposure type allow-list."));
        McpSchema.Tool tool =
                McpToolSchemas.tool(
                        "get_customer_exposures",
                        "Get simulated exposure records for one customer.",
                        properties,
                        List.of("customer"));
        return new McpServerFeatures.SyncToolSpecification(
                tool,
                (exchange, arguments) ->
                        resultFactory.query(
                                () ->
                                        service.getCustomerExposures(
                                                McpArguments.requiredString(arguments, "customer"),
                                                McpArguments.optionalString(
                                                        arguments, "role", "either"),
                                                McpArguments.optionalStringList(
                                                        arguments, "exposure_types"))));
    }

    /** 处理 screenBankCreditCustomers 对应的业务逻辑。 */
    private McpServerFeatures.SyncToolSpecification screenBankCreditCustomers() {
        Map<String, Object> properties = new LinkedHashMap<>();
        properties.put(
                "bank_code", McpToolSchemas.string("Bank institution code, e.g. HANGZHOU_BANK."));
        properties.put(
                "customer_codes",
                McpToolSchemas.requiredStringArray(
                        "Exact entity codes from event and transmission-path candidates, maximum"
                            + " 500. No fuzzy names."));
        properties.put(
                "as_of_date",
                McpToolSchemas.string("Credit snapshot date in ISO format YYYY-MM-DD."));
        McpSchema.Tool tool =
                McpToolSchemas.tool(
                        "screen_bank_credit_customers",
                        "Match entities to bank customer identities and dated credit facilities,"
                            + " including undrawn and off-balance facilities. A missing record does"
                            + " not prove non-membership or no risk.",
                        properties,
                        List.of("bank_code", "customer_codes", "as_of_date"));
        return new McpServerFeatures.SyncToolSpecification(
                tool,
                (exchange, arguments) ->
                        resultFactory.query(
                                () ->
                                        creditScreening.screen(
                                                McpArguments.requiredString(arguments, "bank_code"),
                                                McpArguments.requiredStringList(
                                                        arguments, "customer_codes"),
                                                java.time.LocalDate.parse(
                                                        McpArguments.requiredString(
                                                                arguments, "as_of_date")))));
    }

    /** 处理 aggregateRiskExposure 对应的业务逻辑。 */
    private McpServerFeatures.SyncToolSpecification aggregateRiskExposure() {
        Map<String, Object> properties = new LinkedHashMap<>();
        properties.put(
                "customers",
                McpToolSchemas.requiredStringArray(
                        "Confirmed customer codes or names included in the investigation."));
        McpSchema.Tool tool =
                McpToolSchemas.tool(
                        "aggregate_risk_exposure",
                        "Aggregate simulated exposures separately by snapshot date and currency. "
                                + "Mixed snapshots return no combined total.",
                        properties,
                        List.of("customers"));
        return new McpServerFeatures.SyncToolSpecification(
                tool,
                (exchange, arguments) ->
                        resultFactory.query(
                                () ->
                                        service.aggregateRiskExposure(
                                                McpArguments.requiredStringList(
                                                        arguments, "customers"))));
    }
}
