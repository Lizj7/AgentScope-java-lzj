package com.agentscope.platform.mcp;

import static org.assertj.core.api.Assertions.assertThat;

import com.agentscope.platform.PlatformApplication;
import io.agentscope.core.tool.mcp.McpClientBuilder;
import io.agentscope.core.tool.mcp.McpClientWrapper;
import io.modelcontextprotocol.spec.McpSchema;
import java.math.BigDecimal;
import java.nio.file.Path;
import java.nio.file.Files;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.SQLException;
import java.sql.Statement;
import java.time.Duration;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class BusinessMcpStdioIntegrationTest {

    @TempDir
    Path tempDirectory;

    private String databaseUrl;

    @BeforeEach
    void setUpDatabase() throws Exception {
        databaseUrl = "jdbc:h2:file:" + tempDirectory.resolve("business-mcp")
                + ";MODE=MySQL;DATABASE_TO_LOWER=TRUE";
        try (Connection connection = DriverManager.getConnection(databaseUrl, "sa", "");
                Statement statement = connection.createStatement()) {
            statement.execute("""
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
            statement.execute("""
                    INSERT INTO bsg_corporate_relation VALUES (
                        'relation-1', 'EVERGRANDE', '中国恒大集团', 'PROPERTY', '恒大地产集团',
                        'ownership', 'directed', 60.0000, 0.8, 0.9, 0.6,
                        'simulation', '模拟关系数据', 'active', '{"is_simulated":true}'
                    )
                    """);
            statement.execute("""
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
            statement.execute("""
                    INSERT INTO bsg_business_fund_relation VALUES (
                        'business-relation-1', 'SUPPLIER', '模拟供应商',
                        'PROPERTY', '恒大地产集团', 'SUPPLIER_TO',
                        'a_to_b', 'b_to_a', 100.10, 'CNY',
                        DATE '2025-01-01', DATE '2025-12-31', 0.8, 0.9, 0.6,
                        FALSE, 'DD-001', 18, 'simulation', '模拟尽调数据',
                        'active', '{"is_simulated":true}'
                    )
                    """);
            statement.execute("""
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
            statement.execute("""
                    INSERT INTO bsg_customer_exposure VALUES (
                        'exposure-1', 'EVERGRANDE', '中国恒大集团', 'BANK', '示例银行',
                        'loan', 'working_capital_loan', 'CNY', 100.10, 80.08, 30.03,
                        10.01, 5.00, 30, DATE '2027-01-01', 'watch', 'property', 0.6,
                        'simulation', '模拟敞口数据', DATE '2026-09-26', 'active',
                        '{"is_simulated":true}'
                    )
                    """);
            for (String script : List.of("scripts/sql/migrations/V0009__bank_customer_credit.sql",
                    "scripts/sql/migrations/V0012__bank_customer_profiles.sql",
                    "scripts/sql/seed_hangzhou_bank_credit_demo.sql")) {
                String content = Files.readString(Path.of(script))
                        .replace("UTC_TIMESTAMP()", "CURRENT_TIMESTAMP");
                for (String sql : content.split(";")) {
                    if (!sql.isBlank()) {
                        statement.execute(sql);
                    }
                }
            }
        }
    }

    @Test
    void shouldConnectAndCallCustomerRelationJavaMcpOverStdio() {
        try (McpClientWrapper client = client("customer-relations")) {
            client.initialize().block();
            assertThat(toolNames(client)).containsExactly(
                    "search_customers", "get_related_companies", "get_relation_path");

            McpSchema.CallToolResult result = client.callTool(
                    "get_related_companies",
                    Map.of("customer", "EVERGRANDE", "max_depth", 1)).block();
            assertThat(result).isNotNull();
            assertThat(result.isError()).isFalse();
            assertThat(structured(result)).containsEntry(
                    "evidence_notice",
                    "全部为模拟工商、股权和控制关系数据，仅用于流程演示，不代表真实存续关系或控制结论。");
            assertThat(structuredList(result, "relations")).hasSize(1);
        }
    }

    @Test
    void shouldConnectAndCallBusinessFundRelationJavaMcpOverStdio() {
        try (McpClientWrapper client = client("business-fund-relations")) {
            client.initialize().block();
            assertThat(toolNames(client)).containsExactly(
                    "search_business_entities",
                    "get_business_partners",
                    "get_fund_flows",
                    "get_business_relation_path");

            McpSchema.CallToolResult result = client.callTool(
                    "get_business_partners",
                    Map.of("customer", "PROPERTY", "role", "upstream")).block();
            assertThat(result).isNotNull();
            assertThat(result.isError()).isFalse();
            assertThat(structuredList(result, "partners")).hasSize(1);
        }
    }

    @Test
    void shouldConnectAndCallRiskExposureJavaMcpOverStdio() {
        try (McpClientWrapper client = client("risk-exposures")) {
            client.initialize().block();
            assertThat(toolNames(client)).containsExactly(
                    "get_customer_exposures", "aggregate_risk_exposure", "screen_bank_credit_customers");

            McpSchema.CallToolResult result = client.callTool(
                    "aggregate_risk_exposure",
                    Map.of("customers", List.of("EVERGRANDE"))).block();
            assertThat(result).isNotNull();
            assertThat(result.isError()).isFalse();
            assertThat(structured(result)).containsEntry("record_count", 1)
                    .containsEntry("evidence_notice", RiskExposureNotice.VALUE);
            assertThat(new BigDecimal(totals(result).get("unsecured_amount").toString()))
                    .isEqualByComparingTo("50.05");

            McpSchema.CallToolResult scoped = client.callTool("screen_bank_credit_customers",
                    Map.of("bank_code", "HANGZHOU_BANK", "customer_codes", List.of("SIM_XINGLAN_AUTO", "SIM_XINGLAN"),
                            "as_of_date", "2026-09-30")).block();
            assertThat(scoped.isError()).isFalse();
            assertThat(structured(scoped)).containsEntry("snapshot_status", "partial");
            assertThat(structured(scoped).get("credit_customer_codes")).isEqualTo(List.of("SIM_XINGLAN_AUTO"));
            McpSchema.CallToolResult reversed = client.callTool("screen_bank_credit_customers",
                    Map.of("bank_code", "BANK", "customer_codes", List.of("EVERGRANDE"),
                            "as_of_date", "2026-09-26")).block();
            assertThat(structured(reversed)).containsEntry("snapshot_status", "no_bank_records_at_date");
            McpSchema.CallToolResult stale = client.callTool("screen_bank_credit_customers",
                    Map.of("bank_code", "HANGZHOU_BANK", "customer_codes", List.of("SIM_XINGLAN_AUTO"),
                            "as_of_date", "2026-09-29")).block();
            assertThat(structured(stale).get("credit_customer_codes")).isEqualTo(List.of());
        }
    }

    private McpClientWrapper client(String mode) {
        String javaExecutable = Path.of(System.getProperty("java.home"), "bin", "java").toString();
        String classpath = System.getProperty(
                "surefire.test.class.path",
                System.getProperty("java.class.path"));
        List<String> arguments = List.of(
                "-cp",
                classpath,
                PlatformApplication.class.getName(),
                "--platform.mcp-server=" + mode,
                "--spring.datasource.url=" + databaseUrl,
                "--spring.datasource.username=sa",
                "--spring.datasource.password=",
                "--spring.datasource.driver-class-name=org.h2.Driver",
                "--spring.datasource.hikari.maximum-pool-size=1");
        return McpClientBuilder.create(mode + "-test")
                .stdioTransport(javaExecutable, arguments, Map.of())
                .timeout(Duration.ofSeconds(10))
                .initializationTimeout(Duration.ofSeconds(10))
                .buildAsync()
                .block();
    }

    private List<String> toolNames(McpClientWrapper client) {
        List<McpSchema.Tool> tools = client.listTools().block();
        return tools == null ? List.of() : tools.stream().map(McpSchema.Tool::name).toList();
    }

    @SuppressWarnings("unchecked")
    private Map<String, Object> structured(McpSchema.CallToolResult result) {
        return (Map<String, Object>) result.structuredContent();
    }

    @SuppressWarnings("unchecked")
    private List<Map<String, Object>> structuredList(
            McpSchema.CallToolResult result,
            String field) {
        return (List<Map<String, Object>>) structured(result).get(field);
    }

    @SuppressWarnings("unchecked")
    private Map<String, Object> totals(McpSchema.CallToolResult result) {
        return (Map<String, Object>) structured(result).get("totals");
    }

    private static final class RiskExposureNotice {

        private static final String VALUE =
                "聚合结果完全基于模拟敞口记录，不代表真实客户或金融机构风险暴露。";

        private RiskExposureNotice() {
        }
    }
}
