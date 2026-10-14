package com.agentscope.platform.persistence;

import static org.assertj.core.api.Assertions.assertThat;

import com.agentscope.platform.persistence.mapper.CustomerRelationQueryMapper;
import com.agentscope.platform.persistence.repository.CustomerRelationQueryRepository;
import com.agentscope.platform.persistence.support.JsonColumnMapper;
import com.agentscope.platform.support.MybatisTestSupport;
import com.fasterxml.jackson.databind.ObjectMapper;

import org.h2.jdbcx.JdbcDataSource;
import org.junit.jupiter.api.Test;
import org.springframework.jdbc.core.JdbcTemplate;

class CustomerRelationQueryRepositoryTest {

    @Test
    void shouldReadBothRelationDimensionsWithoutLegacyTableAndKeepKeywordFilter() {
        JdbcDataSource ds = new JdbcDataSource();
        ds.setURL("jdbc:h2:mem:relations-" + java.util.UUID.randomUUID() + ";MODE=MySQL");
        JdbcTemplate jdbc = new JdbcTemplate(ds);
        try (var connection = ds.getConnection()) {
            jdbc.execute(
                    """
                    CREATE TABLE bsg_corporate_relation (
                        id VARCHAR(36), source_entity_code VARCHAR(64), source_entity_name VARCHAR(200),
                        target_entity_code VARCHAR(64), target_entity_name VARCHAR(200), relation_type VARCHAR(40),
                        relation_direction VARCHAR(20), ownership_pct DECIMAL(8,4), relation_strength FLOAT,
                        risk_weight FLOAT, confidence FLOAT, evidence_source VARCHAR(100), evidence_ref VARCHAR(500),
                        status VARCHAR(20), metadata_json VARCHAR(1000))
                    """);
            jdbc.execute(
                    """
                    CREATE TABLE bsg_business_fund_relation (
                        id VARCHAR(36), party_a_code VARCHAR(64), party_a_name VARCHAR(200),
                        party_b_code VARCHAR(64), party_b_name VARCHAR(200), business_relation_type VARCHAR(40),
                        relation_strength FLOAT, risk_weight FLOAT, confidence FLOAT, evidence_source VARCHAR(100),
                        evidence_ref VARCHAR(500), status VARCHAR(20), metadata_json VARCHAR(1000))
                    """);
            jdbc.update(
                    "INSERT INTO bsg_corporate_relation VALUES"
                        + " ('c','A','主体','B','关联','EQUITY_HOLDING',"
                        + "'directed',60,0.8,0.9,0.95,'simulation','c-ref','active','{\"is_simulated\":true}')");
            jdbc.update(
                    "INSERT INTO bsg_business_fund_relation VALUES"
                        + " ('f','B','关联','C','供应商','SUPPLIER_TO',"
                        + "0.8,0.9,0.95,'simulation','f-ref','active','{\"is_simulated\":true}')");
            CustomerRelationQueryRepository repository =
                    new CustomerRelationQueryRepository(
                            MybatisTestSupport.mapper(
                                    CustomerRelationQueryMapper.class, jdbc.getDataSource()),
                            new JsonColumnMapper(new ObjectMapper()));
            assertThat(repository.findActive(null)).hasSize(2);
            assertThat(repository.findActive("供应商")).hasSize(1);
            assertThat(repository.findActive("供应商").get(0).sourceCustomerCode()).isEqualTo("B");
            assertThat(repository.findActive("missing")).isEmpty();
        } catch (java.sql.SQLException exception) {
            throw new IllegalStateException(exception);
        }
    }
}
