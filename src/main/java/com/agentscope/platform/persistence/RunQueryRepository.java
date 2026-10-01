package com.agentscope.platform.persistence;

import com.agentscope.platform.api.dto.RunView;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

@Repository
public class RunQueryRepository {

    private static final String SELECT_RUNS = """
            SELECT id, agent_id, run_type, status, input_text, output_text,
                   error_message, model_name, started_at, finished_at, created_at
            FROM jng_agent_run
            ORDER BY created_at DESC
            LIMIT 100
            """;

    private final JdbcTemplate jdbcTemplate;

    public RunQueryRepository(JdbcTemplate jdbcTemplate) {
        this.jdbcTemplate = jdbcTemplate;
    }

    public List<RunView> findRecent() {
        return jdbcTemplate.query(SELECT_RUNS, RunQueryRepository::mapRun);
    }

    public Optional<RunView> findById(String runId) {
        String sql = """
                SELECT id, agent_id, run_type, status, input_text, output_text,
                       error_message, model_name, started_at, finished_at, created_at
                FROM jng_agent_run
                WHERE id = ?
                """;
        return jdbcTemplate.query(sql, RunQueryRepository::mapRun, runId).stream().findFirst();
    }

    private static RunView mapRun(ResultSet resultSet, int rowNumber) throws SQLException {
        return new RunView(
                resultSet.getString("id"),
                resultSet.getString("agent_id"),
                resultSet.getString("run_type"),
                resultSet.getString("status"),
                resultSet.getString("input_text"),
                resultSet.getString("output_text"),
                resultSet.getString("error_message"),
                resultSet.getString("model_name"),
                localDateTime(resultSet, "started_at"),
                localDateTime(resultSet, "finished_at"),
                localDateTime(resultSet, "created_at"));
    }

    private static LocalDateTime localDateTime(ResultSet resultSet, String column) throws SQLException {
        java.sql.Timestamp timestamp = resultSet.getTimestamp(column);
        return timestamp == null ? null : timestamp.toLocalDateTime();
    }
}
