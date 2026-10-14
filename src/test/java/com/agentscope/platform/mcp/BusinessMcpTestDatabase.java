package com.agentscope.platform.mcp;

import java.nio.file.Files;
import java.nio.file.Path;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.Statement;
import java.util.List;

final class BusinessMcpTestDatabase {

    private BusinessMcpTestDatabase() {}

    static String create(Path tempDirectory) throws Exception {
        String databaseUrl =
                "jdbc:h2:file:"
                        + tempDirectory.resolve("business-mcp")
                        + ";MODE=MySQL;DATABASE_TO_LOWER=TRUE";
        try (Connection connection = DriverManager.getConnection(databaseUrl, "sa", "");
                Statement statement = connection.createStatement()) {
            statement.execute(
                    """
                    CREATE TABLE bsg_corporate_relation (
                        id VARCHAR(36) PRIMARY KEY,
                        source_entity_code VARCHAR(64) NOT NULL,
                        source_entity_name VARCHAR(200) NOT NULL,
                        target_entity_code VARCHAR(64) NOT NULL,
                        target_entity_name VARCHAR(200) NOT NULL,
                        relation_type VARCHAR(40) NOT NULL,
                        relation_direction VARCHAR(20) NOT NULL,
                        ownership_pct DECIMAL(8, 4),
                        relation_strength DOUBLE NOT NULL,
                        risk_weight DOUBLE NOT NULL,
                        confidence DOUBLE NOT NULL,
                        evidence_source VARCHAR(100) NOT NULL,
                        evidence_ref VARCHAR(500) NOT NULL,
                        status VARCHAR(20) NOT NULL,
                        metadata_json VARCHAR(1000) NOT NULL
                    )
                    """);
            statement.execute(
                    """
                    INSERT INTO bsg_corporate_relation VALUES (
                        'relation-1', 'EVERGRANDE', '中国恒大集团', 'PROPERTY', '恒大地产集团',
                        'ownership', 'directed', 60.0000, 0.8, 0.9, 0.6,
                        'simulation', '模拟关系数据', 'active', '{"is_simulated":true}'
                    )
                    """);
            statement.execute(
                    """
                    CREATE TABLE bsg_business_fund_relation (
                        id VARCHAR(36) PRIMARY KEY,
                        party_a_code VARCHAR(64) NOT NULL,
                        party_a_name VARCHAR(200) NOT NULL,
                        party_b_code VARCHAR(64) NOT NULL,
                        party_b_name VARCHAR(200) NOT NULL,
                        business_relation_type VARCHAR(40) NOT NULL,
                        goods_service_direction VARCHAR(20) NOT NULL,
                        fund_direction VARCHAR(20) NOT NULL,
                        amount DECIMAL(20, 2),
                        currency VARCHAR(8) NOT NULL,
                        period_start DATE,
                        period_end DATE,
                        relation_strength DOUBLE NOT NULL,
                        risk_weight DOUBLE NOT NULL,
                        confidence DOUBLE NOT NULL,
                        related_party_flag BOOLEAN NOT NULL,
                        report_id VARCHAR(100) NOT NULL,
                        evidence_page INTEGER,
                        evidence_source VARCHAR(100) NOT NULL,
                        evidence_ref VARCHAR(500) NOT NULL,
                        status VARCHAR(20) NOT NULL,
                        metadata_json VARCHAR(1000) NOT NULL
                    )
                    """);
            statement.execute(
                    """
                    INSERT INTO bsg_business_fund_relation VALUES (
                        'business-relation-1', 'SUPPLIER', '模拟供应商',
                        'PROPERTY', '恒大地产集团', 'SUPPLIER_TO',
                        'a_to_b', 'b_to_a', 100.10, 'CNY',
                        DATE '2025-01-01', DATE '2025-12-31', 0.8, 0.9, 0.6,
                        FALSE, 'DD-001', 18, 'simulation', '模拟尽调数据',
                        'active', '{"is_simulated":true}'
                    )
                    """);
            statement.execute(
                    """
                    CREATE TABLE bsg_customer_exposure (
                        id VARCHAR(36) PRIMARY KEY,
                        owner_customer_code VARCHAR(64) NOT NULL,
                        owner_customer_name VARCHAR(200) NOT NULL,
                        counterparty_customer_code VARCHAR(64) NOT NULL,
                        counterparty_customer_name VARCHAR(200) NOT NULL,
                        exposure_type VARCHAR(40) NOT NULL,
                        instrument_type VARCHAR(80) NOT NULL,
                        currency VARCHAR(8) NOT NULL,
                        exposure_amount DECIMAL(20, 2) NOT NULL,
                        utilized_amount DECIMAL(20, 2) NOT NULL,
                        secured_amount DECIMAL(20, 2) NOT NULL,
                        overdue_amount DECIMAL(20, 2) NOT NULL,
                        provision_amount DECIMAL(20, 2) NOT NULL,
                        days_past_due INTEGER NOT NULL,
                        maturity_date DATE,
                        risk_classification VARCHAR(40) NOT NULL,
                        collateral_type VARCHAR(120) NOT NULL,
                        confidence DOUBLE NOT NULL,
                        evidence_source VARCHAR(100) NOT NULL,
                        evidence_ref VARCHAR(500) NOT NULL,
                        as_of_date DATE NOT NULL,
                        status VARCHAR(20) NOT NULL,
                        metadata_json VARCHAR(1000) NOT NULL
                    )
                    """);
            statement.execute(
                    """
                    INSERT INTO bsg_customer_exposure VALUES (
                        'exposure-1', 'EVERGRANDE', '中国恒大集团', 'BANK', '示例银行',
                        'loan', 'working_capital_loan', 'CNY', 100.10, 80.08, 30.03,
                        10.01, 5.00, 30, DATE '2027-01-01', 'watch', 'property', 0.6,
                        'simulation', '模拟敞口数据', DATE '2026-09-26', 'active',
                        '{"is_simulated":true}'
                    )
                    """);
            for (String script :
                    List.of(
                            "scripts/sql/migrations/V0009__bank_customer_credit.sql",
                            "scripts/sql/migrations/V0012__bank_customer_profiles.sql",
                            "scripts/sql/seed_hangzhou_bank_credit_demo.sql")) {
                String content =
                        Files.readString(Path.of(script))
                                .replace("UTC_TIMESTAMP()", "CURRENT_TIMESTAMP");
                for (String sql : content.split(";")) {
                    if (!sql.isBlank()) {
                        statement.execute(sql);
                    }
                }
            }
        }
        return databaseUrl;
    }
}
