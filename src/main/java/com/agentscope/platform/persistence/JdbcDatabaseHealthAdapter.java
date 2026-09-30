package com.agentscope.platform.persistence;

import com.agentscope.platform.domain.port.DatabaseHealthPort;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

@Repository
public class JdbcDatabaseHealthAdapter implements DatabaseHealthPort {

    private static final String HEALTH_QUERY = "SELECT 1";

    private final JdbcTemplate jdbcTemplate;

    public JdbcDatabaseHealthAdapter(JdbcTemplate jdbcTemplate) {
        this.jdbcTemplate = jdbcTemplate;
    }

    @Override
    public void checkConnectivity() {
        jdbcTemplate.queryForObject(HEALTH_QUERY, Integer.class);
    }
}
