package com.agentscope.platform.mcp.customer;

import com.agentscope.platform.mcp.customer.CustomerRelationModels.CustomerRelation;
import com.agentscope.platform.persistence.JsonColumnMapper;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.List;
import java.util.Map;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.stereotype.Repository;

@Repository
public class CustomerRelationRepository {

    private static final String SELECT_ACTIVE = """
            SELECT id, source_entity_code AS source_customer_code,
                   source_entity_name AS source_customer_name,
                   target_entity_code AS target_customer_code,
                   target_entity_name AS target_customer_name,
                   relation_type, relation_direction, ownership_pct,
                   relation_strength, risk_weight, confidence, evidence_source, evidence_ref,
                   metadata_json
            FROM bsg_corporate_relation
            WHERE status = 'active'
            ORDER BY id
            """;

    private final NamedParameterJdbcTemplate jdbcTemplate;

    private final JsonColumnMapper jsonColumnMapper;

    public CustomerRelationRepository(
            NamedParameterJdbcTemplate jdbcTemplate,
            JsonColumnMapper jsonColumnMapper) {
        this.jdbcTemplate = jdbcTemplate;
        this.jsonColumnMapper = jsonColumnMapper;
    }

    public List<CustomerRelation> findAllActive() {
        return jdbcTemplate.query(SELECT_ACTIVE, Map.of(), this::mapRelation);
    }

    private CustomerRelation mapRelation(ResultSet resultSet, int rowNumber) throws SQLException {
        return new CustomerRelation(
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
                jsonColumnMapper.objectNode(resultSet.getObject("metadata_json"))
                        .path("is_simulated").asBoolean(false));
    }
}
