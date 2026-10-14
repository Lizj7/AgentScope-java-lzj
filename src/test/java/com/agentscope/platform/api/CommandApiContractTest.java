package com.agentscope.platform.api;





import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.agentscope.platform.common.exception.ApiExceptionHandler;
import com.agentscope.platform.common.exception.ApiRequestException;
import com.agentscope.platform.dto.AgentRequests.AgentBindingUpdateRequest;
import com.agentscope.platform.dto.AgentRequests.AgentCreateRequest;
import com.agentscope.platform.dto.AgentRequests.AgentUpdateRequest;
import com.agentscope.platform.dto.McpServerInput;
import com.agentscope.platform.dto.McpTestResult;
import com.agentscope.platform.dto.McpTestResult.McpToolView;
import com.agentscope.platform.dto.SkillBuilderRequests.SkillBuilderAssetRequest;
import com.agentscope.platform.dto.SkillBuilderRequests.SkillBuilderCreateRequest;
import com.agentscope.platform.dto.SkillBuilderRequests.SkillBuilderDraftRequest;
import com.agentscope.platform.dto.SkillBuilderRequests.SkillBuilderMessageRequest;
import com.agentscope.platform.dto.SkillBuilderRequests.SkillBuilderPublishRequest;
import com.agentscope.platform.dto.SkillRequests.SkillCreateRequest;
import com.agentscope.platform.dto.SkillRequests.SkillVersionCreateRequest;
import com.agentscope.platform.service.McpConnectionTestService;
import com.agentscope.platform.service.PlatformCommandService;
import com.agentscope.platform.service.PlatformQueryService;
import com.agentscope.platform.service.SkillBuilderCommandService;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import java.util.List;

@WebMvcTest(
        controllers = {
            SkillQueryController.class,
            AgentQueryController.class,
            McpServerQueryController.class,
            SkillBuilderQueryController.class
        })
@Import(ApiExceptionHandler.class)
class CommandApiContractTest {

    @Autowired private MockMvc mockMvc;

    @MockitoBean private PlatformQueryService queryService;

    @MockitoBean private PlatformCommandService commandService;

    @MockitoBean private com.agentscope.platform.service.SkillDeletionService deletions;

    @MockitoBean private SkillBuilderCommandService skillBuilderCommandService;

    @MockitoBean private McpConnectionTestService mcpConnectionTestService;

    @Test
    void shouldExposeSkillAndVersionDeletionAndReportBindingConflict() throws Exception {
        mockMvc.perform(delete("/api/v1/skills/skill-1")).andExpect(status().isNoContent());
        verify(deletions).deleteSkill("skill-1");
        mockMvc.perform(delete("/api/v1/skills/skill-1/versions/version-1"))
                .andExpect(status().isNoContent());
        verify(deletions).deleteVersion("skill-1", "version-1");
        org.mockito.Mockito.doThrow(
                        new ApiRequestException(
                                org.springframework.http.HttpStatus.CONFLICT,
                                java.util.Map.of("code", "skill_in_use", "message", "请先解除绑定")))
                .when(deletions)
                .deleteSkill("bound");
        mockMvc.perform(delete("/api/v1/skills/bound"))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.detail.code").value("skill_in_use"));
    }

    @Test
    void shouldExposeSkillWriteRoutes() throws Exception {
        mockMvc.perform(
                        post("/api/v1/skills")
                                .contentType(MediaType.APPLICATION_JSON)
                                .content(
                                        """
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

        mockMvc.perform(
                        post("/api/v1/skills/skill-1/versions")
                                .contentType(MediaType.APPLICATION_JSON)
                                .content(
                                        """
                                        {
                                          "markdown": "# Version 2",
                                          "change_note": "update",
                                          "publish": false
                                        }
                                        """))
                .andExpect(status().isCreated());
        verify(commandService)
                .createSkillVersion(eq("skill-1"), any(SkillVersionCreateRequest.class));
    }

    @Test
    void shouldExposeMcpWriteRoutes() throws Exception {
        String body =
                """
                {
                  "name": "customer_relations",
                  "display_name": "Customer relations",
                  "transport": "stdio",
                  "command": "java",
                  "args_json": ["-jar", "mcp.jar"]
                }
                """;

        mockMvc.perform(
                        post("/api/v1/mcp-servers")
                                .contentType(MediaType.APPLICATION_JSON)
                                .content(body))
                .andExpect(status().isCreated());
        verify(commandService).createMcpServer(any(McpServerInput.class));

        mockMvc.perform(
                        put("/api/v1/mcp-servers/server-1")
                                .contentType(MediaType.APPLICATION_JSON)
                                .content(body))
                .andExpect(status().isOk());
        verify(commandService).updateMcpServer(eq("server-1"), any(McpServerInput.class));

        when(mcpConnectionTestService.test("server-1"))
                .thenReturn(
                        new McpTestResult(
                                "ok",
                                "customer_relations",
                                List.of(new McpToolView("search_customers", "Search"))));
        mockMvc.perform(post("/api/v1/mcp-servers/server-1/test"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("ok"))
                .andExpect(jsonPath("$.tools[0].name").value("search_customers"));
        verify(mcpConnectionTestService).test("server-1");
    }

    @Test
    void shouldExposeAllSkillBuilderWriteRoutes() throws Exception {
        mockMvc.perform(
                        post("/api/v1/skill-builder/sessions")
                                .contentType(MediaType.APPLICATION_JSON)
                                .content("{\"initial_message\":\"Create a review skill\"}"))
                .andExpect(status().isCreated());
        verify(skillBuilderCommandService).createSession(any(SkillBuilderCreateRequest.class));

        mockMvc.perform(
                        post("/api/v1/skill-builder/sessions/builder-1/messages")
                                .contentType(MediaType.APPLICATION_JSON)
                                .content("{\"content\":\"Require human review\"}"))
                .andExpect(status().isOk());
        verify(skillBuilderCommandService)
                .sendMessage(eq("builder-1"), any(SkillBuilderMessageRequest.class));

        mockMvc.perform(
                        put("/api/v1/skill-builder/sessions/builder-1/draft")
                                .contentType(MediaType.APPLICATION_JSON)
                                .content(
                                        """
                                        {
                                          "suggested_name": "review-skill",
                                          "suggested_display_name": "Review skill",
                                          "suggested_description": "Review content",
                                          "suggested_skill_type": "capability",
                                          "draft_markdown": "# Review"
                                        }
                                        """))
                .andExpect(status().isOk());
        verify(skillBuilderCommandService)
                .updateDraft(eq("builder-1"), any(SkillBuilderDraftRequest.class));

        mockMvc.perform(
                        post("/api/v1/skill-builder/sessions/builder-1/assets")
                                .contentType(MediaType.APPLICATION_JSON)
                                .content(
                                        """
                                        {
                                          "resource_type": "reference",
                                          "relative_path": "references/rules.md",
                                          "content": "rules"
                                        }
                                        """))
                .andExpect(status().isCreated());
        verify(skillBuilderCommandService)
                .addAsset(eq("builder-1"), any(SkillBuilderAssetRequest.class));

        mockMvc.perform(delete("/api/v1/skill-builder/sessions/builder-1/assets/asset-1"))
                .andExpect(status().isNoContent());
        verify(skillBuilderCommandService).deleteAsset("builder-1", "asset-1");

        mockMvc.perform(
                        post("/api/v1/skill-builder/sessions/builder-1/publish")
                                .contentType(MediaType.APPLICATION_JSON)
                                .content(
                                        """
                                        {
                                          "name": "review-skill",
                                          "display_name": "Review skill",
                                          "description": "Review content",
                                          "skill_type": "capability",
                                          "markdown": "# Review",
                                          "mcp_server_ids": []
                                        }
                                        """))
                .andExpect(status().isOk());
        verify(skillBuilderCommandService)
                .publish(eq("builder-1"), any(SkillBuilderPublishRequest.class));
    }

    @Test
    void shouldExposeAgentWriteRoutes() throws Exception {
        String body =
                """
                {
                  "name": "Investigator",
                  "system_prompt": "Investigate safely",
                  "orchestrator_skill_version_id": "version-1",
                  "capability_skill_version_ids": [],
                  "mcp_server_ids": []
                }
                """;

        mockMvc.perform(
                        post("/api/v1/agents")
                                .contentType(MediaType.APPLICATION_JSON)
                                .content(body))
                .andExpect(status().isCreated());
        verify(commandService).createAgent(any(AgentCreateRequest.class));

        mockMvc.perform(
                        put("/api/v1/agents/agent-1")
                                .contentType(MediaType.APPLICATION_JSON)
                                .content(body))
                .andExpect(status().isOk());
        verify(commandService).updateAgent(eq("agent-1"), any(AgentUpdateRequest.class));

        mockMvc.perform(
                        put("/api/v1/agents/agent-1/skills")
                                .contentType(MediaType.APPLICATION_JSON)
                                .content(
                                        """
                                        {
                                          "orchestrator_skill_version_id": "version-1",
                                          "capability_skill_version_ids": [],
                                          "mcp_server_ids": []
                                        }
                                        """))
                .andExpect(status().isOk());
        verify(commandService)
                .replaceAgentBindings(eq("agent-1"), any(AgentBindingUpdateRequest.class));
    }

    @Test
    void shouldReturnFastApiStyleBodyValidationErrors() throws Exception {
        mockMvc.perform(
                        post("/api/v1/skills")
                                .contentType(MediaType.APPLICATION_JSON)
                                .content(
                                        """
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
        mockMvc.perform(
                        post("/api/v1/skills")
                                .contentType(MediaType.APPLICATION_JSON)
                                .content("{not-json"))
                .andExpect(status().isUnprocessableEntity())
                .andExpect(jsonPath("$.detail").value("请求内容格式不正确"));
    }
}
