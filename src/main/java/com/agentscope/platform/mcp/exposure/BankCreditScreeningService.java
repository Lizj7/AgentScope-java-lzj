package com.agentscope.platform.mcp.exposure;

import com.agentscope.platform.mcp.exposure.BankCreditRepository.Batch;
import com.agentscope.platform.mcp.exposure.BankCreditRepository.Customer;
import com.agentscope.platform.mcp.exposure.BankCreditRepository.Facility;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Separates bank membership, dated credit scope and missing evidence. */
@Service
public class BankCreditScreeningService {

    private final BankCreditRepository repository;

    public BankCreditScreeningService(BankCreditRepository repository) {
        this.repository = repository;
    }

    @Transactional(readOnly = true)
    public Map<String, Object> screen(String bankCode, List<String> customerCodes, LocalDate asOfDate) {
        String bank = requireCode(bankCode);
        if (asOfDate == null || customerCodes == null || customerCodes.size() > 500) {
            throw new IllegalArgumentException("An as_of_date and at most 500 customer codes are required");
        }
        List<String> codes = customerCodes.stream().map(BankCreditScreeningService::requireCode).distinct().toList();
        List<Batch> batches = repository.findBatches(bank, asOfDate);
        Batch batch = batches.isEmpty() ? null : batches.get(0);
        boolean ready = batch != null && "completed".equals(batch.status());
        if (ready && repository.hasInvalidSnapshot(bank, asOfDate)) {
            throw new IllegalStateException("Bank credit source data is inconsistent: check identity validity, "
                    + "bank ownership and nonnegative facility amounts before screening");
        }
        Map<String, List<Customer>> customers = repository.findCustomers(bank, codes, asOfDate).stream()
                .collect(Collectors.groupingBy(Customer::entityCode));
        Map<String, List<Facility>> facilities = repository.findFacilities(bank, codes, asOfDate).stream()
                .collect(Collectors.groupingBy(Facility::entityCode));
        List<Map<String, Object>> candidates = codes.stream().map(code -> candidate(code,
                customers.getOrDefault(code, List.of()), facilities.getOrDefault(code, List.of()), batch)).toList();
        Map<String, Object> result = new LinkedHashMap<>();
        result.put("bank_code", bank);
        result.put("as_of_date", asOfDate.toString());
        result.put("snapshot_status", batch == null ? "no_bank_records_at_date"
                : !ready ? "batch_not_completed"
                : batch.customerDataComplete() && batch.creditDataComplete() ? "complete" : "partial");
        result.put("batch", batch);
        result.put("scope_basis", "bank_customer_identity_and_credit_facility_snapshot");
        result.put("includes_undrawn_and_off_balance", true);
        result.put("candidates", candidates);
        result.put("bank_customer_codes", candidates.stream()
                .filter(value -> Boolean.TRUE.equals(value.get("is_bank_customer")))
                .map(value -> value.get("customer_code")).toList());
        result.put("credit_customer_codes", candidates.stream()
                .filter(value -> Boolean.TRUE.equals(value.get("in_credit_scope")))
                .map(value -> value.get("customer_code")).toList());
        result.put("amounts_by_currency", totals(candidates,
                ready && batch.customerDataComplete() && batch.creditDataComplete()));
        result.put("is_simulated", (batch != null && batch.simulated())
                || customers.values().stream().flatMap(List::stream).anyMatch(Customer::simulated)
                || facilities.values().stream().flatMap(List::stream).anyMatch(Facility::simulated));
        result.put("evidence_notice", "客户身份来自银行客户主表，授信范围来自同机构同日期的已完成快照。"
                + "无记录不等于非我行客户或无风险；仅在完整客户批次下才可判定未在客户名单。"
                + "已用信、未提款及表外金额分别返回，不跨币种相加，不从额度减余额推算未提款。"
                + "模拟标记逐笔保留，模拟结果不得用作真实业务结论。");
        return result;
    }

    private Map<String, Object> candidate(String code, List<Customer> customers, List<Facility> facilities,
            Batch batch) {
        boolean ready = batch != null && "completed".equals(batch.status());
        boolean identified = customers.size() == 1;
        List<String> gaps = new ArrayList<>();
        if (!ready) {
            gaps.add(batch == null ? "missing_snapshot_batch" : "batch_not_completed");
        } else {
            if (!batch.customerDataComplete()) {
                gaps.add("customer_data_incomplete");
            }
            if (!batch.creditDataComplete()) {
                gaps.add("credit_data_incomplete");
            }
        }
        if (customers.size() > 1) {
            gaps.add("ambiguous_customer_identity");
        }
        if (customers.isEmpty() && !(ready && batch.customerDataComplete())) {
            gaps.add("customer_identity_unverified");
        }
        if (facilities.stream().anyMatch(this::missingAmounts)) {
            gaps.add("facility_amounts_incomplete");
        }
        // Ambiguous identity is withheld for human review. Closed/expired facilities with balances still matter.
        List<Facility> positive = identified && ready ? facilities.stream()
                .filter(this::positiveBalance).toList() : List.of();
        String status;
        if (customers.size() > 1) {
            status = "ambiguous_customer_identity";
        } else if (!identified) {
            status = ready && batch.customerDataComplete() ? "not_bank_customer" : "no_customer_record";
        } else if (!positive.isEmpty()) {
            status = "credit_facility_matched";
        } else if (!ready || !batch.creditDataComplete() || facilities.stream().anyMatch(this::missingAmounts)) {
            status = "credit_scope_unverified";
        } else {
            status = "no_positive_credit_balance";
        }
        Map<String, Object> value = new LinkedHashMap<>();
        value.put("customer_code", code);
        value.put("customer_name", identified ? customers.get(0).customerName() : null);
        // null deliberately means unknown, distinct from a complete-list negative match.
        value.put("is_bank_customer", identified ? Boolean.TRUE
                : customers.isEmpty() && ready && batch.customerDataComplete() ? Boolean.FALSE : null);
        value.put("identity_records", customers);
        value.put("in_credit_scope", !positive.isEmpty());
        value.put("scope_status", status);
        value.put("data_gaps", gaps);
        value.put("records", facilities.stream().map(row -> creditRecord(row,
                (batch != null && batch.simulated()) || customers.stream().anyMatch(Customer::simulated))).toList());
        value.put("is_simulated", (batch != null && batch.simulated())
                || customers.stream().anyMatch(Customer::simulated)
                || facilities.stream().anyMatch(Facility::simulated));
        return value;
    }

    private boolean missingAmounts(Facility row) {
        return row.drawnBalance() == null || row.undrawnAmount() == null || row.offBalanceAmount() == null;
    }

    private boolean positiveBalance(Facility row) {
        return positive(row.drawnBalance()) || positive(row.undrawnAmount()) || positive(row.offBalanceAmount());
    }

    private boolean positive(BigDecimal amount) {
        return amount != null && amount.signum() > 0;
    }

    private Map<String, Object> creditRecord(Facility row, boolean contextSimulated) {
        Map<String, Object> value = new LinkedHashMap<>();
        value.put("facility_id", row.facilityId());
        value.put("snapshot_id", row.id());
        value.put("facility_status", row.status());
        value.put("product_type", row.productType());
        value.put("risk_metadata", row.metadata());
        value.put("currency", row.currency());
        value.put("granted_limit", row.grantedLimit());
        value.put("drawn_balance", row.drawnBalance());
        value.put("undrawn_amount", row.undrawnAmount());
        value.put("off_balance_amount", row.offBalanceAmount());
        value.put("maturity_date", row.maturityDate());
        value.put("source_system", row.sourceSystem());
        value.put("source_ref", row.sourceRef());
        value.put("synced_at", row.syncedAt());
        value.put("is_simulated", row.simulated() || contextSimulated);
        return value;
    }

    @SuppressWarnings("unchecked")
    private List<Map<String, Object>> totals(List<Map<String, Object>> candidates, boolean coverageComplete) {
        Map<String, Map<String, Object>> currencies = new LinkedHashMap<>();
        for (Map<String, Object> candidate : candidates) {
            if (!Boolean.TRUE.equals(candidate.get("in_credit_scope"))) {
                continue;
            }
            for (Map<String, Object> record : (List<Map<String, Object>>) candidate.get("records")) {
                String currency = record.get("currency").toString();
                Map<String, Object> totals = currencies.computeIfAbsent(currency, key -> {
                    Map<String, Object> value = new LinkedHashMap<>();
                    value.put("currency", key);
                    value.put("amounts_complete", coverageComplete);
                    value.put("is_simulated", false);
                    return value;
                });
                for (String field : List.of("drawn_balance", "undrawn_amount", "off_balance_amount")) {
                    BigDecimal amount = (BigDecimal) record.get(field);
                    if (amount == null) {
                        totals.put("amounts_complete", false);
                    } else {
                        totals.merge(field, amount, (left, right) -> ((BigDecimal) left).add((BigDecimal) right));
                    }
                }
                if (Boolean.TRUE.equals(record.get("is_simulated"))
                        || Boolean.TRUE.equals(candidate.get("is_simulated"))) {
                    totals.put("is_simulated", true);
                }
            }
        }
        return List.copyOf(currencies.values());
    }

    private static String requireCode(String code) {
        if (code == null || code.isBlank() || code.length() > 64) {
            throw new IllegalArgumentException("Bank and customer codes must be nonblank and at most 64 characters");
        }
        return code.strip();
    }
}
