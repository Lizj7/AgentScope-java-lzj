package com.agentscope.platform.api;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.agentscope.platform.api.dto.AgentRequests.AgentBindingUpdateRequest;
import com.agentscope.platform.api.dto.AgentRequests.AgentCreateRequest;
import com.agentscope.platform.api.dto.AgentRequests.AgentUpdateRequest;
import com.agentscope.platform.api.dto.McpServerInput;
import com.agentscope.platform.api.dto.SkillRequests.SkillCreateRequest;
import com.agentscope.platform.api.dto.SkillRequests.SkillVersionCreateRequest;
import com.agentscope.platform.application.PlatformCommandService;
import com.agentscope.platform.application.PlatformQueryService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

@WebMvcTest(controllers = {
        SkillQueryController.class,
        AgentQueryController.class,
        McpServerQueryController.class
})
@Import(ApiExceptionHandler.class)
class CommandApiContractTest {

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private PlatformQueryService queryService;

    @MockitoBean
    private PlatformCommandService commandService;

    @Test
    void shouldExposeSkillWriteRoutes() throws Exception {
        mockMvc.perform(post("/api/v1/skills")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "name": "test-skill",
                                  "display_name": "Test skill",
                                  "description": "description",
                                  "skill_type": "capability",
                                  "markdown": "# Test"
                                }
                                """))
                .andExpect(status().isCreated());
        verify(commandService).createSkill(any(SkillCreateRequest.class));

        mockMvc.perform(post("/api/v1/skills/skill-1/versions")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "markdown": "# Version 2",
                                  "change_note": "update",
                                  "publish": false
                                }
                                """))
                .andExpect(status().isCreated());
        verify(commandService).createSkillVersion(
                eq("skill-1"), any(SkillVersionCreateRequest.class));
    }

    @Test
    void shouldExposeMcpWriteRoutes() throws Exception {
        String body = """
                {
                  "name": "customer_relations",
                  "display_name": "Customer relations",
                  "transport": "stdio",
                  "command": "java",
                  "args_json": ["-jar", "mcp.jar"]
                }
                """;

        mockMvc.perform(post("/api/v1/mcp-servers")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body))
                .andExpect(status().isCreated());
        verify(commandService).createMcpServer(any(McpServerInput.class));

        mockMvc.perform(put("/api/v1/mcp-servers/server-1")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body))
                .andExpect(status().isOk());
        verify(commandService).updateMcpServer(eq("server-1"), any(McpServerInput.class));
    }

    @Test
    void shouldExposeAgentWriteRoutes() throws Exception {
        String body = """
                {
                  "name": "Investigator",
                  "system_prompt": "Investigate safely",
                  "orchestrator_skill_version_id": "version-1",
                  "capability_skill_version_ids": [],
                  "mcp_server_ids": []
                }
                """;

        mockMvc.perform(post("/api/v1/agents")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body))
                .andExpect(status().isCreated());
        verify(commandService).createAgent(any(AgentCreateRequest.class));

        mockMvc.perform(put("/api/v1/agents/agent-1")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body))
                .andExpect(status().isOk());
        verify(commandService).updateAgent(eq("agent-1"), any(AgentUpdateRequest.class));

        mockMvc.perform(put("/api/v1/agents/agent-1/skills")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "orchestrator_skill_version_id": "version-1",
                                  "capability_skill_version_ids": [],
                                  "mcp_server_ids": []
                                }
                                """))
                .andExpect(status().isOk());
        verify(commandService).replaceAgentBindings(
                eq("agent-1"), any(AgentBindingUpdateRequest.class));
    }

    @Test
    void shouldReturnFastApiStyleBodyValidationErrors() throws Exception {
        mockMvc.perform(post("/api/v1/skills")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "name": "INVALID NAME",
                                  "display_name": "",
                                  "description": "",
                                  "markdown": ""
                                }
                                """))
                .andExpect(status().isUnprocessableEntity())
                .andExpect(jsonPath("$.detail").isArray())
                .andExpect(jsonPath("$.detail[0].loc[0]").value("body"));
    }

    @Test
    void shouldReturnStableErrorForMalformedJson() throws Exception {
        mockMvc.perform(post("/api/v1/skills")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{not-json"))
                .andExpect(status().isUnprocessableEntity())
                .andExpect(jsonPath("$.detail").value("Invalid request body"));
    }
}
