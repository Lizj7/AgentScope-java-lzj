package com.agentscope.platform.mcp.exposure;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import com.agentscope.platform.mcp.exposure.RiskExposureModels.RiskExposure;
import com.agentscope.platform.persistence.repository.RiskExposureRepository;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;

class RiskExposureServiceTest {

    private RiskExposureService service;

    @BeforeEach
    void setUp() {
        RiskExposureRepository repository = mock(RiskExposureRepository.class);
        when(repository.findAllActive()).thenReturn(exposures());
        service = new RiskExposureService(repository);
    }

    @Test
    void shouldFilterByOwnerCounterpartyAndExposureType() {
        Map<String, Object> owners = service.getCustomerExposures("恒大", "owner", List.of("loan"));
        Map<String, Object> counterparties =
                service.getCustomerExposures("EVERGRANDE", "counterparty", List.of());

        assertThat(owners)
                .containsEntry("role", "owner")
                .containsEntry("record_count", 1)
                .containsEntry("amount_unit", "currency units; see each record.currency")
                .containsEntry("evidence_notice", RiskExposureService.RECORDS_NOTICE);
        assertThat(records(owners).get(0))
                .containsEntry("exposure_id", "1")
                .containsEntry("unsecured_amount", new BigDecimal("0.20"))
                .containsEntry("is_simulated", true);
        assertThat(counterparties).containsEntry("record_count", 1);
        assertThat(records(counterparties).get(0)).containsEntry("exposure_id", "2");
    }

    @Test
    void shouldFallBackToEitherForUnknownRole() {
        Map<String, Object> result =
                service.getCustomerExposures("EVERGRANDE", "unknown", List.of());

        assertThat(result).containsEntry("role", "either").containsEntry("record_count", 2);
    }

    @Test
    void shouldAggregateWithBigDecimalPrecisionAndDeduplicateRecords() {
        Map<String, Object> result = service.aggregateRiskExposure(List.of("EVERGRANDE", "恒大供应"));

        assertThat(result)
                .containsEntry("record_count", 2)
                .containsEntry("currency", "CNY")
                .containsEntry("amount_unit", "currency units")
                .containsEntry("evidence_notice", RiskExposureService.AGGREGATE_NOTICE);
        assertThat(totals(result))
                .containsEntry("exposure_amount", new BigDecimal("0.60"))
                .containsEntry("utilized_amount", new BigDecimal("0.40"))
                .containsEntry("secured_amount", new BigDecimal("0.30"))
                .containsEntry("unsecured_amount", new BigDecimal("0.10"));
        assertThat(bucket(result, "by_exposure_type", "loan"))
                .containsEntry("utilized_amount", new BigDecimal("0.30"))
                .containsEntry("overdue_amount", new BigDecimal("0.02"));
    }

    @Test
    void shouldClampNegativeRecordUnsecuredAmountToZero() {
        Map<String, Object> result = service.getCustomerExposures("SUPPLIER", "owner", List.of());

        assertThat(records(result).get(0))
                .containsEntry("unsecured_amount", BigDecimal.ZERO)
                .containsEntry("maturity_date", null)
                .containsEntry("as_of_date", "2026-09-26");
    }

    @Test
    void shouldNotExpandBlankCustomerQueriesToAllExposures() {
        assertThat(service.getCustomerExposures("   ", "either", List.of()))
                .containsEntry("record_count", 0);
        assertThat(service.aggregateRiskExposure(List.of("", "   ")))
                .containsEntry("record_count", 0);
        Map<String, Object> selected = service.aggregateRiskExposure(List.of(" ", "SUPPLIER"));
        assertThat(selected).containsEntry("record_count", 1);
        assertThat(records(selected).get(0)).containsEntry("exposure_id", "2");
    }

    @Test
    void shouldNeverSumCurrenciesOrRepeatedSnapshotDates() {
        RiskExposure base = exposures().get(0);
        RiskExposureRepository repository = mock(RiskExposureRepository.class);
        List<RiskExposure> rows =
                java.util.stream.IntStream.range(0, 3)
                        .mapToObj(
                                i ->
                                        new RiskExposure(
                                                "mixed-" + i,
                                                base.ownerCustomerCode(),
                                                base.ownerCustomerName(),
                                                base.counterpartyCustomerCode(),
                                                base.counterpartyCustomerName(),
                                                base.exposureType(),
                                                base.instrumentType(),
                                                i == 1 ? "USD" : "CNY",
                                                base.exposureAmount(),
                                                base.utilizedAmount(),
                                                base.securedAmount(),
                                                base.overdueAmount(),
                                                base.provisionAmount(),
                                                0,
                                                base.maturityDate(),
                                                base.riskClassification(),
                                                base.collateralType(),
                                                base.confidence(),
                                                base.evidenceSource(),
                                                base.evidenceRef(),
                                                base.asOfDate().plusDays(i == 2 ? 1 : 0),
                                                true))
                        .toList();
        when(repository.findAllActive()).thenReturn(rows);
        Map<String, Object> result =
                new RiskExposureService(repository).aggregateRiskExposure(List.of("EVERGRANDE"));
        assertThat(result)
                .containsEntry("totals", null)
                .containsEntry("currency", null)
                .containsEntry("aggregation_status", "multiple_snapshots");
        assertThat((List<?>) result.get("amounts_by_date_and_currency")).hasSize(3);
    }

    private List<RiskExposure> exposures() {
        return List.of(
                exposure(
                        "1",
                        "EVERGRANDE",
                        "中国恒大集团",
                        "BANK",
                        "示例银行",
                        "loan",
                        "0.50",
                        "0.30",
                        "0.10",
                        "0.02",
                        "0.01",
                        "watch",
                        LocalDate.of(2027, 1, 1)),
                exposure(
                        "2",
                        "SUPPLIER",
                        "恒大供应链公司",
                        "EVERGRANDE",
                        "中国恒大集团",
                        "guarantee",
                        "0.10",
                        "0.10",
                        "0.20",
                        "0.00",
                        "0.00",
                        "normal",
                        null));
    }

    private RiskExposure exposure(
            String id,
            String ownerCode,
            String ownerName,
            String counterpartyCode,
            String counterpartyName,
            String type,
            String exposure,
            String utilized,
            String secured,
            String overdue,
            String provision,
            String risk,
            LocalDate maturity) {
        return new RiskExposure(
                id,
                ownerCode,
                ownerName,
                counterpartyCode,
                counterpartyName,
                type,
                "instrument",
                "CNY",
                new BigDecimal(exposure),
                new BigDecimal(utilized),
                new BigDecimal(secured),
                new BigDecimal(overdue),
                new BigDecimal(provision),
                0,
                maturity,
                risk,
                "collateral",
                0.6,
                "simulation",
                "模拟数据",
                LocalDate.of(2026, 9, 26),
                true);
    }

    @SuppressWarnings("unchecked")
    private List<Map<String, Object>> records(Map<String, Object> result) {
        return (List<Map<String, Object>>) result.get("records");
    }

    @SuppressWarnings("unchecked")
    private Map<String, Object> totals(Map<String, Object> result) {
        return (Map<String, Object>) result.get("totals");
    }

    @SuppressWarnings("unchecked")
    private Map<String, BigDecimal> bucket(
            Map<String, Object> result, String grouping, String name) {
        Map<String, Map<String, BigDecimal>> groups =
                (Map<String, Map<String, BigDecimal>>) result.get(grouping);
        return groups.get(name);
    }
}
