package com.agentscope.platform.mcp;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;

import com.agentscope.platform.mcp.customer.CustomerRelationMcpServer;
import com.agentscope.platform.mcp.customer.CustomerRelationService;
import com.agentscope.platform.mcp.exposure.RiskExposureMcpServer;
import com.agentscope.platform.mcp.exposure.RiskExposureService;
import com.fasterxml.jackson.databind.ObjectMapper;
import io.modelcontextprotocol.server.McpServerFeatures;
import java.util.List;
import org.junit.jupiter.api.Test;

class BusinessMcpToolSchemaTest {

    private final McpToolResultFactory resultFactory = new McpToolResultFactory(new ObjectMapper());

    @Test
    void shouldExposePythonCompatibleCustomerRelationTools() {
        CustomerRelationMcpServer server = new CustomerRelationMcpServer(
                mock(CustomerRelationService.class), resultFactory);

        assertThat(names(server.tools())).containsExactly(
                "search_customers", "get_related_companies", "get_relation_path");
        assertThat(server.tools()).allSatisfy(specification -> {
            assertThat(specification.tool().annotations().readOnlyHint()).isTrue();
            assertThat(specification.tool().annotations().destructiveHint()).isFalse();
            assertThat(specification.tool().annotations().idempotentHint()).isTrue();
            assertThat(specification.tool().inputSchema().additionalProperties()).isFalse();
        });
        assertThat(server.tools().get(0).tool().inputSchema().required()).containsExactly("keyword");
        assertThat(server.tools().get(1).tool().inputSchema().required()).containsExactly("customer");
        assertThat(server.tools().get(2).tool().inputSchema().required())
                .containsExactly("source_customer", "target_customer");
    }

    @Test
    void shouldExposePythonCompatibleRiskExposureTools() {
        RiskExposureMcpServer server = new RiskExposureMcpServer(
                mock(RiskExposureService.class), resultFactory);

        assertThat(names(server.tools())).containsExactly(
                "get_customer_exposures", "aggregate_risk_exposure");
        assertThat(server.tools().get(0).tool().inputSchema().required()).containsExactly("customer");
        assertThat(server.tools().get(1).tool().inputSchema().required()).containsExactly("customers");
        assertThat(server.tools()).allSatisfy(specification ->
                assertThat(specification.tool().outputSchema()).containsEntry("type", "object"));
    }

    private List<String> names(List<McpServerFeatures.SyncToolSpecification> tools) {
        return tools.stream().map(specification -> specification.tool().name()).toList();
    }
}
