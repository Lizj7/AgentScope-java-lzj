package com.agentscope.platform.mcp.exposure;

import com.agentscope.platform.mcp.exposure.RiskExposureModels.RiskExposure;
import com.agentscope.platform.persistence.JsonColumnMapper;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.List;
import java.util.Map;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.stereotype.Repository;

@Repository
public class RiskExposureRepository {

    private static final String SELECT_ACTIVE = """
            SELECT id, owner_customer_code, owner_customer_name, counterparty_customer_code,
                   counterparty_customer_name, exposure_type, instrument_type, currency,
                   exposure_amount, utilized_amount, secured_amount, overdue_amount,
                   provision_amount, days_past_due, maturity_date, risk_classification,
                   collateral_type, confidence, evidence_source, evidence_ref, as_of_date,
                   metadata_json
            FROM bsg_customer_exposure
            WHERE status = 'active'
            ORDER BY id
            """;

    private final NamedParameterJdbcTemplate jdbcTemplate;

    private final JsonColumnMapper jsonColumnMapper;

    public RiskExposureRepository(
            NamedParameterJdbcTemplate jdbcTemplate,
            JsonColumnMapper jsonColumnMapper) {
        this.jdbcTemplate = jdbcTemplate;
        this.jsonColumnMapper = jsonColumnMapper;
    }

    public List<RiskExposure> findAllActive() {
        return jdbcTemplate.query(SELECT_ACTIVE, Map.of(), this::mapExposure);
    }

    private RiskExposure mapExposure(ResultSet resultSet, int rowNumber) throws SQLException {
        java.sql.Date maturityDate = resultSet.getDate("maturity_date");
        return new RiskExposure(
                resultSet.getString("id"),
                resultSet.getString("owner_customer_code"),
                resultSet.getString("owner_customer_name"),
                resultSet.getString("counterparty_customer_code"),
                resultSet.getString("counterparty_customer_name"),
                resultSet.getString("exposure_type"),
                resultSet.getString("instrument_type"),
                resultSet.getString("currency"),
                resultSet.getBigDecimal("exposure_amount"),
                resultSet.getBigDecimal("utilized_amount"),
                resultSet.getBigDecimal("secured_amount"),
                resultSet.getBigDecimal("overdue_amount"),
                resultSet.getBigDecimal("provision_amount"),
                resultSet.getInt("days_past_due"),
                maturityDate == null ? null : maturityDate.toLocalDate(),
                resultSet.getString("risk_classification"),
                resultSet.getString("collateral_type"),
                resultSet.getDouble("confidence"),
                resultSet.getString("evidence_source"),
                resultSet.getString("evidence_ref"),
                resultSet.getDate("as_of_date").toLocalDate(),
                jsonColumnMapper.objectNode(resultSet.getObject("metadata_json"))
                        .path("is_simulated").asBoolean(false));
    }
}
