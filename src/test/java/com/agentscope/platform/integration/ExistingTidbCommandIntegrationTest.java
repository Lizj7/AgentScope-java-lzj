package com.agentscope.platform.integration;










import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;

import com.agentscope.platform.PlatformApplication;
import com.agentscope.platform.dto.AgentRequests.AgentBindingUpdateRequest;
import com.agentscope.platform.dto.AgentRequests.AgentCreateRequest;
import com.agentscope.platform.dto.AgentRequests.AgentUpdateRequest;
import com.agentscope.platform.dto.AgentViews.AgentView;
import com.agentscope.platform.dto.McpServerInput;
import com.agentscope.platform.dto.McpServerView;
import com.agentscope.platform.dto.RuntimeRequests.SessionCreateRequest;
import com.agentscope.platform.dto.SessionViews.AgentSessionView;
import com.agentscope.platform.dto.SkillBuilderRequests.SkillBuilderAssetRequest;
import com.agentscope.platform.dto.SkillBuilderRequests.SkillBuilderCreateRequest;
import com.agentscope.platform.dto.SkillBuilderRequests.SkillBuilderPublishRequest;
import com.agentscope.platform.dto.SkillRequests.SkillCreateRequest;
import com.agentscope.platform.dto.SkillRequests.SkillVersionCreateRequest;
import com.agentscope.platform.dto.SkillViews.SkillVersionView;
import com.agentscope.platform.dto.SkillViews.SkillView;
import com.agentscope.platform.mcp.business.BusinessFundRelationService;
import com.agentscope.platform.mcp.customer.CustomerRelationService;
import com.agentscope.platform.persistence.repository.RuntimeConfigurationRepository;
import com.agentscope.platform.service.McpConnectionTestService;
import com.agentscope.platform.service.PlatformCommandService;
import com.agentscope.platform.service.RuntimeCommandService;
import com.agentscope.platform.service.SkillBuilderCommandService;
import com.agentscope.platform.skillbuilder.SkillBuilderGenerator;
import com.agentscope.platform.skillbuilder.SkillBuilderModels.BuilderTurn;
import com.fasterxml.jackson.databind.ObjectMapper;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Map;
import java.util.UUID;

@SpringBootTest(
        webEnvironment = SpringBootTest.WebEnvironment.NONE,
        properties = {"platform.cutover-mode=FULL", "platform.cutover-enforce-readiness=false"})
@EnabledIfEnvironmentVariable(named = "RUN_TIDB_INTEGRATION_TESTS", matches = "true")
@Transactional
class ExistingTidbCommandIntegrationTest {

    @Autowired private PlatformCommandService commandService;

    @Autowired private RuntimeCommandService runtimeCommandService;

    @Autowired private SkillBuilderCommandService skillBuilderCommandService;

    @Autowired private McpConnectionTestService mcpConnectionTestService;

    @Autowired private CustomerRelationService customerRelationService;

    @Autowired private BusinessFundRelationService businessFundRelationService;

    @Autowired private JdbcTemplate jdbcTemplate;

    @Autowired private ObjectMapper objectMapper;

    @Autowired private RuntimeConfigurationRepository runtimeConfigurationRepository;

    @MockitoBean private SkillBuilderGenerator skillBuilderGenerator;

    @Test
    void shouldRoundTripConfigurationWritesAndRollbackAfterTheTest() throws Exception {
        String suffix = UUID.randomUUID().toString().substring(0, 8);
        when(skillBuilderGenerator.generate(any()))
                .thenReturn(
                        new BuilderTurn(
                                "Builder draft ready",
                                "# Builder draft",
                                "phase35-builder-" + suffix,
                                "Phase 3.5 builder",
                                "transactional builder integration test",
                                "capability",
                                100,
                                List.of(),
                                objectMapper.createArrayNode()));
        McpServerInput mcpInput =
                new McpServerInput(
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

        SkillView orchestrator =
                commandService.createSkill(
                        new SkillCreateRequest(
                                "phase2-orchestrator-" + suffix,
                                "Phase 2 orchestrator",
                                "transactional integration test",
                                "orchestrator",
                                workflow("# Version 1"),
                                true,
                                List.of(mcp.id())));
        SkillVersionView versionTwo =
                commandService.createSkillVersion(
                        orchestrator.id(),
                        new SkillVersionCreateRequest(
                                workflow("# Version 2"),
                                "publish version 2",
                                true,
                                List.of(mcp.id())));
        SkillView capability =
                commandService.createSkill(
                        new SkillCreateRequest(
                                "phase2-capability-" + suffix,
                                "Phase 2 capability",
                                "transactional integration test",
                                "capability",
                                "# Capability",
                                true,
                                List.of(mcp.id())));

        assertThat(orchestrator.versions().get(0).markdown()).contains("Version 1");
        assertThat(versionTwo.versionNo()).isEqualTo(2);

        AgentCreateRequest createAgent =
                new AgentCreateRequest(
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

        AgentUpdateRequest updateAgent =
                new AgentUpdateRequest(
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
        assertThat(
                        commandService
                                .replaceAgentBindings(
                                        agent.id(),
                                        new AgentBindingUpdateRequest(
                                                versionTwo.id(),
                                                List.of(capability.latestVersionId()),
                                                List.of(mcp.id())))
                                .bindings())
                .hasSize(2);

        AgentSessionView runtimeSession =
                runtimeCommandService.createSession(
                        new SessionCreateRequest(
                                agent.id(), "phase 3 transactional runtime smoke"));
        assertThat(runtimeSession.status()).isEqualTo("running");
        assertThat(runtimeSession.messages()).hasSize(1);
        String stateJson =
                jdbcTemplate.queryForObject(
                        "SELECT CAST(state_json AS CHAR) FROM jng_agent_session WHERE id = ?",
                        String.class,
                        runtimeSession.id());
        String snapshotJson =
                jdbcTemplate.queryForObject(
                        "SELECT CAST(binding_snapshot_json AS CHAR) FROM jng_agent_session WHERE id"
                            + " = ?",
                        String.class,
                        runtimeSession.id());
        assertThat(stateJson).contains("agentscope-java");
        var snapshot = objectMapper.readTree(snapshotJson);
        assertThat(snapshot.get(0).path("type").asText()).isEqualTo("agent");
        assertThat(snapshot.get(0).path("system_prompt").asText())
                .isEqualTo(createAgent.systemPrompt());
        assertThat(snapshotJson).contains("timeout_seconds", "search_customers");
        AgentUpdateRequest changedAgent =
                new AgentUpdateRequest(
                        createAgent.name(),
                        "changed after session creation",
                        "This prompt must not affect the existing session",
                        createAgent.modelName(),
                        createAgent.temperature(),
                        99,
                        createAgent.orchestratorSkillVersionId(),
                        createAgent.capabilitySkillVersionIds(),
                        createAgent.mcpServerIds());
        commandService.updateAgent(agent.id(), changedAgent);
        var pinnedAgent = runtimeConfigurationRepository.findPinnedAgent(agent.id(), snapshot);
        assertThat(pinnedAgent.systemPrompt()).isEqualTo(createAgent.systemPrompt());
        assertThat(pinnedAgent.maxIterations()).isEqualTo(12);

        var builder =
                skillBuilderCommandService.createSession(
                        new SkillBuilderCreateRequest("Create a transactional builder skill"));
        skillBuilderCommandService.addAsset(
                builder.id(),
                new SkillBuilderAssetRequest(
                        "reference",
                        "references/integration.md",
                        "integration resource",
                        "text/markdown"));
        SkillView builderSkill =
                skillBuilderCommandService.publish(
                        builder.id(),
                        new SkillBuilderPublishRequest(
                                "phase35-builder-" + suffix,
                                "Phase 3.5 builder",
                                "transactional builder integration test",
                                "capability",
                                "# Builder integration",
                                List.of(mcp.id())));
        assertThat(builderSkill.versions())
                .singleElement()
                .satisfies(version -> assertThat(version.assets()).hasSize(1));
        String objectKey =
                jdbcTemplate.queryForObject(
                        "SELECT object_key FROM pmg_skill_asset WHERE skill_version_id = ?",
                        String.class,
                        builderSkill.latestVersionId());
        assertThat(objectKey).startsWith("attachments/sha256/");
        assertThat(
                        jdbcTemplate.queryForObject(
                                "SELECT content FROM pmg_skill_asset WHERE skill_version_id = ?",
                                String.class,
                                builderSkill.latestVersionId()))
                .isEmpty();
        SkillVersionView nextBuilderVersion =
                commandService.createSkillVersion(
                        builderSkill.id(),
                        new SkillVersionCreateRequest(
                                "# Updated RustFS skill", "storage test", true, null));
        assertThat(
                        jdbcTemplate.queryForObject(
                                "SELECT object_key FROM pmg_skill_asset WHERE skill_version_id = ?",
                                String.class,
                                nextBuilderVersion.id()))
                .isEqualTo(objectKey);
        commandService.replaceAgentBindings(
                agent.id(),
                new AgentBindingUpdateRequest(
                        versionTwo.id(), List.of(nextBuilderVersion.id()), List.of(mcp.id())));
        var configuredAgent =
                runtimeConfigurationRepository.findCurrentAgent(agent.id()).orElseThrow();
        assertThat(
                        configuredAgent.skills().stream()
                                .filter(skill -> skill.skillId().equals(builderSkill.id()))
                                .findFirst()
                                .orElseThrow()
                                .assets())
                .singleElement()
                .satisfies(asset -> assertThat(asset.content()).isEqualTo("integration resource"));
        assertThat(
                        jdbcTemplate.queryForObject(
                                "SELECT status FROM jng_skill_builder_session WHERE id = ?",
                                String.class,
                                builder.id()))
                .isEqualTo("published");
    }

    @Autowired private com.agentscope.platform.service.SkillPackageTransferService packageTransfers;

    @Test
    void shouldRoundTripBinaryZipAndKeepHistoricalVersionsUnchanged() {
        String name = "binary-zip-" + UUID.randomUUID().toString().substring(0, 8);
        String markdown =
                "---\nname: " + name + "\ndescription: Binary package test\n---\n# Use files\n";
        byte[] original = {0, (byte) 255, (byte) 128, 10};
        byte[] archive =
                com.agentscope.platform.skillbuilder.SkillArchiveCodec.write(
                        markdown,
                        List.of(
                                new com.agentscope.platform.skillbuilder.SkillArchiveCodec.Resource(
                                        "assets/logo.png", original, "image/png"),
                                new com.agentscope.platform.skillbuilder.SkillArchiveCodec.Resource(
                                        "templates/test.docx",
                                        original,
                                        "application/octet-stream")));
        var draft = skillBuilderCommandService.importPackage(archive);
        byte[] exported = packageTransfers.builderPackage(draft.id()).bytes();
        var decoded = com.agentscope.platform.skillbuilder.SkillArchiveCodec.read(exported);
        assertThat(decoded.markdown()).isEqualTo(markdown);
        assertThat(decoded.resources()).hasSize(2);
        assertThat(decoded.resources().get(0).bytes()).isEqualTo(original);
        var firstAsset = draft.assets().get(0);
        assertThat(packageTransfers.builderAsset(draft.id(), firstAsset.id()).bytes())
                .isEqualTo(original);
        var skill =
                skillBuilderCommandService.publish(
                        draft.id(),
                        new SkillBuilderPublishRequest(
                                name,
                                name,
                                "Binary package test",
                                "capability",
                                markdown,
                                List.of()));
        String firstVersion = skill.latestVersionId();
        assertThat(
                        com.agentscope.platform.skillbuilder.SkillArchiveCodec.read(
                                        packageTransfers
                                                .versionPackage(skill.id(), firstVersion)
                                                .bytes())
                                .resources())
                .hasSize(2);
        byte[] replacement = {1, 2, 3, (byte) 254};
        byte[] nextArchive =
                com.agentscope.platform.skillbuilder.SkillArchiveCodec.write(
                        markdown,
                        List.of(
                                new com.agentscope.platform.skillbuilder.SkillArchiveCodec.Resource(
                                        "assets/logo.png", replacement, "image/png")));
        var updated = skillBuilderCommandService.importVersion(skill.id(), nextArchive);
        assertThat(updated.versions()).hasSize(2);
        var latest =
                com.agentscope.platform.skillbuilder.SkillArchiveCodec.read(
                        packageTransfers
                                .versionPackage(skill.id(), updated.latestVersionId())
                                .bytes());
        assertThat(latest.resources())
                .singleElement()
                .satisfies(item -> assertThat(item.bytes()).isEqualTo(replacement));
        var history =
                com.agentscope.platform.skillbuilder.SkillArchiveCodec.read(
                        packageTransfers.versionPackage(skill.id(), firstVersion).bytes());
        assertThat(history.resources()).hasSize(2);
        assertThat(history.resources().get(0).bytes()).isEqualTo(original);
        assertThatThrownByMissingVersion(skill.id());
    }

    private void assertThatThrownByMissingVersion(String skillId) {
        org.assertj.core.api.Assertions.assertThatThrownBy(
                        () -> packageTransfers.versionPackage(skillId, "not-a-version"))
                .isInstanceOf(
                        com.agentscope.platform.common.exception.ResourceNotFoundException.class);
    }

    @Test
    void shouldRunAllJavaBusinessMcpsAgainstExistingTidbAndRollbackSwitch() throws Exception {
        String customerMcpId = "40000000-0000-0000-0000-000000000001";
        String exposureMcpId = "40000000-0000-0000-0000-000000000002";
        String businessFundMcpId = "40000000-0000-0000-0000-000000000003";
        List<String> serverIds =
                jdbcTemplate.queryForList(
                        "SELECT id FROM pmg_mcp_server WHERE id IN (?, ?, ?) ORDER BY id",
                        String.class,
                        customerMcpId,
                        exposureMcpId,
                        businessFundMcpId);
        assertThat(serverIds).containsExactly(customerMcpId, exposureMcpId, businessFundMcpId);

        switchToJavaMcp(customerMcpId, "customer-relations");
        switchToJavaMcp(exposureMcpId, "risk-exposures");
        switchToJavaMcp(businessFundMcpId, "business-fund-relations");

        assertThat(mcpConnectionTestService.test(customerMcpId).tools())
                .extracting(tool -> tool.name())
                .containsExactly("search_customers", "get_related_companies", "get_relation_path");
        assertThat(mcpConnectionTestService.test(exposureMcpId).tools())
                .extracting(tool -> tool.name())
                .containsExactly("get_customer_exposures", "aggregate_risk_exposure");
        assertThat(mcpConnectionTestService.test(businessFundMcpId).tools())
                .extracting(tool -> tool.name())
                .containsExactly(
                        "search_business_entities",
                        "get_business_partners",
                        "get_fund_flows",
                        "get_business_relation_path");
        assertThat(
                        relations(
                                customerRelationService.getRelatedCompanies(
                                        "DONGLAN_REAL_ESTATE", 1, List.of())))
                .isNotEmpty();
        assertThat(
                        relations(
                                businessFundRelationService.getBusinessPartners(
                                        "DONGLAN_REAL_ESTATE", "upstream", List.of())))
                .isNotEmpty();
    }

    private void switchToJavaMcp(String serverId, String mode) throws Exception {
        String classpath =
                System.getProperty(
                        "surefire.test.class.path", System.getProperty("java.class.path"));
        List<String> arguments =
                List.of(
                        "-cp",
                        classpath,
                        PlatformApplication.class.getName(),
                        "--platform.mcp-server=" + mode);
        int updated =
                jdbcTemplate.update(
                        """
                        UPDATE pmg_mcp_server
                        SET command = '{java}', args_json = ?, cwd = '{application_root}'
                        WHERE id = ?
                        """,
                        objectMapper.writeValueAsString(arguments),
                        serverId);
        assertThat(updated).isEqualTo(1);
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
        """
                .formatted(heading);
    }

    @SuppressWarnings("unchecked")
    private List<Map<String, Object>> relations(Map<String, Object> result) {
        Object values =
                result.containsKey("relations") ? result.get("relations") : result.get("partners");
        return (List<Map<String, Object>>) values;
    }
}
