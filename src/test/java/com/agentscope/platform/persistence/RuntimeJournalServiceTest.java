package com.agentscope.platform.persistence;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import com.agentscope.platform.persistence.mapper.JngAgentRunEventMapper;
import com.agentscope.platform.persistence.mapper.JngAgentRunMapper;
import com.agentscope.platform.persistence.mapper.JngAgentSessionMapper;
import com.agentscope.platform.persistence.mapper.JngAgentStageResultMapper;
import com.agentscope.platform.persistence.mapper.JngHumanInteractionMapper;
import com.agentscope.platform.persistence.repository.SessionCommandRepository;
import com.agentscope.platform.persistence.support.JsonColumnMapper;
import com.agentscope.platform.runtime.RuntimeModels.RuntimeCheckpoint;
import com.agentscope.platform.service.RuntimeJournalService;
import com.fasterxml.jackson.databind.ObjectMapper;

import org.junit.jupiter.api.Test;
import org.mockito.InOrder;

import java.util.List;
import java.util.Map;

class RuntimeJournalServiceTest {

    @Test
    void shouldLockSessionBeforeRunWhenRenewingHeartbeat() {
        JngAgentRunMapper runMapper = mock(JngAgentRunMapper.class);
        JngAgentSessionMapper sessionMapper = mock(JngAgentSessionMapper.class);
        RuntimeJournalService service =
                new RuntimeJournalService(
                        runMapper,
                        sessionMapper,
                        mock(JngAgentStageResultMapper.class),
                        mock(JngAgentRunEventMapper.class),
                        mock(JngHumanInteractionMapper.class),
                        mock(JsonColumnMapper.class),
                        mock(SessionCommandRepository.class));
        RuntimeCheckpoint checkpoint = checkpoint();
        Map<String, String> parameters =
                Map.of(
                        "runId", checkpoint.runId(),
                        "sessionId", checkpoint.sessionId());
        when(sessionMapper.lockSessionId(eq(Map.of("id", checkpoint.sessionId()))))
                .thenReturn(List.of(checkpoint.sessionId()));
        when(runMapper.renewRunLease(eq(parameters))).thenReturn(1);
        when(sessionMapper.renewSessionLease(eq(Map.of("sessionId", checkpoint.sessionId()))))
                .thenReturn(1);

        assertThat(service.heartbeat(checkpoint)).isTrue();

        InOrder order = inOrder(sessionMapper, runMapper);
        order.verify(sessionMapper).lockSessionId(eq(Map.of("id", checkpoint.sessionId())));
        order.verify(runMapper).renewRunLease(eq(parameters));
        order.verify(sessionMapper)
                .renewSessionLease(eq(Map.of("sessionId", checkpoint.sessionId())));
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
