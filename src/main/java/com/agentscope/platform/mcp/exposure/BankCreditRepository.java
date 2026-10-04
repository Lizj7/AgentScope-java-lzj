package com.agentscope.platform.mcp.exposure;

import com.agentscope.platform.persistence.JsonColumnMapper;
import com.fasterxml.jackson.databind.JsonNode;
import java.math.BigDecimal;
import java.sql.Date;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.stereotype.Repository;

/** Reads bank identity and facilities independently: no exposure-based identity inference. */
@Repository
public class BankCreditRepository {

    private final NamedParameterJdbcTemplate jdbc;

    private final JsonColumnMapper jsonMapper;

    public BankCreditRepository(NamedParameterJdbcTemplate jdbc, JsonColumnMapper jsonMapper) {
        this.jdbc = jdbc;
        this.jsonMapper = jsonMapper;
    }

    public List<Customer> findCustomers(String bank, List<String> entities, LocalDate date) {
        if (entities.isEmpty()) {
            return List.of();
        }
        return jdbc.query("""
                SELECT id, bank_customer_id, entity_code, customer_name, source_system, source_ref, simulated,
                       industry_code, industry_name, region_name, customer_size, credit_rating
                FROM bsg_bank_customer
                WHERE bank_code = :bank AND entity_code IN (:entities) AND customer_status = 'active'
                  AND valid_from <= :date AND (valid_to IS NULL OR valid_to > :date)
                ORDER BY entity_code, bank_customer_id, id
                """, parameters(bank, entities, date), (row, index) -> new Customer(
                        row.getString("id"), row.getString("bank_customer_id"), row.getString("entity_code"),
                        row.getString("customer_name"), row.getString("source_system"), row.getString("source_ref"),
                        row.getBoolean("simulated"), row.getString("industry_code"), row.getString("industry_name"),
                        row.getString("region_name"), row.getString("customer_size"), row.getString("credit_rating")));
    }

    public List<Batch> findBatches(String bank, LocalDate date) {
        return jdbc.query("""
                SELECT id, bank_code, as_of_date, batch_status, customer_data_complete, credit_data_complete,
                       source_system, source_ref, synced_at, simulated
                FROM bsg_bank_credit_snapshot_batch WHERE bank_code = :bank AND as_of_date = :date
                """, Map.of("bank", bank, "date", Date.valueOf(date)), (row, index) -> new Batch(
                        row.getString("id"), row.getString("batch_status"), row.getBoolean("customer_data_complete"),
                        row.getBoolean("credit_data_complete"), row.getString("source_system"),
                        row.getString("source_ref"), row.getTimestamp("synced_at").toString(),
                        row.getBoolean("simulated")));
    }

    public boolean hasInvalidSnapshot(String bank, LocalDate date) {
        // Older TiDB installations can ignore CHECK declarations. Validate the source before claiming coverage.
        Integer count = jdbc.queryForObject("""
                SELECT
                    (SELECT COUNT(*) FROM bsg_bank_customer
                     WHERE bank_code = :bank AND customer_status = 'active'
                       AND valid_to IS NOT NULL AND valid_to <= valid_from)
                    +
                    (SELECT COUNT(*) FROM bsg_bank_credit_facility_snapshot f
                     JOIN bsg_bank_credit_snapshot_batch b ON b.id = f.batch_id
                     LEFT JOIN bsg_bank_customer c ON c.id = f.customer_id
                     WHERE b.bank_code = :bank AND b.as_of_date = :date AND b.batch_status = 'completed'
                       AND (c.id IS NULL OR c.bank_code <> b.bank_code OR c.customer_status <> 'active'
                            OR c.valid_from > b.as_of_date OR c.valid_to <= b.as_of_date
                            OR f.granted_limit < 0 OR f.drawn_balance < 0
                            OR f.undrawn_amount < 0 OR f.off_balance_amount < 0
                            OR TRIM(f.currency) = '' OR TRIM(f.facility_id) = ''))
                """, Map.of("bank", bank, "date", Date.valueOf(date)), Integer.class);
        return count != null && count > 0;
    }

    public List<Facility> findFacilities(String bank, List<String> entities, LocalDate date) {
        if (entities.isEmpty()) {
            return List.of();
        }
        // Bank ownership, business date, identity validity and completed batch are scoped before reading amounts.
        return jdbc.query("""
                SELECT f.*, c.entity_code
                FROM bsg_bank_credit_facility_snapshot f
                JOIN bsg_bank_credit_snapshot_batch b ON b.id = f.batch_id
                JOIN bsg_bank_customer c ON c.id = f.customer_id AND c.bank_code = b.bank_code
                WHERE b.bank_code = :bank AND b.as_of_date = :date AND b.batch_status = 'completed'
                  AND c.entity_code IN (:entities) AND c.customer_status = 'active'
                  AND c.valid_from <= :date AND (c.valid_to IS NULL OR c.valid_to > :date)
                ORDER BY c.entity_code, f.facility_id
                """, parameters(bank, entities, date), this::facility);
    }

    private Map<String, Object> parameters(String bank, List<String> entities, LocalDate date) {
        return Map.of("bank", bank, "entities", entities, "date", Date.valueOf(date));
    }

    private Facility facility(ResultSet row, int index) throws SQLException {
        Date maturity = row.getDate("maturity_date");
        return new Facility(row.getString("id"), row.getString("customer_id"), row.getString("entity_code"),
                row.getString("facility_id"), row.getString("facility_status"), row.getString("product_type"),
                row.getString("currency"), row.getBigDecimal("granted_limit"), row.getBigDecimal("drawn_balance"),
                row.getBigDecimal("undrawn_amount"), row.getBigDecimal("off_balance_amount"),
                maturity == null ? null : maturity.toLocalDate(), row.getString("source_system"),
                row.getString("source_ref"), row.getTimestamp("synced_at").toString(), row.getBoolean("simulated"),
                jsonMapper.objectNode(row.getObject("metadata_json")));
    }

    public record Customer(String id, String bankCustomerId, String entityCode, String customerName,
            String sourceSystem, String sourceRef, boolean simulated, String industryCode, String industryName,
            String regionName, String customerSize, String creditRating) {
    }

    public record Batch(String id, String status, boolean customerDataComplete, boolean creditDataComplete,
            String sourceSystem, String sourceRef, String syncedAt, boolean simulated) {
    }

    public record Facility(String id, String customerId, String entityCode, String facilityId, String status,
            String productType, String currency, BigDecimal grantedLimit, BigDecimal drawnBalance,
            BigDecimal undrawnAmount, BigDecimal offBalanceAmount, LocalDate maturityDate,
            String sourceSystem, String sourceRef, String syncedAt, boolean simulated, JsonNode metadata) {
    }
}
