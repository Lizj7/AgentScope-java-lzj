package com.agentscope.platform.integration;

import static org.assertj.core.api.Assertions.assertThat;

import com.agentscope.platform.domain.CutoverMode;
import com.agentscope.platform.runtime.RuntimeModels.RuntimeCheckpoint;
import com.agentscope.platform.runtime.RuntimeRecoveryService;
import com.agentscope.platform.service.CutoverService;
import com.agentscope.platform.service.RuntimeJournalService;
import com.fasterxml.jackson.databind.ObjectMapper;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.transaction.annotation.Transactional;

import java.util.UUID;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.NONE)
@EnabledIfEnvironmentVariable(named = "RUN_TIDB_INTEGRATION_TESTS", matches = "true")
class CutoverReadinessIntegrationTest {

    @Autowired private CutoverService cutoverService;

    @Autowired private JdbcTemplate jdbcTemplate;

    @Autowired private RuntimeJournalService journalService;

    @Autowired private ObjectMapper objectMapper;

    @MockitoBean private RuntimeRecoveryService runtimeRecoveryService;

    @Test
    void shouldClassifyExistingSessionsWithoutWritingDatabase() {
        var readiness = cutoverService.readiness();

        assertThat(readiness.mode()).isEqualTo(CutoverMode.DRAIN);
        assertThat(readiness.acceptsNewJavaSessions()).isFalse();
        assertThat(readiness.legacyRunning()).isEqualTo(count("running", false, false));
        assertThat(readiness.legacyWaitingHuman()).isEqualTo(count("waiting_human", false, false));
        assertThat(readiness.legacyRecoverableFailed()).isEqualTo(count("failed", false, true));
        assertThat(readiness.javaRunning()).isEqualTo(count("running", true, false));
        assertThat(readiness.javaWaitingHuman()).isEqualTo(count("waiting_human", true, false));
        assertThat(readiness.javaRecoverableFailed()).isEqualTo(count("failed", true, true));
    }

    @Test
    @Transactional
    void shouldAtomicallyClaimJavaRunLease() {
        String agentId =
                jdbcTemplate.queryForObject(
                        "SELECT id FROM pmg_agent ORDER BY created_at LIMIT 1", String.class);
        String sessionId = UUID.randomUUID().toString();
        String runId = UUID.randomUUID().toString();
        jdbcTemplate.update(
                """
                INSERT INTO jng_agent_session (
                    id, agent_id, title, status, input_text, state_json,
                    workflow_spec_json, workflow_state_json, binding_snapshot_json, started_at
                ) VALUES (?, ?, 'phase5 lease test', 'running', 'test',
                    JSON_OBJECT('runtime', 'agentscope-java', 'version', 1, 'agent_state', NULL),
                    JSON_OBJECT(), JSON_OBJECT(), JSON_ARRAY(), CURRENT_TIMESTAMP)
                """,
                sessionId,
                agentId);
        jdbcTemplate.update(
                """
                INSERT INTO jng_agent_run (
                    id, session_id, agent_id, run_type, status, input_text, model_name, started_at
                ) VALUES (?, ?, ?, 'workflow', 'queued', 'test', 'deepseek-chat', CURRENT_TIMESTAMP)
                """,
                runId,
                sessionId,
                agentId);
        RuntimeCheckpoint checkpoint =
                new RuntimeCheckpoint(
                        sessionId,
                        runId,
                        agentId,
                        "test",
                        objectMapper.createObjectNode(),
                        objectMapper.createObjectNode(),
                        objectMapper.createObjectNode(),
                        objectMapper.createArrayNode(),
                        null);

        assertThat(journalService.claimExecution(checkpoint)).isTrue();
        assertThat(journalService.claimExecution(checkpoint)).isFalse();
    }

    private int count(String status, boolean javaRuntime, boolean checkpointRequired) {
        String runtimeCondition =
                javaRuntime
                        ? "JSON_UNQUOTE(JSON_EXTRACT(state_json, '$.runtime')) = 'agentscope-java'"
                        : "(JSON_UNQUOTE(JSON_EXTRACT(state_json, '$.runtime')) IS NULL OR"
                              + " JSON_UNQUOTE(JSON_EXTRACT(state_json, '$.runtime')) <>"
                              + " 'agentscope-java')";
        String checkpointCondition =
                checkpointRequired
                        ? " AND state_json IS NOT NULL AND workflow_spec_json IS NOT NULL "
                                + "AND workflow_state_json IS NOT NULL"
                        : "";
        Integer value =
                jdbcTemplate.queryForObject(
                        "SELECT COUNT(*) FROM jng_agent_session WHERE status = ? AND "
                                + runtimeCondition
                                + checkpointCondition,
                        Integer.class,
                        status);
        return value == null ? 0 : value;
    }
}
