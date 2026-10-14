package com.agentscope.platform.application;



import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.when;

import com.agentscope.platform.common.exception.ApiRequestException;
import com.agentscope.platform.dto.AgentRequests.AgentCreateRequest;
import com.agentscope.platform.dto.McpServerInput;
import com.agentscope.platform.dto.SkillRequests.SkillCreateRequest;
import com.agentscope.platform.persistence.repository.AgentCommandRepository;
import com.agentscope.platform.persistence.repository.AgentCommandRepository.SkillMcpRequirement;
import com.agentscope.platform.persistence.repository.AgentCommandRepository.SkillVersionBinding;
import com.agentscope.platform.persistence.repository.AgentQueryRepository;
import com.agentscope.platform.persistence.repository.McpServerCommandRepository;
import com.agentscope.platform.persistence.repository.McpServerQueryRepository;
import com.agentscope.platform.persistence.repository.SkillCommandRepository;
import com.agentscope.platform.persistence.repository.SkillQueryRepository;
import com.agentscope.platform.service.PlatformCommandService;
import com.agentscope.platform.workflow.WorkflowManifestValidator;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpStatus;

import java.util.List;
import java.util.Map;

@ExtendWith(MockitoExtension.class)
class PlatformCommandServiceValidationTest {

    @Mock private SkillCommandRepository skillCommandRepository;

    @Mock private SkillQueryRepository skillQueryRepository;

    @Mock private McpServerCommandRepository mcpServerCommandRepository;

    @Mock private McpServerQueryRepository mcpServerQueryRepository;

    @Mock private AgentCommandRepository agentCommandRepository;

    @Mock private AgentQueryRepository agentQueryRepository;

    private PlatformCommandService service;

    @BeforeEach
    void setUp() {
        service =
                new PlatformCommandService(
                        skillCommandRepository,
                        skillQueryRepository,
                        mcpServerCommandRepository,
                        mcpServerQueryRepository,
                        agentCommandRepository,
                        agentQueryRepository,
                        new WorkflowManifestValidator());
    }

    @Test
    void shouldRequireExactlyOneOrchestrator() {
        AgentCreateRequest request = agentRequest(null, List.of(), List.of());

        assertUnprocessable(() -> service.createAgent(request), "orchestrator_skill");
    }

    @Test
    void shouldRejectASkillWithTheWrongBindingRole() {
        when(agentCommandRepository.findSkillVersions(List.of("version-1")))
                .thenReturn(
                        List.of(
                                new SkillVersionBinding(
                                        "version-1",
                                        "skill-1",
                                        "capability-skill",
                                        "capability",
                                        1)));

        assertUnprocessable(
                () -> service.createAgent(agentRequest("version-1", List.of(), List.of())),
                "invalid_skill_roles");
    }

    @Test
    void shouldRejectMissingSkillMcpDependencies() {
        when(agentCommandRepository.findSkillVersions(List.of("version-1")))
                .thenReturn(
                        List.of(
                                new SkillVersionBinding(
                                        "version-1",
                                        "skill-1",
                                        "orchestrator-skill",
                                        "orchestrator",
                                        1)));
        when(agentCommandRepository.findMcpServers(List.of())).thenReturn(List.of());
        when(agentCommandRepository.findRequiredMcpDependencies(List.of("skill-1")))
                .thenReturn(
                        List.of(
                                new SkillMcpRequirement(
                                        "skill-1",
                                        "server-1",
                                        "customer-relations",
                                        List.of("search_customers"))));

        assertUnprocessable(
                () -> service.createAgent(agentRequest("version-1", List.of(), List.of())),
                "missing_mcp_dependencies");
    }

    @Test
    void shouldRejectInvalidPublishedOrchestratorWorkflow() {
        SkillCreateRequest request =
                new SkillCreateRequest(
                        "invalid-orchestrator",
                        "Invalid orchestrator",
                        "description",
                        "orchestrator",
                        "# missing frontmatter",
                        true,
                        List.of());

        assertUnprocessable(() -> service.createSkill(request), "invalid_workflow");
    }

    @Test
    void shouldRejectLiteralMcpSecretsInsteadOfEnvironmentReferences() {
        McpServerInput input =
                new McpServerInput(
                        "secure-mcp",
                        "Secure MCP",
                        "description",
                        "http",
                        null,
                        List.of(),
                        "https://example.invalid/mcp",
                        null,
                        Map.of(),
                        Map.of("Authorization", "Bearer literal-secret"),
                        List.of("search"),
                        30.0,
                        "active");

        assertUnprocessable(() -> service.createMcpServer(input), "header_env_refs_json");
    }

    private AgentCreateRequest agentRequest(
            String orchestratorVersionId,
            List<String> capabilityVersionIds,
            List<String> serverIds) {
        return new AgentCreateRequest(
                "agent",
                "description",
                "system prompt",
                "deepseek-chat",
                null,
                10,
                orchestratorVersionId,
                capabilityVersionIds,
                List.of(),
                serverIds);
    }

    private void assertUnprocessable(Runnable operation, String expectedDetail) {
        assertThatThrownBy(operation::run)
                .isInstanceOfSatisfying(
                        ApiRequestException.class,
                        exception -> {
                            assertThat(exception.getStatus())
                                    .isEqualTo(HttpStatus.UNPROCESSABLE_ENTITY);
                            assertThat(String.valueOf(exception.getDetail()))
                                    .contains(expectedDetail);
                        });
    }
}
