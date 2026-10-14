package com.agentscope.platform.api;


import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.agentscope.platform.common.exception.ApiExceptionHandler;
import com.agentscope.platform.common.exception.ApiRequestException;
import com.agentscope.platform.dto.SessionViews.AgentSessionView;
import com.agentscope.platform.service.PlatformQueryService;
import com.agentscope.platform.service.RuntimeCommandService;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;

@WebMvcTest({SessionQueryController.class, RunQueryController.class, ApiExceptionHandler.class})
class RuntimeApiContractTest {

    @Autowired private MockMvc mockMvc;

    @MockitoBean private PlatformQueryService queryService;

    @MockitoBean private RuntimeCommandService commandService;

    @Test
    void shouldCreateSessionWithCompatibleSnakeCaseResponse() throws Exception {
        when(commandService.createSession(any())).thenReturn(session());

        mockMvc.perform(
                        post("/api/v1/sessions")
                                .contentType(MediaType.APPLICATION_JSON)
                                .content(
                                        "{\"agent_id\":\"agent-1\",\"input_text\":\"investigate\"}"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.agent_id").value("agent-1"))
                .andExpect(jsonPath("$.status").value("running"))
                .andExpect(jsonPath("$.stage_results").isArray());
    }

    @Test
    void shouldRejectBlankSessionInputLikeFastApi() throws Exception {
        mockMvc.perform(
                        post("/api/v1/sessions")
                                .contentType(MediaType.APPLICATION_JSON)
                                .content("{\"agent_id\":\"agent-1\",\"input_text\":\"\"}"))
                .andExpect(status().isUnprocessableEntity())
                .andExpect(jsonPath("$.detail").isArray());
    }

    @Test
    void shouldExposeHumanReviewValidationDetailsAs422() throws Exception {
        when(commandService.respond(any(), any(), any()))
                .thenThrow(
                        new ApiRequestException(
                                HttpStatus.UNPROCESSABLE_ENTITY,
                                Map.of(
                                        "code",
                                        "invalid_human_interaction_response",
                                        "message",
                                        "response.confirmed_data 必须是对象")));

        mockMvc.perform(
                        post("/api/v1/sessions/session-1/interactions/interaction-1/respond")
                                .contentType(MediaType.APPLICATION_JSON)
                                .content(
                                        "{\"response\":{\"schema_version\":1,\"action\":\"confirmed\","
                                            + "\"comment\":\"\"}}"))
                .andExpect(status().isUnprocessableEntity())
                .andExpect(jsonPath("$.detail.code").value("invalid_human_interaction_response"))
                .andExpect(jsonPath("$.detail.message").value("response.confirmed_data 必须是对象"));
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
                List.of(),
                List.of(),
                "deepseek-chat");
    }
}
