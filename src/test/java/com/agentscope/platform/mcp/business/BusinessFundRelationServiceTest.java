package com.agentscope.platform.mcp.business;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import com.agentscope.platform.mcp.business.BusinessFundRelationModels.BusinessFundRelation;
import com.agentscope.platform.persistence.repository.BusinessFundRelationRepository;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;

class BusinessFundRelationServiceTest {

    private BusinessFundRelationService service;

    @BeforeEach
    void setUp() {
        BusinessFundRelationRepository repository = mock(BusinessFundRelationRepository.class);
        when(repository.findAllActive())
                .thenReturn(
                        List.of(
                                relation(
                                        "1",
                                        "SUPPLIER",
                                        "模拟供应商",
                                        "PROPERTY",
                                        "模拟地产",
                                        "SUPPLIER_TO",
                                        "a_to_b",
                                        "b_to_a",
                                        "100.00"),
                                relation(
                                        "2",
                                        "BANK",
                                        "模拟银行",
                                        "PROPERTY",
                                        "模拟地产",
                                        "FUNDS_TO",
                                        "unknown",
                                        "a_to_b",
                                        "200.00"),
                                relation(
                                        "3",
                                        "PROPERTY",
                                        "模拟地产",
                                        "LOGISTICS",
                                        "模拟物流",
                                        "SERVICE_PROVIDER_TO",
                                        "b_to_a",
                                        "a_to_b",
                                        "50.00")));
        service = new BusinessFundRelationService(repository);
    }

    @Test
    void shouldDeriveUpstreamRelativeToQueriedEntity() {
        Map<String, Object> result = service.getBusinessPartners("PROPERTY", "upstream", List.of());

        assertThat(items(result, "partners"))
                .extracting(item -> item.get("derived_role"))
                .containsExactly("upstream", "upstream");
    }

    @Test
    void shouldDeriveFundDirectionRelativeToQueriedEntity() {
        Map<String, Object> result = service.getFundFlows("PROPERTY", "inflow", List.of());

        assertThat(items(result, "flows"))
                .hasSize(1)
                .allSatisfy(item -> assertThat(item).containsEntry("direction", "inflow"));
    }

    @Test
    void shouldFindPathOnlyWithinBusinessGraph() {
        Map<String, Object> result = service.getBusinessRelationPath("SUPPLIER", "LOGISTICS", 3);

        assertThat(items(result, "path"))
                .extracting(item -> item.get("entity_code"))
                .containsExactly("SUPPLIER", "PROPERTY", "LOGISTICS");
    }

    private BusinessFundRelation relation(
            String id,
            String partyACode,
            String partyAName,
            String partyBCode,
            String partyBName,
            String type,
            String goodsDirection,
            String fundDirection,
            String amount) {
        return new BusinessFundRelation(
                id,
                partyACode,
                partyAName,
                partyBCode,
                partyBName,
                type,
                goodsDirection,
                fundDirection,
                new BigDecimal(amount),
                "CNY",
                LocalDate.of(2025, 1, 1),
                LocalDate.of(2025, 12, 31),
                0.8,
                0.7,
                0.9,
                false,
                "DD-001",
                18,
                "simulation",
                "模拟数据",
                true);
    }

    @SuppressWarnings("unchecked")
    private List<Map<String, Object>> items(Map<String, Object> result, String field) {
        return (List<Map<String, Object>>) result.get(field);
    }
}
