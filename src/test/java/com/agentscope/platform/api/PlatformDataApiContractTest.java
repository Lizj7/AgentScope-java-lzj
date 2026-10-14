package com.agentscope.platform.api;

import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.agentscope.platform.api.internal.PlatformDataQueryController;
import com.agentscope.platform.common.exception.ApiExceptionHandler;
import com.agentscope.platform.config.PlatformDataApiConfiguration;
import com.agentscope.platform.domain.port.DatabaseHealthPort;
import com.agentscope.platform.mcp.business.BusinessFundRelationQueries;
import com.agentscope.platform.mcp.customer.CustomerRelationQueries;
import com.agentscope.platform.mcp.exposure.BankCreditQueries;
import com.agentscope.platform.mcp.exposure.RiskExposureQueries;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.dao.DataAccessResourceFailureException;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import java.util.Map;

@WebMvcTest(
        controllers = PlatformDataQueryController.class,
        properties = "platform.data-api.token=contract-test-token")
@Import({PlatformDataApiConfiguration.class, ApiExceptionHandler.class})
class PlatformDataApiContractTest {

    @Autowired private MockMvc mvc;

    @MockitoBean private CustomerRelationQueries customer;

    @MockitoBean private BusinessFundRelationQueries business;

    @MockitoBean private RiskExposureQueries exposure;

    @MockitoBean private BankCreditQueries credit;

    @MockitoBean private DatabaseHealthPort health;

    @Test
    void shouldRequireServiceAuthenticationAndRejectBrowserOrigins() throws Exception {
        mvc.perform(
                        post("/internal/v1/data/customer-relations/search")
                                .contentType(MediaType.APPLICATION_JSON)
                                .content("{\"keyword\":\"example\"}"))
                .andExpect(status().isUnauthorized());
        mvc.perform(
                        post("/internal/v1/data/customer-relations/search")
                                .header("Authorization", "Bearer contract-test-token")
                                .header("Origin", "https://example.com")
                                .contentType(MediaType.APPLICATION_JSON)
                                .content("{\"keyword\":\"example\"}"))
                .andExpect(status().isForbidden());
    }

    @Test
    void shouldPreserveSnakeCaseResultsAndDefaultLimit() throws Exception {
        when(customer.searchCustomers("example", 20))
                .thenReturn(Map.of("evidence_notice", "模拟", "count", 1));
        mvc.perform(
                        post("/internal/v1/data/customer-relations/search")
                                .header("Authorization", "Bearer contract-test-token")
                                .contentType(MediaType.APPLICATION_JSON)
                                .content("{\"keyword\":\"example\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.evidence_notice").value("模拟"));
    }

    @Test
    void shouldRejectMissingParametersFractionsListsAndInvalidDates() throws Exception {
        for (String body :
                java.util.List.of(
                        "{}", "{\"keyword\":123}", "{\"keyword\":\"example\",\"limit\":1.2}")) {
            mvc.perform(
                            post("/internal/v1/data/customer-relations/search")
                                    .header("Authorization", "Bearer contract-test-token")
                                    .contentType(MediaType.APPLICATION_JSON)
                                    .content(body))
                    .andExpect(status().isUnprocessableEntity());
        }
        mvc.perform(
                        post("/internal/v1/data/risk-exposures/aggregate")
                                .header("Authorization", "Bearer contract-test-token")
                                .contentType(MediaType.APPLICATION_JSON)
                                .content("{\"customers\":[123]}"))
                .andExpect(status().isUnprocessableEntity());
        mvc.perform(
                        post("/internal/v1/data/risk-exposures/bank-credit-screening")
                                .header("Authorization", "Bearer contract-test-token")
                                .contentType(MediaType.APPLICATION_JSON)
                                .content(
                                        "{\"bank_code\":\"bank\",\"customer_codes\":[\"code\"]" +
                                                ",\"as_of_date\":\"bad\"}"))
                .andExpect(status().isUnprocessableEntity());
    }

    @Test
    void shouldReportDatabaseFailureAsUnavailableRatherThanEmptyResults() throws Exception {
        when(customer.searchCustomers("example", 20))
                .thenThrow(new DataAccessResourceFailureException("test database unavailable"));
        mvc.perform(
                        post("/internal/v1/data/customer-relations/search")
                                .header("Authorization", "Bearer contract-test-token")
                                .contentType(MediaType.APPLICATION_JSON)
                                .content("{\"keyword\":\"example\"}"))
                .andExpect(status().isServiceUnavailable())
                .andExpect(jsonPath("$.detail").value("数据库暂时不可用"));
    }
}
