package com.agentscope.platform.mcp.customer;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import com.agentscope.platform.mcp.customer.CustomerRelationModels.CustomerRelation;
import com.agentscope.platform.persistence.repository.CustomerRelationRepository;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.util.List;
import java.util.Map;

class CustomerRelationServiceTest {

    private CustomerRelationService service;

    @BeforeEach
    void setUp() {
        CustomerRelationRepository repository = mock(CustomerRelationRepository.class);
        when(repository.findAllActive()).thenReturn(relations());
        service = new CustomerRelationService(repository);
    }

    @Test
    void shouldMatchPythonSearchOrderingAndLimitClamping() {
        Map<String, Object> result = service.searchCustomers("恒大", 0);

        assertThat(result)
                .containsEntry("query", "恒大")
                .containsEntry("evidence_notice", CustomerRelationService.SEARCH_NOTICE);
        assertThat(candidates(result))
                .extracting(item -> item.get("customer_code"))
                .containsExactly("EVERGRANDE");
        assertThat(candidates(result).get(0)).containsEntry("is_simulated_dataset", true);
    }

    @Test
    void shouldTraverseBothDirectionsAndPreserveOriginalEdgeDirection() {
        Map<String, Object> result = service.getRelatedCompanies("中国恒大集团", 1, List.of());

        assertThat(result)
                .containsEntry("max_depth", 1)
                .containsEntry("evidence_notice", CustomerRelationService.RELATIONS_NOTICE);
        assertThat(relations(result))
                .extracting(item -> item.get("to_customer_code"))
                .containsExactly("PROPERTY", "SUPPLIER");
        assertThat(edge(relations(result).get(0)))
                .containsEntry("traversed_reverse", false)
                .containsEntry("ownership_pct", new BigDecimal("60.0000"))
                .containsEntry("evidence_source", "simulation")
                .containsEntry("is_simulated", true);
        assertThat(edge(relations(result).get(1))).containsEntry("traversed_reverse", true);
    }

    @Test
    void shouldFilterRelationTypesAndClampDepth() {
        Map<String, Object> result =
                service.getRelatedCompanies("EVERGRANDE", 99, List.of("ownership"));

        assertThat(result).containsEntry("max_depth", 3);
        assertThat(relations(result)).hasSize(1);
        assertThat(edge(relations(result).get(0))).containsEntry("relation_type", "ownership");
    }

    @Test
    void shouldFindShortestPathWithReverseAndForwardEdges() {
        Map<String, Object> result = service.getRelationPath("供应链", "BANK", 4);

        assertThat(path(result))
                .extracting(item -> item.get("customer_code"))
                .containsExactly("SUPPLIER", "EVERGRANDE", "PROPERTY", "BANK");
        assertThat(edges(result))
                .extracting(item -> item.get("traversed_reverse"))
                .containsExactly(false, false, false);
        assertThat(result).containsEntry("evidence_notice", CustomerRelationService.PATH_NOTICE);
    }

    @Test
    void shouldReturnPythonCompatibleErrors() {
        assertThat(service.getRelatedCompanies("missing", 2, List.of()))
                .containsEntry("subject", null)
                .containsEntry("relations", List.of())
                .containsEntry("error", "未找到客户候选");
        assertThat(service.getRelationPath("EVERGRANDE", "missing", 3))
                .containsEntry("path", null)
                .containsEntry("error", "起点或终点客户不存在");
    }

    private List<CustomerRelation> relations() {
        return List.of(
                relation(
                        "1",
                        "EVERGRANDE",
                        "中国恒大集团",
                        "PROPERTY",
                        "恒大地产集团",
                        "ownership",
                        new BigDecimal("60.0000")),
                relation("2", "SUPPLIER", "恒大供应链公司", "EVERGRANDE", "中国恒大集团", "supplier", null),
                relation("3", "PROPERTY", "恒大地产集团", "BANK", "示例银行", "financing", null));
    }

    private CustomerRelation relation(
            String id,
            String sourceCode,
            String sourceName,
            String targetCode,
            String targetName,
            String type,
            BigDecimal ownership) {
        return new CustomerRelation(
                id,
                sourceCode,
                sourceName,
                targetCode,
                targetName,
                type,
                "directed",
                ownership,
                0.8,
                0.9,
                0.6,
                "simulation",
                "模拟数据",
                true);
    }

    @SuppressWarnings("unchecked")
    private List<Map<String, Object>> candidates(Map<String, Object> result) {
        return (List<Map<String, Object>>) result.get("candidates");
    }

    @SuppressWarnings("unchecked")
    private List<Map<String, Object>> relations(Map<String, Object> result) {
        return (List<Map<String, Object>>) result.get("relations");
    }

    @SuppressWarnings("unchecked")
    private List<Map<String, Object>> path(Map<String, Object> result) {
        return (List<Map<String, Object>>) result.get("path");
    }

    @SuppressWarnings("unchecked")
    private List<Map<String, Object>> edges(Map<String, Object> result) {
        return (List<Map<String, Object>>) result.get("edges");
    }

    @SuppressWarnings("unchecked")
    private Map<String, Object> edge(Map<String, Object> relation) {
        return (Map<String, Object>) relation.get("edge");
    }
}
