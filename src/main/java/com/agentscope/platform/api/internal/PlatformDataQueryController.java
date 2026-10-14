package com.agentscope.platform.api.internal;

import com.agentscope.platform.common.constant.ErrorMessages;
import com.agentscope.platform.common.constant.RelationLimits;
import com.agentscope.platform.common.exception.ApiRequestException;
import com.agentscope.platform.domain.port.DatabaseHealthPort;
import com.agentscope.platform.mcp.McpArguments;
import com.agentscope.platform.mcp.business.BusinessFundRelationQueries;
import com.agentscope.platform.mcp.customer.CustomerRelationQueries;
import com.agentscope.platform.mcp.exposure.BankCreditQueries;
import com.agentscope.platform.mcp.exposure.RiskExposureQueries;

import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.time.LocalDate;
import java.time.format.DateTimeParseException;
import java.util.Map;
import java.util.function.Supplier;

/**
 * Read-only data boundary. MCP adapters receive business results, never SQL or database
 * credentials.
 */
@RestController
@RequestMapping("/internal/v1/data")
@lombok.RequiredArgsConstructor
public class PlatformDataQueryController {

    private final CustomerRelationQueries customer;

    private final BusinessFundRelationQueries business;

    private final RiskExposureQueries exposure;

    private final BankCreditQueries credit;

    private final DatabaseHealthPort health;

    /** 处理 health 对应的业务逻辑。 */
    @GetMapping("/health")
    public Map<String, Object> health() {
        health.checkConnectivity();
        return Map.of("status", "ok");
    }

    /** 处理 searchCustomers 对应的业务逻辑。 */
    @PostMapping("/customer-relations/search")
    public Map<String, Object> searchCustomers(@RequestBody Map<String, Object> args) {
        return query(
                () ->
                        customer.searchCustomers(
                                McpArguments.requiredString(args, "keyword"),
                                McpArguments.optionalInteger(
                                        args, "limit", RelationLimits.DEFAULT_SEARCH_LIMIT)));
    }

    /** 处理 relatedCompanies 对应的业务逻辑。 */
    @PostMapping("/customer-relations/related-companies")
    public Map<String, Object> relatedCompanies(@RequestBody Map<String, Object> args) {
        return query(
                () ->
                        customer.getRelatedCompanies(
                                McpArguments.requiredString(args, "customer"),
                                McpArguments.optionalInteger(args, "max_depth", 2),
                                McpArguments.optionalStringList(args, "relation_types")));
    }

    /** 处理 relationPath 对应的业务逻辑。 */
    @PostMapping("/customer-relations/path")
    public Map<String, Object> relationPath(@RequestBody Map<String, Object> args) {
        return query(
                () ->
                        customer.getRelationPath(
                                McpArguments.requiredString(args, "source_customer"),
                                McpArguments.requiredString(args, "target_customer"),
                                McpArguments.optionalInteger(
                                        args, "max_depth", RelationLimits.DEFAULT_SEARCH_DEPTH)));
    }

    /** 处理 searchBusiness 对应的业务逻辑。 */
    @PostMapping("/business-fund-relations/search")
    public Map<String, Object> searchBusiness(@RequestBody Map<String, Object> args) {
        return query(
                () ->
                        business.searchBusinessEntities(
                                McpArguments.requiredString(args, "keyword"),
                                McpArguments.optionalInteger(
                                        args, "limit", RelationLimits.DEFAULT_SEARCH_LIMIT)));
    }

    /** 处理 partners 对应的业务逻辑。 */
    @PostMapping("/business-fund-relations/partners")
    public Map<String, Object> partners(@RequestBody Map<String, Object> args) {
        return query(
                () ->
                        business.getBusinessPartners(
                                McpArguments.requiredString(args, "customer"),
                                McpArguments.optionalString(args, "role", "either"),
                                McpArguments.optionalStringList(args, "relation_types")));
    }

    /** 处理 fundFlows 对应的业务逻辑。 */
    @PostMapping("/business-fund-relations/fund-flows")
    public Map<String, Object> fundFlows(@RequestBody Map<String, Object> args) {
        return query(
                () ->
                        business.getFundFlows(
                                McpArguments.requiredString(args, "customer"),
                                McpArguments.optionalString(args, "direction", "either"),
                                McpArguments.optionalStringList(args, "relation_types")));
    }

    /** 处理 businessPath 对应的业务逻辑。 */
    @PostMapping("/business-fund-relations/path")
    public Map<String, Object> businessPath(@RequestBody Map<String, Object> args) {
        return query(
                () ->
                        business.getBusinessRelationPath(
                                McpArguments.requiredString(args, "source_customer"),
                                McpArguments.requiredString(args, "target_customer"),
                                McpArguments.optionalInteger(
                                        args, "max_depth", RelationLimits.DEFAULT_SEARCH_DEPTH)));
    }

    /** 处理 customerExposures 对应的业务逻辑。 */
    @PostMapping("/risk-exposures/customer")
    public Map<String, Object> customerExposures(@RequestBody Map<String, Object> args) {
        return query(
                () ->
                        exposure.getCustomerExposures(
                                McpArguments.requiredString(args, "customer"),
                                McpArguments.optionalString(args, "role", "either"),
                                McpArguments.optionalStringList(args, "exposure_types")));
    }

    /** 处理 aggregate 对应的业务逻辑。 */
    @PostMapping("/risk-exposures/aggregate")
    public Map<String, Object> aggregate(@RequestBody Map<String, Object> args) {
        return query(
                () ->
                        exposure.aggregateRiskExposure(
                                McpArguments.requiredStringList(args, "customers")));
    }

    /** 处理 bankCredit 对应的业务逻辑。 */
    @PostMapping("/risk-exposures/bank-credit-screening")
    public Map<String, Object> bankCredit(@RequestBody Map<String, Object> args) {
        return query(
                () ->
                        credit.screen(
                                McpArguments.requiredString(args, "bank_code"),
                                McpArguments.requiredStringList(args, "customer_codes"),
                                LocalDate.parse(McpArguments.requiredString(args, "as_of_date"))));
    }

    /** 处理 query 对应的业务逻辑。 */
    private Map<String, Object> query(Supplier<Map<String, Object>> query) {
        try {
            return query.get();
        } catch (IllegalArgumentException | DateTimeParseException exception) {
            throw new ApiRequestException(
                    HttpStatus.UNPROCESSABLE_ENTITY, ErrorMessages.INVALID_DATA_QUERY_PARAMETERS);
        }
    }
}
