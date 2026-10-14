package com.agentscope.platform.api;

import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.agentscope.platform.common.exception.ApiExceptionHandler;
import com.agentscope.platform.domain.CutoverMode;
import com.agentscope.platform.dto.CutoverReadinessView;
import com.agentscope.platform.service.CutoverService;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import java.util.List;

@WebMvcTest({CutoverController.class, ApiExceptionHandler.class})
class CutoverApiContractTest {

    @Autowired private MockMvc mockMvc;

    @MockitoBean private CutoverService cutoverService;

    @Test
    void shouldExposeSnakeCaseCutoverReadiness() throws Exception {
        when(cutoverService.readiness())
                .thenReturn(
                        new CutoverReadinessView(
                                CutoverMode.DRAIN,
                                false,
                                true,
                                false,
                                false,
                                false,
                                false,
                                false,
                                false,
                                false,
                                false,
                                3,
                                1,
                                0,
                                0,
                                1,
                                0,
                                List.of(),
                                List.of(),
                                List.of()));

        mockMvc.perform(get("/api/v1/cutover/readiness"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.mode").value("DRAIN"))
                .andExpect(jsonPath("$.accepts_new_java_sessions").value(false))
                .andExpect(jsonPath("$.ready_for_full_cutover").value(false))
                .andExpect(jsonPath("$.legacy_running").value(3))
                .andExpect(jsonPath("$.java_waiting_human").value(1))
                .andExpect(jsonPath("$.incomplete_sessions").isArray());
    }
}
