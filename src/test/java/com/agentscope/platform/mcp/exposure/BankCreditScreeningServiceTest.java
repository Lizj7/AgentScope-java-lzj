package com.agentscope.platform.mcp.exposure;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.agentscope.platform.persistence.mapper.BankCreditValidationMapper;
import com.agentscope.platform.persistence.mapper.BsgBankCreditFacilitySnapshotMapper;
import com.agentscope.platform.persistence.mapper.BsgBankCreditSnapshotBatchMapper;
import com.agentscope.platform.persistence.mapper.BsgBankCustomerMapper;
import com.agentscope.platform.persistence.repository.BankCreditRepository;
import com.agentscope.platform.persistence.support.JsonColumnMapper;
import com.agentscope.platform.support.MybatisTestSupport;
import com.fasterxml.jackson.databind.ObjectMapper;

import org.h2.jdbcx.JdbcDataSource;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.jdbc.core.JdbcTemplate;

import java.math.BigDecimal;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;

class BankCreditScreeningServiceTest {

    private static final LocalDate DATE = LocalDate.of(2026, 9, 30);

    private JdbcTemplate jdbc;

    private BankCreditScreeningService service;

    @BeforeEach
    void setUp() throws Exception {
        JdbcDataSource dataSource = new JdbcDataSource();
        dataSource.setURL(
                "jdbc:h2:mem:bank-"
                        + java.util.UUID.randomUUID()
                        + ";MODE=MySQL;DB_CLOSE_DELAY=-1");
        jdbc = new JdbcTemplate(dataSource);
        String schema =
                Files.readString(Path.of("scripts/sql/migrations/V0009__bank_customer_credit.sql"));
        schema +=
                "\n"
                        + Files.readString(
                                Path.of(
                                        "scripts/sql/migrations/V0012__bank_customer_profiles.sql"));
        for (String sql : schema.split(";")) {
            if (!sql.isBlank()) {
                jdbc.execute(sql);
            }
        }
        service =
                new BankCreditScreeningService(
                        new BankCreditRepository(
                                MybatisTestSupport.mapper(
                                        BsgBankCustomerMapper.class, jdbc.getDataSource()),
                                MybatisTestSupport.mapper(
                                        BsgBankCreditSnapshotBatchMapper.class,
                                        jdbc.getDataSource()),
                                MybatisTestSupport.mapper(
                                        BankCreditValidationMapper.class, jdbc.getDataSource()),
                                MybatisTestSupport.mapper(
                                        BsgBankCreditFacilitySnapshotMapper.class,
                                        jdbc.getDataSource()),
                                new JsonColumnMapper(new ObjectMapper())));
        batch("batch", "HANGZHOU_BANK", "2026-09-30", true);
        customer("drawn", "HANGZHOU_BANK", "DRAWN", "2026-01-01", null);
        customer("undrawn", "HANGZHOU_BANK", "UNDRAWN", "2026-01-01", null);
        customer("off", "HANGZHOU_BANK", "OFF", "2026-01-01", null);
        customer("zero", "HANGZHOU_BANK", "ZERO", "2026-01-01", null);
        facility("1", "batch", "drawn", "CNY", "80", "20", "0");
        facility("2", "batch", "undrawn", "USD", "0", "100", "0");
        facility("3", "batch", "off", "CNY", "0", "0", "50");
        facility("4", "batch", "zero", "CNY", "0", "0", "0");
    }

    @Test
    void shouldExposeCustomerProfileAndFacilityRiskMetadata() {
        jdbc.update(
                "UPDATE bsg_bank_customer SET industry_code = 'AUTO', industry_name = '汽车', "
                        + "credit_rating = 'A' WHERE id = 'drawn'");
        jdbc.update(
                "UPDATE bsg_bank_credit_facility_snapshot SET metadata_json = ? FORMAT JSON WHERE"
                        + " id = '1'",
                "{\"days_past_due\":60,\"is_simulated\":true}");
        Map<String, Object> result = service.screen("HANGZHOU_BANK", List.of("DRAWN"), DATE);
        BankCreditRepository.Customer identity =
                (BankCreditRepository.Customer)
                        ((List<?>) candidates(result).get(0).get("identity_records")).get(0);
        assertThat(identity.industryCode()).isEqualTo("AUTO");
        assertThat(identity.creditRating()).isEqualTo("A");
        com.fasterxml.jackson.databind.JsonNode metadata =
                (com.fasterxml.jackson.databind.JsonNode)
                        maps(candidates(result).get(0), "records").get(0).get("risk_metadata");
        assertThat(metadata.get("days_past_due").asInt()).isEqualTo(60);
    }

    @Test
    void shouldIntersectBankIdentityWithDatedFacilitiesAndSeparateCurrencies() {
        Map<String, Object> result =
                service.screen(
                        "HANGZHOU_BANK",
                        List.of("DRAWN", "UNDRAWN", "OFF", "ZERO", "UNKNOWN", "DRAW", "DRAWN"),
                        DATE);
        assertThat(result.get("credit_customer_codes"))
                .isEqualTo(List.of("DRAWN", "UNDRAWN", "OFF"));
        assertThat(result.get("bank_customer_codes"))
                .isEqualTo(List.of("DRAWN", "UNDRAWN", "OFF", "ZERO"));
        assertThat(result)
                .containsEntry("snapshot_status", "complete")
                .containsEntry("is_simulated", true);
        assertThat(candidates(result)).hasSize(6);
        assertThat(candidates(result).get(3))
                .containsEntry("scope_status", "no_positive_credit_balance");
        assertThat(candidates(result).get(4)).containsEntry("scope_status", "not_bank_customer");
        List<Map<String, Object>> totals = maps(result, "amounts_by_currency");
        assertThat(totals).hasSize(2);
        assertThat(totals.get(0).get("drawn_balance")).isEqualTo(new BigDecimal("80.00"));
        assertThat(totals.get(0).get("off_balance_amount")).isEqualTo(new BigDecimal("50.00"));
        assertThat(totals.get(1)).containsEntry("currency", "USD");
    }

    @Test
    void shouldKeepNoIdentityOrPartialCoverageAsUnknown() {
        jdbc.update(
                "UPDATE bsg_bank_credit_snapshot_batch SET customer_data_complete = FALSE, "
                        + "credit_data_complete = FALSE");
        Map<String, Object> result =
                service.screen("HANGZHOU_BANK", List.of("UNKNOWN", "ZERO", "DRAWN"), DATE);
        assertThat(result).containsEntry("snapshot_status", "partial");
        assertThat(maps(result, "amounts_by_currency").get(0))
                .containsEntry("amounts_complete", false);
        assertThat(candidates(result).get(0))
                .containsEntry("is_bank_customer", null)
                .containsEntry("scope_status", "no_customer_record");
        assertThat(candidates(result).get(1))
                .containsEntry("is_bank_customer", true)
                .containsEntry("scope_status", "credit_scope_unverified");
        assertThat(result.get("credit_customer_codes")).isEqualTo(List.of("DRAWN"));
    }

    @Test
    void shouldExcludeOtherBanksInvalidIdentitiesAndIncompleteBatches() {
        batch("other", "OTHER_BANK", "2026-09-30", true);
        customer("other", "OTHER_BANK", "OTHER", "2026-01-01", null);
        facility("other-f", "other", "other", "CNY", "999", "0", "0");
        customer("future", "HANGZHOU_BANK", "FUTURE", "2026-10-01", null);
        customer("expired", "HANGZHOU_BANK", "EXPIRED", "2026-01-01", "2026-09-30");
        facility("future-f", "batch", "future", "CNY", "999", "0", "0");
        facility("expired-f", "batch", "expired", "CNY", "999", "0", "0");
        // Invalid identity-date and cross-bank references must block a snapshot, not silently imply
        // zero.
        assertThatThrownBy(() -> service.screen("HANGZHOU_BANK", List.of("FUTURE"), DATE))
                .isInstanceOf(IllegalStateException.class);
        jdbc.update(
                "DELETE FROM bsg_bank_credit_facility_snapshot WHERE id IN ('future-f',"
                        + " 'expired-f')");
        assertThat(
                        service.screen("HANGZHOU_BANK", List.of("OTHER", "FUTURE", "EXPIRED"), DATE)
                                .get("credit_customer_codes"))
                .isEqualTo(List.of());
        facility("cross-f", "batch", "other", "CNY", "999", "0", "0");
        assertThatThrownBy(() -> service.screen("HANGZHOU_BANK", List.of("OTHER"), DATE))
                .isInstanceOf(IllegalStateException.class);
        jdbc.update("DELETE FROM bsg_bank_credit_facility_snapshot WHERE id = 'cross-f'");
        jdbc.update(
                "UPDATE bsg_bank_credit_snapshot_batch SET batch_status = 'loading' WHERE id ="
                        + " 'batch'");
        assertThat(service.screen("HANGZHOU_BANK", List.of("DRAWN"), DATE))
                .containsEntry("snapshot_status", "batch_not_completed")
                .containsEntry("credit_customer_codes", List.of());
        assertThat(service.screen("HANGZHOU_BANK", List.of("DRAWN"), DATE.minusDays(1)))
                .containsEntry("snapshot_status", "no_bank_records_at_date")
                .containsEntry("credit_customer_codes", List.of());
    }

    @Test
    void shouldRequireReviewForOverlappingIdentityAndMissingAmounts() {
        customer("duplicate", "HANGZHOU_BANK", "DRAWN", "2026-01-01", null);
        Map<String, Object> result = service.screen("HANGZHOU_BANK", List.of("DRAWN"), DATE);
        assertThat(result.get("credit_customer_codes")).isEqualTo(List.of());
        assertThat(candidates(result).get(0))
                .containsEntry("scope_status", "ambiguous_customer_identity");
        jdbc.update(
                "UPDATE bsg_bank_credit_facility_snapshot SET undrawn_amount = NULL WHERE id ="
                        + " '4'");
        assertThat(candidates(service.screen("HANGZHOU_BANK", List.of("ZERO"), DATE)).get(0))
                .containsEntry("scope_status", "credit_scope_unverified");
        jdbc.update(
                "UPDATE bsg_bank_credit_facility_snapshot SET facility_status = 'expired' WHERE id"
                        + " = '3'");
        assertThat(
                        service.screen("HANGZHOU_BANK", List.of("OFF"), DATE)
                                .get("credit_customer_codes"))
                .isEqualTo(List.of("OFF"));
    }

    @Test
    void shouldPropagateSimulationFromBatchAndIdentityToAmounts() {
        jdbc.update("UPDATE bsg_bank_customer SET simulated = FALSE");
        jdbc.update("UPDATE bsg_bank_credit_facility_snapshot SET simulated = FALSE");
        Map<String, Object> result = service.screen("HANGZHOU_BANK", List.of("DRAWN"), DATE);
        assertThat(candidates(result).get(0)).containsEntry("is_simulated", true);
        assertThat(maps(candidates(result).get(0), "records").get(0))
                .containsEntry("is_simulated", true);
        assertThat(maps(result, "amounts_by_currency").get(0)).containsEntry("is_simulated", true);
        jdbc.update("UPDATE bsg_bank_credit_snapshot_batch SET simulated = FALSE");
        jdbc.update("UPDATE bsg_bank_customer SET simulated = TRUE WHERE id = 'drawn'");
        assertThat(
                        maps(
                                        candidates(
                                                        service.screen(
                                                                "HANGZHOU_BANK",
                                                                List.of("DRAWN"),
                                                                DATE))
                                                .get(0),
                                        "records")
                                .get(0))
                .containsEntry("is_simulated", true);
    }

    @Test
    void shouldRejectInvalidInputsAndNegativeBalances() {
        assertThatThrownBy(() -> service.screen(" ", List.of("A"), DATE))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> service.screen("HANGZHOU_BANK", List.of(" "), DATE))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> service.screen("HANGZHOU_BANK", List.of("A"), null))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(
                        () ->
                                jdbc.update(
                                        "UPDATE bsg_bank_credit_facility_snapshot "
                                                + "SET drawn_balance = -1 WHERE id = '1'"))
                .isInstanceOf(org.springframework.dao.DataIntegrityViolationException.class);
    }

    @Test
    void shouldRejectInvalidSourceAmountsWhenDatabaseChecksAreUnavailable() {
        jdbc.execute(
                "ALTER TABLE bsg_bank_credit_facility_snapshot DROP CONSTRAINT"
                        + " ck_bank_facility_amounts");
        jdbc.update(
                "UPDATE bsg_bank_credit_facility_snapshot SET drawn_balance = -1 WHERE id = '1'");
        assertThatThrownBy(() -> service.screen("HANGZHOU_BANK", List.of("DRAWN"), DATE))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("非负");
    }

    private void customer(String id, String bank, String entity, String from, String to) {
        jdbc.update(
                """
                INSERT INTO bsg_bank_customer (id, bank_code, bank_customer_id, entity_code, customer_name,
                    customer_status, valid_from, valid_to, source_system, source_ref, simulated, synced_at)
                VALUES (?, ?, ?, ?, ?, 'active', ?, ?, 'test', 'test-ref', TRUE, CURRENT_TIMESTAMP)
                """,
                id,
                bank,
                id,
                entity,
                entity,
                from,
                to);
    }

    private void batch(String id, String bank, String date, boolean complete) {
        jdbc.update(
                """
                INSERT INTO bsg_bank_credit_snapshot_batch (id, bank_code, as_of_date, batch_status,
                    customer_data_complete, credit_data_complete, source_system, source_ref, simulated, synced_at)
                VALUES (?, ?, ?, 'completed', ?, ?, 'test', 'test-batch', TRUE, CURRENT_TIMESTAMP)
                """,
                id,
                bank,
                date,
                complete,
                complete);
    }

    private void facility(
            String id,
            String batch,
            String customer,
            String currency,
            String drawn,
            String undrawn,
            String offBalance) {
        jdbc.update(
                """
                INSERT INTO bsg_bank_credit_facility_snapshot (id, batch_id, customer_id, facility_id,
                    facility_status, product_type, currency, granted_limit, drawn_balance, undrawn_amount,
                    off_balance_amount, source_system, source_ref, simulated, synced_at)
                VALUES (?, ?, ?, ?, 'active', 'test', ?, 100, ?, ?, ?, 'test', 'test-facility', TRUE, CURRENT_TIMESTAMP)
                """,
                id,
                batch,
                customer,
                id,
                currency,
                new BigDecimal(drawn),
                new BigDecimal(undrawn),
                new BigDecimal(offBalance));
    }

    private List<Map<String, Object>> candidates(Map<String, Object> result) {
        return maps(result, "candidates");
    }

    @SuppressWarnings("unchecked")
    private List<Map<String, Object>> maps(Map<String, Object> result, String key) {
        return (List<Map<String, Object>>) result.get(key);
    }
}
