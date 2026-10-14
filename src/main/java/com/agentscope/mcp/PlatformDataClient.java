package com.agentscope.mcp;

import com.agentscope.platform.common.constant.ErrorMessages;
import com.agentscope.platform.common.constant.HttpLimits;
import com.agentscope.platform.common.exception.DataQueryUnavailableException;
import com.agentscope.platform.mcp.business.BusinessFundRelationQueries;
import com.agentscope.platform.mcp.customer.CustomerRelationQueries;
import com.agentscope.platform.mcp.exposure.BankCreditQueries;
import com.agentscope.platform.mcp.exposure.RiskExposureQueries;

import org.springframework.core.ParameterizedTypeReference;
import org.springframework.http.MediaType;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;
import org.springframework.web.client.RestClientResponseException;

import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import java.util.function.Supplier;

/**
 * Thread-safe HTTP adapter. No data source, repositories, or business computation are loaded here.
 */
@lombok.RequiredArgsConstructor
public final class PlatformDataClient
        implements CustomerRelationQueries,
                BusinessFundRelationQueries,
                RiskExposureQueries,
                BankCreditQueries {

    private static final ParameterizedTypeReference<Map<String, Object>> RESULT =
            new ParameterizedTypeReference<>() {};

    private final RestClient client;

    /** 处理 checkAvailability 对应的业务逻辑。 */
    public void checkAvailability() {
        Map<String, Object> result =
                request(() -> client.get().uri("/internal/v1/data/health").retrieve().body(RESULT));
        if (!"ok".equals(result.get("status"))) {
            throw new DataQueryUnavailableException(ErrorMessages.PLATFORM_DATA_API_UNAVAILABLE);
        }
    }

    /** 处理 searchCustomers 对应的业务逻辑。 */
    @Override
    public Map<String, Object> searchCustomers(String keyword, int limit) {
        return query("customer-relations/search", Map.of("keyword", keyword, "limit", limit));
    }

    /** 读取当前对象的配置或业务属性。 */
    @Override
    public Map<String, Object> getRelatedCompanies(
            String customer, int maxDepth, List<String> relationTypes) {
        return query(
                "customer-relations/related-companies",
                Map.of(
                        "customer",
                        customer,
                        "max_depth",
                        maxDepth,
                        "relation_types",
                        relationTypes));
    }

    /** 读取当前对象的配置或业务属性。 */
    @Override
    public Map<String, Object> getRelationPath(
            String sourceCustomer, String targetCustomer, int maxDepth) {
        return query(
                "customer-relations/path",
                Map.of(
                        "source_customer",
                        sourceCustomer,
                        "target_customer",
                        targetCustomer,
                        "max_depth",
                        maxDepth));
    }

    /** 处理 searchBusinessEntities 对应的业务逻辑。 */
    @Override
    public Map<String, Object> searchBusinessEntities(String keyword, int limit) {
        return query("business-fund-relations/search", Map.of("keyword", keyword, "limit", limit));
    }

    /** 读取当前对象的配置或业务属性。 */
    @Override
    public Map<String, Object> getBusinessPartners(
            String customer, String role, List<String> relationTypes) {
        return query(
                "business-fund-relations/partners",
                Map.of("customer", customer, "role", role, "relation_types", relationTypes));
    }

    /** 读取当前对象的配置或业务属性。 */
    @Override
    public Map<String, Object> getFundFlows(
            String customer, String direction, List<String> relationTypes) {
        return query(
                "business-fund-relations/fund-flows",
                Map.of(
                        "customer",
                        customer,
                        "direction",
                        direction,
                        "relation_types",
                        relationTypes));
    }

    /** 读取当前对象的配置或业务属性。 */
    @Override
    public Map<String, Object> getBusinessRelationPath(
            String sourceCustomer, String targetCustomer, int maxDepth) {
        return query(
                "business-fund-relations/path",
                Map.of(
                        "source_customer",
                        sourceCustomer,
                        "target_customer",
                        targetCustomer,
                        "max_depth",
                        maxDepth));
    }

    /** 读取当前对象的配置或业务属性。 */
    @Override
    public Map<String, Object> getCustomerExposures(
            String customer, String role, List<String> exposureTypes) {
        return query(
                "risk-exposures/customer",
                Map.of("customer", customer, "role", role, "exposure_types", exposureTypes));
    }

    /** 处理 aggregateRiskExposure 对应的业务逻辑。 */
    @Override
    public Map<String, Object> aggregateRiskExposure(List<String> customers) {
        return query("risk-exposures/aggregate", Map.of("customers", customers));
    }

    /** 处理 screen 对应的业务逻辑。 */
    @Override
    public Map<String, Object> screen(
            String bankCode, List<String> customerCodes, LocalDate asOfDate) {
        return query(
                "risk-exposures/bank-credit-screening",
                Map.of(
                        "bank_code",
                        bankCode,
                        "customer_codes",
                        customerCodes,
                        "as_of_date",
                        asOfDate.toString()));
    }

    /** 处理 query 对应的业务逻辑。 */
    private Map<String, Object> query(String path, Map<String, Object> arguments) {
        return request(
                () ->
                        client.post()
                                .uri("/internal/v1/data/" + path)
                                .contentType(MediaType.APPLICATION_JSON)
                                .body(arguments)
                                .retrieve()
                                .body(RESULT));
    }

    /** 处理 request 对应的业务逻辑。 */
    private Map<String, Object> request(Supplier<Map<String, Object>> request) {
        try {
            Map<String, Object> result = request.get();
            if (result == null) {
                throw new DataQueryUnavailableException(
                        ErrorMessages.PLATFORM_DATA_API_RETURNED_AN_EMPTY_RESPONSE);
            }
            return result;
        } catch (RestClientResponseException exception) {
            if (exception.getStatusCode().value() == HttpLimits.UNPROCESSABLE_STATUS) {
                throw new IllegalArgumentException(ErrorMessages.INVALID_DATA_QUERY_PARAMETERS);
            }
            // Neither upstream bodies nor HTTP exception messages belong in tool results or logs.
            throw new DataQueryUnavailableException(ErrorMessages.PLATFORM_DATA_API_REQUEST_FAILED);
        } catch (RestClientException exception) {
            throw new DataQueryUnavailableException(ErrorMessages.PLATFORM_DATA_API_UNAVAILABLE);
        }
    }
}
