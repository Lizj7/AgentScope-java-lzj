package com.agentscope.platform.api;



import static org.hamcrest.Matchers.nullValue;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.agentscope.platform.common.exception.ApiExceptionHandler;
import com.agentscope.platform.common.exception.ResourceNotFoundException;
import com.agentscope.platform.dto.AgentViews.AgentView;
import com.agentscope.platform.service.McpConnectionTestService;
import com.agentscope.platform.service.PlatformCommandService;
import com.agentscope.platform.service.PlatformQueryService;
import com.agentscope.platform.service.SkillBuilderCommandService;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.dao.DataAccessResourceFailureException;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import java.time.LocalDateTime;
import java.util.List;
import java.util.stream.Stream;

@WebMvcTest(
        controllers = {
            SkillQueryController.class,
            AgentQueryController.class,
            McpServerQueryController.class,
            RunQueryController.class,
            SessionQueryController.class,
            SkillBuilderQueryController.class,
            CustomerRelationQueryController.class
        })
@Import(ApiExceptionHandler.class)
class QueryApiContractTest {

    private static final String TOO_LONG_KEYWORD = "a".repeat(101);

    @Autowired private MockMvc mockMvc;

    @MockitoBean private PlatformQueryService queryService;

    @MockitoBean private PlatformCommandService commandService;

    @MockitoBean private com.agentscope.platform.service.SkillDeletionService deletions;

    @MockitoBean private SkillBuilderCommandService skillBuilderCommandService;

    @MockitoBean private McpConnectionTestService mcpConnectionTestService;

    @BeforeEach
    void returnEmptyListsByDefault() {
        when(queryService.listSkills()).thenReturn(List.of());
        when(queryService.listAgents()).thenReturn(List.of());
        when(queryService.listMcpServers()).thenReturn(List.of());
        when(queryService.listRuns()).thenReturn(List.of());
        when(queryService.listSessions()).thenReturn(List.of());
        when(queryService.listSkillBuilderSessions()).thenReturn(List.of());
        when(queryService.listCustomerRelations(null)).thenReturn(List.of());
    }

    @ParameterizedTest
    @MethodSource("listPaths")
    void shouldExposePhaseOneListRoutes(String path) throws Exception {
        mockMvc.perform(get(path)).andExpect(status().isOk()).andExpect(content().json("[]"));
    }

    @Test
    void shouldKeepSnakeCaseAndNullFields() throws Exception {
        AgentView view =
                new AgentView(
                        "agent-1",
                        "demo",
                        "description",
                        "system prompt",
                        "deepseek",
                        "deepseek-chat",
                        null,
                        10,
                        "active",
                        LocalDateTime.of(2026, 9, 30, 12, 0),
                        LocalDateTime.of(2026, 9, 30, 12, 0),
                        List.of(),
                        List.of());
        when(queryService.getAgent("agent-1")).thenReturn(view);

        mockMvc.perform(get("/api/v1/agents/agent-1"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.model_provider").value("deepseek"))
                .andExpect(jsonPath("$.max_iterations").value(10))
                .andExpect(jsonPath("$.temperature").value(nullValue()))
                .andExpect(jsonPath("$.mcp_bindings").isArray());
    }

    @Test
    void shouldReturnFastApiStyleNotFoundResponse() throws Exception {
        when(queryService.getSkill("missing"))
                .thenThrow(new ResourceNotFoundException("SKILL 不存在"));

        mockMvc.perform(get("/api/v1/skills/missing"))
                .andExpect(status().isNotFound())
                .andExpect(content().contentType("application/json"))
                .andExpect(jsonPath("$.detail").value("SKILL 不存在"));
    }

    @Test
    void shouldReturnFastApiStyleValidationResponse() throws Exception {
        mockMvc.perform(get("/api/v1/customer-relations").param("keyword", TOO_LONG_KEYWORD))
                .andExpect(status().isUnprocessableEntity())
                .andExpect(jsonPath("$.detail").exists());
    }

    @Test
    void shouldReturnStableResponseWhenDatabaseIsUnavailable() throws Exception {
        when(queryService.listSkills())
                .thenThrow(new DataAccessResourceFailureException("connection refused"));

        mockMvc.perform(get("/api/v1/skills"))
                .andExpect(status().isServiceUnavailable())
                .andExpect(jsonPath("$.detail").value("数据库暂时不可用"));
    }

    private static Stream<String> listPaths() {
        return Stream.of(
                "/api/v1/skills",
                "/api/v1/agents",
                "/api/v1/mcp-servers",
                "/api/v1/runs",
                "/api/v1/sessions",
                "/api/v1/skill-builder/sessions",
                "/api/v1/customer-relations");
    }
}
