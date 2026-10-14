package com.agentscope.platform.persistence.repository;

import com.agentscope.platform.persistence.mapper.BankCreditValidationMapper;
import com.agentscope.platform.persistence.mapper.BsgBankCreditFacilitySnapshotMapper;
import com.agentscope.platform.persistence.mapper.BsgBankCreditSnapshotBatchMapper;
import com.agentscope.platform.persistence.mapper.BsgBankCustomerMapper;
import com.agentscope.platform.persistence.projection.BankCreditFacilityProjection;
import com.agentscope.platform.persistence.support.JsonColumnMapper;
import com.fasterxml.jackson.databind.JsonNode;

import org.springframework.stereotype.Repository;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;

/** Reads bank identity and facilities independently: no exposure-based identity inference. */
@Repository
@lombok.RequiredArgsConstructor
public class BankCreditRepository {

    private final BsgBankCustomerMapper bsgBankCustomerMapper;

    private final BsgBankCreditSnapshotBatchMapper bsgBankCreditSnapshotBatchMapper;

    private final BankCreditValidationMapper bankCreditValidationMapper;

    private final BsgBankCreditFacilitySnapshotMapper bsgBankCreditFacilitySnapshotMapper;

    private final JsonColumnMapper jsonMapper;

    /** 查询并返回匹配的业务数据。 */
    public List<Customer> findCustomers(String bank, List<String> entities, LocalDate date) {
        if (entities.isEmpty()) {
            return List.of();
        }
        return bsgBankCustomerMapper.findCustomers(parameters(bank, entities, date)).stream()
                .map(
                        row ->
                                new Customer(
                                        row.getId(),
                                        row.getBankCustomerId(),
                                        row.getEntityCode(),
                                        row.getCustomerName(),
                                        row.getSourceSystem(),
                                        row.getSourceRef(),
                                        row.getSimulated(),
                                        row.getIndustryCode(),
                                        row.getIndustryName(),
                                        row.getRegionName(),
                                        row.getCustomerSize(),
                                        row.getCreditRating()))
                .toList();
    }

    /** 查询并返回匹配的业务数据。 */
    public List<Batch> findBatches(String bank, LocalDate date) {
        return bsgBankCreditSnapshotBatchMapper
                .findBatches(Map.of("bank", bank, "date", date))
                .stream()
                .map(
                        row ->
                                new Batch(
                                        row.getId(),
                                        row.getBatchStatus(),
                                        row.getCustomerDataComplete(),
                                        row.getCreditDataComplete(),
                                        row.getSourceSystem(),
                                        row.getSourceRef(),
                                        row.getSyncedAt().toString(),
                                        row.getSimulated()))
                .toList();
    }

    /** 处理 hasInvalidSnapshot 对应的业务逻辑。 */
    public boolean hasInvalidSnapshot(String bank, LocalDate date) {
        // Older TiDB installations can ignore CHECK declarations. Validate the source before
        // claiming coverage.
        Integer count =
                bankCreditValidationMapper.hasInvalidSnapshot(Map.of("bank", bank, "date", date));
        return count != null && count > 0;
    }

    /** 查询并返回匹配的业务数据。 */
    public List<Facility> findFacilities(String bank, List<String> entities, LocalDate date) {
        if (entities.isEmpty()) {
            return List.of();
        }
        // Bank ownership, business date, identity validity and completed batch are scoped before
        // reading amounts.
        return bsgBankCreditFacilitySnapshotMapper
                .findFacilities(parameters(bank, entities, date))
                .stream()
                .map(this::facility)
                .toList();
    }

    /** 处理 parameters 对应的业务逻辑。 */
    private Map<String, Object> parameters(String bank, List<String> entities, LocalDate date) {
        return Map.of("bank", bank, "entities", entities, "date", date);
    }

    /** 处理 facility 对应的业务逻辑。 */
    private Facility facility(BankCreditFacilityProjection row) {
        java.time.LocalDate maturity = row.getMaturityDate();
        return new Facility(
                row.getId(),
                row.getCustomerId(),
                row.getEntityCode(),
                row.getFacilityId(),
                row.getFacilityStatus(),
                row.getProductType(),
                row.getCurrency(),
                row.getGrantedLimit(),
                row.getDrawnBalance(),
                row.getUndrawnAmount(),
                row.getOffBalanceAmount(),
                maturity,
                row.getSourceSystem(),
                row.getSourceRef(),
                row.getSyncedAt().toString(),
                row.getSimulated(),
                jsonMapper.objectNode(row.getMetadataJson()));
    }

    /** Customer 类型，封装当前模块的数据与行为。 */
    public record Customer(
            String id,
            String bankCustomerId,
            String entityCode,
            String customerName,
            String sourceSystem,
            String sourceRef,
            boolean simulated,
            String industryCode,
            String industryName,
            String regionName,
            String customerSize,
            String creditRating) {}

    /** Batch 类型，封装当前模块的数据与行为。 */
    public record Batch(
            String id,
            String status,
            boolean customerDataComplete,
            boolean creditDataComplete,
            String sourceSystem,
            String sourceRef,
            String syncedAt,
            boolean simulated) {}

    /** Facility 类型，封装当前模块的数据与行为。 */
    public record Facility(
            String id,
            String customerId,
            String entityCode,
            String facilityId,
            String status,
            String productType,
            String currency,
            BigDecimal grantedLimit,
            BigDecimal drawnBalance,
            BigDecimal undrawnAmount,
            BigDecimal offBalanceAmount,
            LocalDate maturityDate,
            String sourceSystem,
            String sourceRef,
            String syncedAt,
            boolean simulated,
            JsonNode metadata) {}
}
