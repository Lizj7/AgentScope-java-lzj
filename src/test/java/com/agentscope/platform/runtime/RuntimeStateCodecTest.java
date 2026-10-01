package com.agentscope.platform.runtime;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.fasterxml.jackson.databind.ObjectMapper;
import io.agentscope.core.state.AgentState;
import org.junit.jupiter.api.Test;

class RuntimeStateCodecTest {

    private final ObjectMapper objectMapper = new ObjectMapper();

    private final RuntimeStateCodec codec = new RuntimeStateCodec(objectMapper);

    @Test
    void shouldRoundTripJavaAgentState() {
        AgentState state = AgentState.builder()
                .userId("platform")
                .sessionId("session-1")
                .summary("checkpoint")
                .build();

        AgentState restored = codec.decode(codec.encode(state));

        assertThat(restored.getSessionId()).isEqualTo("session-1");
        assertThat(restored.getSummary()).isEqualTo("checkpoint");
    }

    @Test
    void shouldRejectLegacyPythonCheckpoint() throws Exception {
        assertThatThrownBy(() -> codec.decode(objectMapper.readTree("{\"context\":[]}")))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("cannot be resumed");
    }
}
