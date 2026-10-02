package com.agentscope.platform.runtime;

import com.agentscope.platform.config.PlatformProperties;
import java.util.Map;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.context.event.EventListener;
import org.springframework.dao.DataAccessException;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

@Component
public class RuntimeRecoveryService {

    private static final Logger LOGGER = LoggerFactory.getLogger(RuntimeRecoveryService.class);

    private final NamedParameterJdbcTemplate jdbcTemplate;

    private final PlatformProperties properties;

    public RuntimeRecoveryService(
            NamedParameterJdbcTemplate jdbcTemplate,
            PlatformProperties properties) {
        this.jdbcTemplate = jdbcTemplate;
        this.properties = properties;
    }

    @EventListener(ApplicationReadyEvent.class)
    @Transactional
    public void markExpiredJavaExecutionsFailed() {
        try {
            Map<String, Object> parameters = Map.of(
                    "leaseSeconds", properties.getRuntimeLeaseSeconds(),
                    "error", "Agent runtime lease expired; retry from the Java checkpoint");
            int sessions = jdbcTemplate.update(
                    """
                    UPDATE jng_agent_session
                    SET status = 'failed', finished_at = CURRENT_TIMESTAMP,
                        updated_at = CURRENT_TIMESTAMP
                    WHERE status = 'running'
                      AND JSON_UNQUOTE(JSON_EXTRACT(state_json, '$.runtime')) = 'agentscope-java'
                      AND updated_at < TIMESTAMPADD(SECOND, -:leaseSeconds, CURRENT_TIMESTAMP)
                    """,
                    parameters);
            int runs = jdbcTemplate.update(
                    """
                    UPDATE jng_agent_run run
                    JOIN jng_agent_session session ON session.id = run.session_id
                    SET run.status = 'failed', run.error_message = :error,
                        run.finished_at = CURRENT_TIMESTAMP, run.updated_at = CURRENT_TIMESTAMP
                    WHERE run.status IN ('queued', 'running')
                      AND session.status = 'failed'
                      AND JSON_UNQUOTE(JSON_EXTRACT(session.state_json, '$.runtime')) = 'agentscope-java'
                      AND run.updated_at < TIMESTAMPADD(SECOND, -:leaseSeconds, CURRENT_TIMESTAMP)
                    """,
                    parameters);
            if (sessions > 0 || runs > 0) {
                LOGGER.warn(
                        "Marked {} expired Java sessions and {} runs as failed",
                        sessions,
                        runs);
            }
        } catch (DataAccessException exception) {
            LOGGER.warn("Unable to scan expired AgentScope Java sessions", exception);
        }
    }
}
