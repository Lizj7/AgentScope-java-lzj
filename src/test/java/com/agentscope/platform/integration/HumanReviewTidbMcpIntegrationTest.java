package com.agentscope.platform.integration;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;

import com.agentscope.platform.PlatformApplication;
import com.agentscope.platform.persistence.repository.RuntimeConfigurationRepository;
import com.agentscope.platform.persistence.repository.SessionCommandRepository;
import com.agentscope.platform.runtime.HumanInteractionContractService;
import com.agentscope.platform.runtime.RuntimeModels.RuntimeCheckpoint;
import com.agentscope.platform.runtime.RuntimeRecoveryService;
import com.agentscope.platform.runtime.RuntimeStateCodec;
import com.agentscope.platform.runtime.SessionExecutionCoordinator;
import com.agentscope.platform.workflow.WorkflowManifestValidator;
import com.agentscope.platform.workflow.WorkflowState;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ArrayNode;
import com.fasterxml.jackson.databind.node.ObjectNode;

import io.agentscope.core.tool.mcp.McpClientBuilder;
import io.agentscope.core.tool.mcp.McpClientWrapper;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import org.junit.jupiter.api.io.TempDir;
import org.mockito.ArgumentCaptor;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.TimeUnit;

/** Real Vue, HTTP, TiDB and stdio MCP integration; model execution is captured at dispatch. */
@SpringBootTest(
        webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT,
        properties = {
            "platform.cutover-mode=FULL",
            "platform.cutover-enforce-readiness=false",
            "platform.data-api.token=human-review-data-test-token"
        })
@EnabledIfEnvironmentVariable(named = "RUN_TIDB_BROWSER_INTEGRATION_TESTS", matches = "true")
class HumanReviewTidbMcpIntegrationTest {

    @LocalServerPort private int port;

    @Autowired private JdbcTemplate jdbcTemplate;

    @Autowired private ObjectMapper objectMapper;

    @Autowired private RuntimeConfigurationRepository configurations;

    @Autowired private SessionCommandRepository sessions;

    @Autowired private RuntimeStateCodec stateCodec;

    @Autowired private HumanInteractionContractService contracts;

    @Autowired private PlatformTransactionManager transactionManager;

    // Prevent startup recovery from modifying pre-existing sessions in the shared database.
    @MockitoBean private RuntimeRecoveryService recoveryService;

    // Capture the after-commit resume checkpoint without invoking paid model inference.
    @MockitoBean private SessionExecutionCoordinator coordinator;

    @TempDir private Path temporaryDirectory;

    private final List<String> sessionIds = new ArrayList<>();

    private final List<String> interactionIds = new ArrayList<>();

    private final List<String> sessionTitles = new ArrayList<>();

    @Test
    void shouldReviewLiveMcpDataThroughVueJavaAndTidb() throws Exception {
        ObjectNode request = requestFromLiveMcps();
        provisionSession(request);
        provisionSession(request);
        ObjectNode blocked = request.deepCopy();
        ObjectNode blockedData = (ObjectNode) blocked.path("data");
        blockedData.put("stage_blocked", true);
        blockedData
                .putArray("tool_errors")
                .addObject()
                .put("tool", "get_related_companies")
                .put("code", "integration_retry_probe")
                .put("message", "受控重试场景，请在数据源恢复后重试");
        provisionSession(blocked);

        runBrowserTests();

        JsonNode excluded = persistedResponse(0);
        assertThat(excluded.path("schema_version").asInt()).isEqualTo(1);
        assertThat(excluded.path("action").asText()).isEqualTo("excluded");
        assertThat(excluded.path("comment").asText()).isEqualTo("真实联调排除全部");
        JsonNode excludedData = excluded.path("confirmed_data");
        assertThat(excludedData.path("related_companies")).isEmpty();
        assertThat(excludedData.path("confirmed_relations")).isEmpty();
        assertThat(excludedData.path("excluded_companies")).isNotEmpty();
        assertThat(excludedData.path("excluded_companies").path(0).path("customer_name").asText())
                .isEqualTo("联调修改后的企业");
        assertThat(excludedData.path("accept_simulated_data").asBoolean()).isTrue();

        JsonNode amended = persistedResponse(1);
        assertThat(amended.path("action").asText()).isEqualTo("amended");
        assertThat(
                        amended.path("confirmed_data")
                                .path("confirmed_subject")
                                .path("customer_name")
                                .asText())
                .isEqualTo("联调修改后的主体");
        assertThat(amended.path("confirmed_data").has("display_only")).isFalse();
        assertThat(amended.path("confirmed_data").path("confirmed_relations")).isNotEmpty();

        JsonNode retry = persistedResponse(2);
        assertThat(retry.path("schema_version").asInt()).isEqualTo(1);
        assertThat(retry.path("action").asText()).isEqualTo("retry");
        assertThat(retry.has("confirmed_data")).isFalse();
        assertThat(retry.path("control").path("type").asText()).isEqualTo("retry_stage");
        assertThat(retry.path("control").path("stage_code").asText()).isEqualTo("review");

        ArgumentCaptor<RuntimeCheckpoint> checkpoints =
                ArgumentCaptor.forClass(RuntimeCheckpoint.class);
        verify(coordinator, times(3)).submit(checkpoints.capture());
        assertThat(checkpoints.getAllValues())
                .extracting(RuntimeCheckpoint::sessionId)
                .containsExactlyElementsOf(sessionIds);
        for (int index = 0; index < sessionIds.size(); index++) {
            String sessionId = sessionIds.get(index);
            assertThat(
                            jdbcTemplate.queryForObject(
                                    "SELECT status FROM jng_agent_session WHERE id = ?",
                                    String.class,
                                    sessionId))
                    .isEqualTo("running");
            assertThat(
                            jdbcTemplate.queryForObject(
                                    "SELECT COUNT(*) FROM jng_agent_run WHERE session_id = ? AND"
                                        + " run_type = 'workflow_resume'",
                                    Integer.class,
                                    sessionId))
                    .isEqualTo(1);
            RuntimeCheckpoint checkpoint = checkpoints.getAllValues().get(index);
            assertThat(checkpoint.externalResult().interactionId())
                    .isEqualTo(interactionIds.get(index));
            assertThat(checkpoint.externalResult().response()).isEqualTo(persistedResponse(index));
            assertThat(
                            jdbcTemplate.queryForObject(
                                    "SELECT status FROM jng_agent_run WHERE id = ?",
                                    String.class,
                                    checkpoint.runId()))
                    .isEqualTo("queued");
            JsonNode workflow =
                    objectMapper.readTree(
                            jdbcTemplate.queryForObject(
                                    "SELECT CAST(workflow_state_json AS CHAR) FROM"
                                        + " jng_agent_session WHERE id = ?",
                                    String.class,
                                    sessionId));
            assertThat(
                            workflow.path("completed_interactions")
                                    .toString()
                                    .contains("customer_relation_confirmation"))
                    .isEqualTo(index != 2);
        }
    }

    private ObjectNode requestFromLiveMcps() {
        ObjectNode request = objectMapper.createObjectNode();
        request.put("interaction_type", "customer_relation_confirmation");
        request.put("title", "TiDB / MCP 真实链路审核");
        request.put("instruction", "确认数据库中 MCP 返回的主体与关联关系");
        ObjectNode data = request.putObject("data");
        try (McpClientWrapper customer = client("customer-relations");
                McpClientWrapper business = client("business-fund-relations");
                McpClientWrapper exposure = client("risk-exposures")) {
            JsonNode search =
                    call(customer, "search_customers", Map.of("keyword", "DONGLAN_REAL_ESTATE"));
            assertThat(search.path("candidates")).isNotEmpty();
            JsonNode related =
                    call(
                            customer,
                            "get_related_companies",
                            Map.of("customer", "DONGLAN_REAL_ESTATE", "max_depth", 1));
            assertThat(related.path("relations")).isNotEmpty();
            data.putArray("subject_candidates").add(related.path("subject"));
            ArrayNode companies = data.putArray("related_companies");
            ArrayNode relations = data.putArray("relation_candidates");
            for (JsonNode relation : related.path("relations")) {
                companies
                        .addObject()
                        .put("customer_code", relation.path("to_customer_code").asText())
                        .put("customer_name", relation.path("to_customer_name").asText());
                ObjectNode edge = ((ObjectNode) relation.path("edge")).deepCopy();
                edge.put("evidence", edge.path("evidence_ref").asText());
                relations.add(edge);
            }
            data.put("evidence_notice", related.path("evidence_notice").asText());
            JsonNode businessResult =
                    call(
                            business,
                            "get_business_partners",
                            Map.of("customer", "DONGLAN_REAL_ESTATE", "role", "upstream"));
            assertThat(businessResult.path("partners")).isNotEmpty();
            JsonNode exposureResult =
                    call(
                            exposure,
                            "aggregate_risk_exposure",
                            Map.of("customers", List.of("DONGLAN_REAL_ESTATE")));
            assertThat(exposureResult.has("totals")).isTrue();
        }
        return contracts.normalizeForRead(request);
    }

    private JsonNode call(McpClientWrapper client, String tool, Map<String, Object> arguments) {
        client.initialize().block();
        var result = client.callTool(tool, arguments).block();
        assertThat(result).isNotNull();
        assertThat(result.isError()).isFalse();
        assertThat(result.structuredContent()).isNotNull();
        return objectMapper.valueToTree(result.structuredContent());
    }

    private McpClientWrapper client(String mode) {
        String java = Path.of(System.getProperty("java.home"), "bin", "java").toString();
        String classpath =
                System.getProperty(
                        "surefire.test.class.path", System.getProperty("java.class.path"));
        return McpClientBuilder.create("live-human-review-" + mode)
                .stdioTransport(
                        java,
                        List.of(
                                "-cp",
                                classpath,
                                PlatformApplication.class.getName(),
                                "--platform.mcp-server=" + mode),
                        Map.of(
                                "MCP_PLATFORM_BASE_URL",
                                "http://127.0.0.1:" + port,
                                "MCP_PLATFORM_DATA_TOKEN",
                                "human-review-data-test-token"))
                .timeout(Duration.ofSeconds(20))
                .initializationTimeout(Duration.ofSeconds(20))
                .buildAsync()
                .block();
    }

    private void provisionSession(ObjectNode request) {
        String agentId =
                jdbcTemplate.queryForObject(
                        "SELECT id FROM pmg_agent WHERE status = 'active' ORDER BY id LIMIT 1",
                        String.class);
        var agent = configurations.findCurrentAgent(agentId).orElseThrow();
        var requirements =
                new WorkflowManifestValidator.WorkflowExitRequirements(
                        List.of(), List.of("customer_relation_confirmation"), false);
        var spec =
                new WorkflowManifestValidator.WorkflowSpec(
                        1,
                        "review",
                        Map.of(
                                "review",
                                        new WorkflowManifestValidator.WorkflowStage(
                                                List.of("done"), false, requirements),
                                "done",
                                        new WorkflowManifestValidator.WorkflowStage(
                                                List.of(),
                                                true,
                                                new WorkflowManifestValidator
                                                        .WorkflowExitRequirements(
                                                        List.of(), List.of(), false))));
        WorkflowState workflow = new WorkflowState();
        workflow.setCurrentStage("review");
        String title = "human-review-tidb-mcp-" + UUID.randomUUID();
        new TransactionTemplate(transactionManager)
                .executeWithoutResult(
                        status -> {
                            var created =
                                    sessions.insertSession(
                                            agent.id(),
                                            agent.modelName(),
                                            title,
                                            spec,
                                            workflow,
                                            configurations.bindingSnapshot(agent),
                                            stateCodec.emptyEnvelope());
                            sessionIds.add(created.sessionId());
                            sessionTitles.add(title);
                            String interactionId = UUID.randomUUID().toString();
                            interactionIds.add(interactionId);
                            jdbcTemplate.update(
                                    "UPDATE jng_agent_session SET status = 'waiting_human',"
                                        + " current_stage = 'review' WHERE id = ?",
                                    created.sessionId());
                            jdbcTemplate.update(
                                    "UPDATE jng_agent_run SET status = 'waiting_human' WHERE id ="
                                        + " ?",
                                    created.runId());
                            jdbcTemplate.update(
                                    """
                                    INSERT INTO jng_human_interaction (
                                        id, session_id, run_id, reply_id, tool_call_id, tool_name, status, request_json
                                    ) VALUES (?, ?, ?, ?, ?, 'request_human_input', 'pending', ?)
                                    """,
                                    interactionId,
                                    created.sessionId(),
                                    created.runId(),
                                    UUID.randomUUID().toString(),
                                    UUID.randomUUID().toString(),
                                    request.toString());
                        });
    }

    private void runBrowserTests() throws Exception {
        Path log = temporaryDirectory.resolve("playwright.log");
        ProcessBuilder builder =
                new ProcessBuilder(
                        "pnpm",
                        "exec",
                        "playwright",
                        "test",
                        "--config",
                        "playwright.live.config.js");
        builder.directory(Path.of("web").toFile());
        builder.environment().put("VITE_API_PROXY_TARGET", "http://127.0.0.1:" + port);
        builder.environment().put("HUMAN_REVIEW_SESSION_IDS", String.join(",", sessionIds));
        builder.environment().put("HUMAN_REVIEW_SESSION_TITLES", String.join(",", sessionTitles));
        builder.redirectErrorStream(true).redirectOutput(log.toFile());
        Process process = builder.start();
        try {
            assertThat(process.waitFor(90, TimeUnit.SECONDS))
                    .as("Playwright completed within 90 seconds")
                    .isTrue();
            assertThat(process.exitValue()).withFailMessage(Files.readString(log)).isZero();
        } finally {
            if (process.isAlive()) {
                process.descendants().forEach(ProcessHandle::destroy);
                process.destroyForcibly();
            }
        }
    }

    private JsonNode persistedResponse(int index) throws Exception {
        assertThat(
                        jdbcTemplate.queryForObject(
                                "SELECT status FROM jng_human_interaction WHERE id = ?",
                                String.class,
                                interactionIds.get(index)))
                .isEqualTo("completed");
        return objectMapper.readTree(
                jdbcTemplate.queryForObject(
                        "SELECT CAST(response_json AS CHAR) FROM jng_human_interaction WHERE id ="
                            + " ?",
                        String.class,
                        interactionIds.get(index)));
    }

    @AfterEach
    void cleanUpTestSessions() {
        new TransactionTemplate(transactionManager)
                .executeWithoutResult(
                        status -> {
                            for (String sessionId : sessionIds) {
                                jdbcTemplate.update(
                                        "DELETE FROM jng_agent_run_event WHERE run_id IN (SELECT id"
                                            + " FROM jng_agent_run WHERE session_id = ?)",
                                        sessionId);
                                jdbcTemplate.update(
                                        "DELETE FROM jng_human_interaction WHERE session_id = ?",
                                        sessionId);
                                jdbcTemplate.update(
                                        "DELETE FROM jng_agent_stage_result WHERE session_id = ?",
                                        sessionId);
                                jdbcTemplate.update(
                                        "DELETE FROM jng_agent_message WHERE session_id = ?",
                                        sessionId);
                                jdbcTemplate.update(
                                        "DELETE FROM jng_agent_run WHERE session_id = ?",
                                        sessionId);
                                jdbcTemplate.update(
                                        "DELETE FROM jng_agent_session WHERE id = ?", sessionId);
                            }
                        });
        for (String sessionId : sessionIds) {
            assertThat(
                            jdbcTemplate.queryForObject(
                                    "SELECT COUNT(*) FROM jng_agent_session WHERE id = ?",
                                    Integer.class,
                                    sessionId))
                    .isZero();
        }
    }
}
