package com.agentscope.platform.mcp.exposure;

import com.agentscope.platform.mcp.exposure.RiskExposureModels.RiskExposure;
import com.agentscope.platform.persistence.repository.RiskExposureRepository;

import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

/** RiskExposureService 业务服务，负责业务校验与流程协调。 */
@Service
@lombok.RequiredArgsConstructor
public class RiskExposureService implements RiskExposureQueries {

    static final String RECORDS_NOTICE =
            "全部为模拟风险敞口数据，仅用于演示流程和计算逻辑，不代表任何机构的真实授信、" + "贷款、担保、应收款或资产质量。";

    static final String AGGREGATE_NOTICE = "聚合结果完全基于模拟敞口记录，不代表真实客户或金融机构风险暴露。";

    private static final Set<String> ROLES = Set.of("owner", "counterparty", "either");

    private final RiskExposureRepository repository;

    /** 读取当前对象的配置或业务属性。 */
    public Map<String, Object> getCustomerExposures(
            String customer, String role, List<String> exposureTypes) {
        String normalizedRole = ROLES.contains(role) ? role : "either";
        Set<String> allowed = new HashSet<>(exposureTypes == null ? List.of() : exposureTypes);
        List<Map<String, Object>> records =
                repository.findAllActive().stream()
                        .filter(row -> roleMatches(row, customer, normalizedRole))
                        .filter(row -> allowed.isEmpty() || allowed.contains(row.exposureType()))
                        .map(this::record)
                        .toList();

        Map<String, Object> result = new LinkedHashMap<>();
        result.put("query", customer);
        result.put("role", normalizedRole);
        result.put("records", records);
        result.put("record_count", records.size());
        result.put("amount_unit", "currency units; see each record.currency");
        result.put("evidence_notice", RECORDS_NOTICE);
        return result;
    }

    /** 处理 aggregateRiskExposure 对应的业务逻辑。 */
    public Map<String, Object> aggregateRiskExposure(List<String> customers) {
        List<RiskExposure> selected =
                repository.findAllActive().stream()
                        .filter(
                                row ->
                                        customers.stream()
                                                .anyMatch(
                                                        customer ->
                                                                roleMatches(
                                                                        row, customer, "either")))
                        .toList();
        // A snapshot is a stock, not a flow: different dates and currencies cannot be added.
        Map<String, List<RiskExposure>> groups =
                selected.stream()
                        .collect(
                                java.util.stream.Collectors.groupingBy(
                                        row -> row.asOfDate() + ":" + row.currency(),
                                        LinkedHashMap::new,
                                        java.util.stream.Collectors.toList()));
        List<Map<String, Object>> snapshots =
                groups.values().stream().map(this::aggregateSnapshot).toList();
        Map<String, Object> result = new LinkedHashMap<>();
        result.put("customers", List.copyOf(customers));
        result.put("record_count", selected.size());
        result.put("amount_unit", "currency units");
        result.put(
                "aggregation_status", groups.size() > 1 ? "multiple_snapshots" : "single_snapshot");
        result.put("amounts_by_date_and_currency", snapshots);
        Map<String, Object> single = Map.of();
        if (snapshots.isEmpty()) {
            single = aggregateSnapshot(List.of());
        } else if (snapshots.size() == 1) {
            single = snapshots.get(0);
        }
        // Keep legacy totals only when a single snapshot makes them meaningful.
        result.put("currency", snapshots.size() == 1 ? snapshots.get(0).get("currency") : null);
        result.put("totals", snapshots.size() <= 1 ? single.get("totals") : null);
        result.put(
                "by_exposure_type", snapshots.size() <= 1 ? single.get("by_exposure_type") : null);
        result.put(
                "by_risk_classification",
                snapshots.size() <= 1 ? single.get("by_risk_classification") : null);
        result.put("records", selected.stream().map(this::record).toList());
        result.put("evidence_notice", AGGREGATE_NOTICE);
        result.put("aggregation_notice", "不同日期和币种分别汇总，多组快照不返回混合总额。");
        return result;
    }

    /** 处理 aggregateSnapshot 对应的业务逻辑。 */
    private Map<String, Object> aggregateSnapshot(List<RiskExposure> selected) {
        BigDecimal exposureAmount = sum(selected, RiskExposure::exposureAmount);
        BigDecimal utilizedAmount = sum(selected, RiskExposure::utilizedAmount);
        BigDecimal securedAmount = sum(selected, RiskExposure::securedAmount);
        BigDecimal overdueAmount = sum(selected, RiskExposure::overdueAmount);
        BigDecimal provisionAmount = sum(selected, RiskExposure::provisionAmount);

        Map<String, Object> totals = new LinkedHashMap<>();
        totals.put("exposure_amount", exposureAmount);
        totals.put("utilized_amount", utilizedAmount);
        totals.put("secured_amount", securedAmount);
        totals.put("overdue_amount", overdueAmount);
        totals.put("provision_amount", provisionAmount);
        // Preserve the legacy net aggregate: clamp after summing, unlike each record's amount.
        totals.put("unsecured_amount", nonNegative(utilizedAmount.subtract(securedAmount)));

        Map<String, Map<String, BigDecimal>> byType = new LinkedHashMap<>();
        Map<String, Map<String, BigDecimal>> byRisk = new LinkedHashMap<>();
        for (RiskExposure row : selected) {
            addToBucket(byType, row.exposureType(), row);
            addToBucket(byRisk, row.riskClassification(), row);
        }

        Map<String, Object> result = new LinkedHashMap<>();
        result.put("record_count", selected.size());
        result.put("as_of_date", selected.isEmpty() ? null : selected.get(0).asOfDate().toString());
        result.put("currency", selected.isEmpty() ? null : selected.get(0).currency());
        result.put("amount_unit", "currency units");
        result.put("totals", totals);
        result.put("by_exposure_type", byType);
        result.put("by_risk_classification", byRisk);
        result.put("records", selected.stream().map(this::record).toList());
        result.put("evidence_notice", AGGREGATE_NOTICE);
        return result;
    }

    /** 处理 roleMatches 对应的业务逻辑。 */
    private boolean roleMatches(RiskExposure row, String customer, String role) {
        String value = normalize(customer);
        // An empty substring matches every name; it must not expand the confirmed customer scope.
        if (value.isEmpty()) {
            return false;
        }
        boolean ownerMatch =
                value.equals(normalize(row.ownerCustomerCode()))
                        || value.equals(normalize(row.ownerCustomerName()))
                        || normalize(row.ownerCustomerName()).contains(value);
        boolean counterpartyMatch =
                value.equals(normalize(row.counterpartyCustomerCode()))
                        || value.equals(normalize(row.counterpartyCustomerName()))
                        || normalize(row.counterpartyCustomerName()).contains(value);
        return switch (role) {
            case "owner" -> ownerMatch;
            case "counterparty" -> counterpartyMatch;
            default -> ownerMatch || counterpartyMatch;
        };
    }

    /** 处理 record 对应的业务逻辑。 */
    private Map<String, Object> record(RiskExposure row) {
        Map<String, Object> result = new LinkedHashMap<>();
        result.put("exposure_id", row.id());
        result.put("owner_customer_code", row.ownerCustomerCode());
        result.put("owner_customer_name", row.ownerCustomerName());
        result.put("counterparty_customer_code", row.counterpartyCustomerCode());
        result.put("counterparty_customer_name", row.counterpartyCustomerName());
        result.put("exposure_type", row.exposureType());
        result.put("instrument_type", row.instrumentType());
        result.put("currency", row.currency());
        result.put("exposure_amount", row.exposureAmount());
        result.put("utilized_amount", row.utilizedAmount());
        result.put("secured_amount", row.securedAmount());
        result.put(
                "unsecured_amount",
                nonNegative(row.utilizedAmount().subtract(row.securedAmount())));
        result.put("overdue_amount", row.overdueAmount());
        result.put("provision_amount", row.provisionAmount());
        result.put("days_past_due", row.daysPastDue());
        result.put(
                "maturity_date", row.maturityDate() == null ? null : row.maturityDate().toString());
        result.put("risk_classification", row.riskClassification());
        result.put("collateral_type", row.collateralType());
        result.put("as_of_date", row.asOfDate().toString());
        result.put("confidence", row.confidence());
        result.put("evidence_source", row.evidenceSource());
        result.put("evidence_ref", row.evidenceRef());
        result.put("is_simulated", row.simulated());
        return result;
    }

    /** 处理 sum 对应的业务逻辑。 */
    private BigDecimal sum(
            List<RiskExposure> rows, java.util.function.Function<RiskExposure, BigDecimal> value) {
        return rows.stream().map(value).reduce(BigDecimal.ZERO, BigDecimal::add);
    }

    /** 处理 addToBucket 对应的业务逻辑。 */
    private void addToBucket(
            Map<String, Map<String, BigDecimal>> buckets, String key, RiskExposure row) {
        Map<String, BigDecimal> bucket =
                buckets.computeIfAbsent(
                        key,
                        ignored -> {
                            Map<String, BigDecimal> values = new LinkedHashMap<>();
                            values.put("utilized_amount", BigDecimal.ZERO);
                            values.put("overdue_amount", BigDecimal.ZERO);
                            return values;
                        });
        bucket.put("utilized_amount", bucket.get("utilized_amount").add(row.utilizedAmount()));
        bucket.put("overdue_amount", bucket.get("overdue_amount").add(row.overdueAmount()));
    }

    /** 处理 nonNegative 对应的业务逻辑。 */
    private BigDecimal nonNegative(BigDecimal value) {
        return value.max(BigDecimal.ZERO);
    }

    /** 归一化输入数据，保持接口与内部模型一致。 */
    private String normalize(String value) {
        return value.strip().toLowerCase(Locale.ROOT);
    }
}
