package com.agentscope.platform.api;

import static org.assertj.core.api.Assertions.assertThat;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.PropertyNamingStrategies;

import org.junit.jupiter.api.Test;

class HealthResponseJsonTest {

    @Test
    void shouldKeepSnakeCaseApiContract() throws Exception {
        ObjectMapper objectMapper = new ObjectMapper();
        objectMapper.setPropertyNamingStrategy(PropertyNamingStrategies.SNAKE_CASE);

        String json =
                objectMapper.writeValueAsString(
                        new HealthResponse("ok", "agentscope_platform", true));

        assertThat(json).contains("\"deepseek_configured\":true");
    }
}
