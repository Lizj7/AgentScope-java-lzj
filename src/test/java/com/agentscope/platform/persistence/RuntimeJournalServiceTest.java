package com.agentscope.platform.persistence;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.contains;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import com.agentscope.platform.runtime.RuntimeModels.RuntimeCheckpoint;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.mockito.InOrder;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;

class RuntimeJournalServiceTest {

    @Test
    void shouldLockSessionBeforeRunWhenRenewingHeartbeat() {
        NamedParameterJdbcTemplate jdbcTemplate = mock(NamedParameterJdbcTemplate.class);
        RuntimeJournalService service = new RuntimeJournalService(
                jdbcTemplate,
                mock(JsonColumnMapper.class),
                mock(SessionCommandRepository.class));
        RuntimeCheckpoint checkpoint = checkpoint();
        Map<String, String> parameters = Map.of(
                "runId", checkpoint.runId(),
                "sessionId", checkpoint.sessionId());
        when(jdbcTemplate.queryForList(contains("FOR UPDATE"), eq(Map.of(
                        "id", checkpoint.sessionId()))))
                .thenReturn(List.of(Map.of("id", checkpoint.sessionId())));
        when(jdbcTemplate.update(contains("UPDATE jng_agent_run"), eq(parameters)))
                .thenReturn(1);
        when(jdbcTemplate.update(contains("UPDATE jng_agent_session"), eq(Map.of(
                        "sessionId", checkpoint.sessionId()))))
                .thenReturn(1);

        assertThat(service.heartbeat(checkpoint)).isTrue();

        InOrder order = inOrder(jdbcTemplate);
        order.verify(jdbcTemplate).queryForList(
                contains("FOR UPDATE"), eq(Map.of("id", checkpoint.sessionId())));
        order.verify(jdbcTemplate).update(
                contains("UPDATE jng_agent_run"), eq(parameters));
        order.verify(jdbcTemplate).update(
                contains("UPDATE jng_agent_session"),
                eq(Map.of("sessionId", checkpoint.sessionId())));
    }

    private RuntimeCheckpoint checkpoint() {
        ObjectMapper objectMapper = new ObjectMapper();
        return new RuntimeCheckpoint(
                "session-1",
                "run-1",
                "agent-1",
                "input",
                objectMapper.createObjectNode(),
                objectMapper.createObjectNode(),
                objectMapper.createObjectNode(),
                objectMapper.createArrayNode(),
                null);
    }
}
