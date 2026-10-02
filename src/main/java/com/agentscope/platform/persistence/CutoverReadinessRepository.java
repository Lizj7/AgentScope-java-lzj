package com.agentscope.platform.persistence;

import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.LocalDateTime;
import java.util.List;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.stereotype.Repository;

@Repository
public class CutoverReadinessRepository {

    private static final String JAVA_RUNTIME = "agentscope-java";

    private final NamedParameterJdbcTemplate jdbcTemplate;

    public CutoverReadinessRepository(NamedParameterJdbcTemplate jdbcTemplate) {
        this.jdbcTemplate = jdbcTemplate;
    }

    public List<IncompleteSession> findIncompleteSessions() {
        return jdbcTemplate.query(
                """
                SELECT session.id, session.status, session.current_stage, session.updated_at,
                       JSON_UNQUOTE(JSON_EXTRACT(session.state_json, '$.runtime')) AS runtime_name,
                       CASE WHEN session.state_json IS NOT NULL
                                  AND session.workflow_spec_json IS NOT NULL
                                  AND session.workflow_state_json IS NOT NULL
                            THEN 1 ELSE 0 END AS checkpoint_available,
                       (SELECT COUNT(*)
                        FROM jng_human_interaction interaction
                        WHERE interaction.session_id = session.id
                          AND interaction.status = 'pending') AS pending_interactions
                FROM jng_agent_session session
                WHERE session.status IN ('running', 'waiting_human', 'failed')
                ORDER BY session.created_at, session.id
                """,
                IncompleteSession::from);
    }

    public record IncompleteSession(
            String sessionId,
            boolean javaRuntime,
            String status,
            String currentStage,
            boolean checkpointAvailable,
            int pendingInteractions,
            LocalDateTime updatedAt) {

        public String runtime() {
            return javaRuntime ? JAVA_RUNTIME : "legacy-or-unknown";
        }

        public boolean isRecoverableFailed() {
            return "failed".equals(status) && checkpointAvailable;
        }

        private static IncompleteSession from(ResultSet resultSet, int rowNumber)
                throws SQLException {
            return new IncompleteSession(
                    resultSet.getString("id"),
                    JAVA_RUNTIME.equals(resultSet.getString("runtime_name")),
                    resultSet.getString("status"),
                    resultSet.getString("current_stage"),
                    resultSet.getInt("checkpoint_available") == 1,
                    resultSet.getInt("pending_interactions"),
                    localDateTime(resultSet, "updated_at"));
        }

        private static LocalDateTime localDateTime(ResultSet resultSet, String column)
                throws SQLException {
            java.sql.Timestamp timestamp = resultSet.getTimestamp(column);
            return timestamp == null ? null : timestamp.toLocalDateTime();
        }
    }
}
