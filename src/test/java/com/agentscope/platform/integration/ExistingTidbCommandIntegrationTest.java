package com.agentscope.platform.integration;

import static org.assertj.core.api.Assertions.assertThat;

import com.agentscope.platform.api.dto.AgentRequests.AgentBindingUpdateRequest;
import com.agentscope.platform.api.dto.AgentRequests.AgentCreateRequest;
import com.agentscope.platform.api.dto.AgentRequests.AgentUpdateRequest;
import com.agentscope.platform.api.dto.AgentViews.AgentView;
import com.agentscope.platform.api.dto.McpServerInput;
import com.agentscope.platform.api.dto.McpServerView;
import com.agentscope.platform.api.dto.SkillRequests.SkillCreateRequest;
import com.agentscope.platform.api.dto.SkillRequests.SkillVersionCreateRequest;
import com.agentscope.platform.api.dto.SkillViews.SkillVersionView;
import com.agentscope.platform.api.dto.SkillViews.SkillView;
import com.agentscope.platform.application.PlatformCommandService;
import com.agentscope.platform.application.RuntimeCommandService;
import com.agentscope.platform.api.dto.RuntimeRequests.SessionCreateRequest;
import com.agentscope.platform.api.dto.SessionViews.AgentSessionView;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.transaction.annotation.Transactional;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.NONE)
@EnabledIfEnvironmentVariable(named = "RUN_TIDB_INTEGRATION_TESTS", matches = "true")
@Transactional
class ExistingTidbCommandIntegrationTest {

    @Autowired
    private PlatformCommandService commandService;

    @Autowired
    private RuntimeCommandService runtimeCommandService;

    @Autowired
    private JdbcTemplate jdbcTemplate;

    @Test
    void shouldRoundTripConfigurationWritesAndRollbackAfterTheTest() {
        String suffix = UUID.randomUUID().toString().substring(0, 8);
        McpServerInput mcpInput = new McpServerInput(
                "phase2-smoke-" + suffix,
                "Phase 2 smoke MCP",
                "transactional integration test",
                "stdio",
                "java",
                List.of("-version"),
                null,
                null,
                Map.of(),
                Map.of(),
                List.of("search_customers"),
                30.0,
                "active");
        McpServerView mcp = commandService.createMcpServer(mcpInput);
        assertThat(commandService.updateMcpServer(mcp.id(), mcpInput).id()).isEqualTo(mcp.id());

        SkillView orchestrator = commandService.createSkill(new SkillCreateRequest(
                "phase2-orchestrator-" + suffix,
                "Phase 2 orchestrator",
                "transactional integration test",
                "orchestrator",
                workflow("# Version 1"),
                true,
                List.of(mcp.id())));
        SkillVersionView versionTwo = commandService.createSkillVersion(
                orchestrator.id(),
                new SkillVersionCreateRequest(
                        workflow("# Version 2"),
                        "publish version 2",
                        true,
                        List.of(mcp.id())));
        SkillView capability = commandService.createSkill(new SkillCreateRequest(
                "phase2-capability-" + suffix,
                "Phase 2 capability",
                "transactional integration test",
                "capability",
                "# Capability",
                true,
                List.of(mcp.id())));

        assertThat(orchestrator.versions().get(0).markdown()).contains("Version 1");
        assertThat(versionTwo.versionNo()).isEqualTo(2);

        AgentCreateRequest createAgent = new AgentCreateRequest(
                "Phase 2 agent " + suffix,
                "transactional integration test",
                "Use only configured tools",
                "deepseek-chat",
                0.2,
                10,
                versionTwo.id(),
                List.of(capability.latestVersionId()),
                List.of(),
                List.of(mcp.id()));
        AgentView agent = commandService.createAgent(createAgent);
        assertThat(agent.bindings()).hasSize(2);
        assertThat(agent.mcpBindings()).hasSize(1);

        AgentUpdateRequest updateAgent = new AgentUpdateRequest(
                createAgent.name(),
                "updated description",
                createAgent.systemPrompt(),
                createAgent.modelName(),
                createAgent.temperature(),
                12,
                createAgent.orchestratorSkillVersionId(),
                createAgent.capabilitySkillVersionIds(),
                createAgent.mcpServerIds());
        assertThat(commandService.updateAgent(agent.id(), updateAgent).maxIterations())
                .isEqualTo(12);
        assertThat(commandService.replaceAgentBindings(
                agent.id(),
                new AgentBindingUpdateRequest(
                        versionTwo.id(),
                        List.of(capability.latestVersionId()),
                        List.of(mcp.id()))).bindings()).hasSize(2);

        AgentSessionView runtimeSession = runtimeCommandService.createSession(
                new SessionCreateRequest(agent.id(), "phase 3 transactional runtime smoke"));
        assertThat(runtimeSession.status()).isEqualTo("running");
        assertThat(runtimeSession.messages()).hasSize(1);
        String stateJson = jdbcTemplate.queryForObject(
                "SELECT CAST(state_json AS CHAR) FROM jng_agent_session WHERE id = ?",
                String.class,
                runtimeSession.id());
        String snapshotJson = jdbcTemplate.queryForObject(
                "SELECT CAST(binding_snapshot_json AS CHAR) FROM jng_agent_session WHERE id = ?",
                String.class,
                runtimeSession.id());
        assertThat(stateJson).contains("agentscope-java");
        assertThat(snapshotJson).contains("timeout_seconds", "search_customers");
    }

    private String workflow(String heading) {
        return """
                ---
                workflow:
                  version: 1
                  initial: investigate
                  stages:
                    investigate:
                      next: [done]
                      exit_requires:
                        tools: [search_customers]
                    done:
                      terminal: true
                ---
                %s
                """.formatted(heading);
    }
}
