package com.agentscope.platform.api;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.agentscope.platform.api.dto.SessionViews.AgentSessionView;
import com.agentscope.platform.application.PlatformQueryService;
import com.agentscope.platform.application.RuntimeCommandService;
import java.time.LocalDateTime;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

@WebMvcTest({SessionQueryController.class, RunQueryController.class, ApiExceptionHandler.class})
class RuntimeApiContractTest {

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private PlatformQueryService queryService;

    @MockitoBean
    private RuntimeCommandService commandService;

    @Test
    void shouldCreateSessionWithCompatibleSnakeCaseResponse() throws Exception {
        when(commandService.createSession(any())).thenReturn(session());

        mockMvc.perform(post("/api/v1/sessions")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"agent_id\":\"agent-1\",\"input_text\":\"investigate\"}"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.agent_id").value("agent-1"))
                .andExpect(jsonPath("$.status").value("running"))
                .andExpect(jsonPath("$.stage_results").isArray());
    }

    @Test
    void shouldRejectBlankSessionInputLikeFastApi() throws Exception {
        mockMvc.perform(post("/api/v1/sessions")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"agent_id\":\"agent-1\",\"input_text\":\"\"}"))
                .andExpect(status().isUnprocessableEntity())
                .andExpect(jsonPath("$.detail").isArray());
    }

    private AgentSessionView session() {
        LocalDateTime now = LocalDateTime.of(2026, 10, 1, 12, 0);
        return new AgentSessionView(
                "session-1",
                "agent-1",
                "investigate",
                "running",
                null,
                "investigate",
                null,
                now,
                null,
                now,
                now,
                null,
                null,
                List.of(),
                List.of());
    }
}
