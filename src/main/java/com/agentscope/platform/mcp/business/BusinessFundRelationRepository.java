package com.agentscope.platform.mcp.business;

import com.agentscope.platform.mcp.business.BusinessFundRelationModels.BusinessFundRelation;
import com.agentscope.platform.persistence.JsonColumnMapper;
import java.sql.Date;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.List;
import java.util.Map;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.stereotype.Repository;

@Repository
public class BusinessFundRelationRepository {

    private static final String SELECT_ACTIVE = """
            SELECT id, party_a_code, party_a_name, party_b_code, party_b_name,
                   business_relation_type, goods_service_direction, fund_direction,
                   amount, currency, period_start, period_end, relation_strength,
                   risk_weight, confidence, related_party_flag, report_id, evidence_page,
                   evidence_source, evidence_ref, metadata_json
            FROM bsg_business_fund_relation
            WHERE status = 'active'
            ORDER BY id
            """;

    private final NamedParameterJdbcTemplate jdbcTemplate;

    private final JsonColumnMapper jsonColumnMapper;

    public BusinessFundRelationRepository(
            NamedParameterJdbcTemplate jdbcTemplate,
            JsonColumnMapper jsonColumnMapper) {
        this.jdbcTemplate = jdbcTemplate;
        this.jsonColumnMapper = jsonColumnMapper;
    }

    public List<BusinessFundRelation> findAllActive() {
        return jdbcTemplate.query(SELECT_ACTIVE, Map.of(), this::mapRelation);
    }

    private BusinessFundRelation mapRelation(ResultSet resultSet, int rowNumber)
            throws SQLException {
        Date periodStart = resultSet.getDate("period_start");
        Date periodEnd = resultSet.getDate("period_end");
        Object evidencePage = resultSet.getObject("evidence_page");
        return new BusinessFundRelation(
                resultSet.getString("id"),
                resultSet.getString("party_a_code"),
                resultSet.getString("party_a_name"),
                resultSet.getString("party_b_code"),
                resultSet.getString("party_b_name"),
                resultSet.getString("business_relation_type"),
                resultSet.getString("goods_service_direction"),
                resultSet.getString("fund_direction"),
                resultSet.getBigDecimal("amount"),
                resultSet.getString("currency"),
                periodStart == null ? null : periodStart.toLocalDate(),
                periodEnd == null ? null : periodEnd.toLocalDate(),
                resultSet.getDouble("relation_strength"),
                resultSet.getDouble("risk_weight"),
                resultSet.getDouble("confidence"),
                resultSet.getBoolean("related_party_flag"),
                resultSet.getString("report_id"),
                evidencePage == null ? null : resultSet.getInt("evidence_page"),
                resultSet.getString("evidence_source"),
                resultSet.getString("evidence_ref"),
                jsonColumnMapper.objectNode(resultSet.getObject("metadata_json"))
                        .path("is_simulated").asBoolean(false));
    }
}
