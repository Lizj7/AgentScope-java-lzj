package com.agentscope.platform.persistence;

import com.agentscope.platform.api.dto.CustomerRelationView;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.List;
import java.util.Map;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.stereotype.Repository;

@Repository
public class CustomerRelationQueryRepository {

    private static final String BASE_QUERY = """
            SELECT id, source_customer_code, source_customer_name, target_customer_code,
                   target_customer_name, relation_type, relation_direction, ownership_pct,
                   relation_strength, risk_weight, confidence, evidence_source, evidence_ref,
                   status, metadata_json
            FROM (
                SELECT id, source_entity_code AS source_customer_code, source_entity_name AS source_customer_name,
                       target_entity_code AS target_customer_code, target_entity_name AS target_customer_name,
                       relation_type, relation_direction, ownership_pct, relation_strength, risk_weight,
                       confidence, evidence_source, evidence_ref, status, metadata_json
                FROM bsg_corporate_relation
                UNION ALL
                SELECT id, party_a_code, party_a_name, party_b_code, party_b_name,
                       business_relation_type, 'directed', NULL, relation_strength, risk_weight,
                       confidence, evidence_source, evidence_ref, status, metadata_json
                FROM bsg_business_fund_relation
            ) relations
            WHERE status = 'active'
            """;

    private final NamedParameterJdbcTemplate jdbcTemplate;

    private final JsonColumnMapper jsonColumnMapper;

    public CustomerRelationQueryRepository(
            NamedParameterJdbcTemplate jdbcTemplate,
            JsonColumnMapper jsonColumnMapper) {
        this.jdbcTemplate = jdbcTemplate;
        this.jsonColumnMapper = jsonColumnMapper;
    }

    public List<CustomerRelationView> findActive(String keyword) {
        if (keyword == null || keyword.isBlank()) {
            return jdbcTemplate.query(
                    BASE_QUERY + " ORDER BY relation_type",
                    Map.of(),
                    this::mapRelation);
        }
        String sql = BASE_QUERY + """
                 AND (
                    source_customer_code LIKE :keyword
                    OR source_customer_name LIKE :keyword
                    OR target_customer_code LIKE :keyword
                    OR target_customer_name LIKE :keyword
                 )
                ORDER BY relation_type
                """;
        return jdbcTemplate.query(sql, Map.of("keyword", "%" + keyword + "%"), this::mapRelation);
    }

    private CustomerRelationView mapRelation(ResultSet resultSet, int rowNumber) throws SQLException {
        return new CustomerRelationView(
                resultSet.getString("id"),
                resultSet.getString("source_customer_code"),
                resultSet.getString("source_customer_name"),
                resultSet.getString("target_customer_code"),
                resultSet.getString("target_customer_name"),
                resultSet.getString("relation_type"),
                resultSet.getString("relation_direction"),
                resultSet.getBigDecimal("ownership_pct"),
                resultSet.getDouble("relation_strength"),
                resultSet.getDouble("risk_weight"),
                resultSet.getDouble("confidence"),
                resultSet.getString("evidence_source"),
                resultSet.getString("evidence_ref"),
                resultSet.getString("status"),
                jsonColumnMapper.objectNode(resultSet.getObject("metadata_json")));
    }
}
