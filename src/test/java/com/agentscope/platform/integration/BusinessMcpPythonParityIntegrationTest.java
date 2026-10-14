package com.agentscope.platform.integration;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assumptions.assumeTrue;

import com.agentscope.platform.PlatformApplication;
import com.agentscope.platform.mcp.BusinessDataApiTestApplication;
import com.fasterxml.jackson.databind.DeserializationFeature;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;

import io.agentscope.core.tool.mcp.McpClientBuilder;
import io.agentscope.core.tool.mcp.McpClientWrapper;
import io.modelcontextprotocol.spec.McpSchema;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.web.servlet.context.ServletWebServerApplicationContext;

import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Properties;

@EnabledIfEnvironmentVariable(named = "RUN_TIDB_INTEGRATION_TESTS", matches = "true")
class BusinessMcpPythonParityIntegrationTest {

    private final ObjectMapper objectMapper =
            new ObjectMapper().enable(DeserializationFeature.USE_BIG_DECIMAL_FOR_FLOATS);

    @Test
    void shouldMatchEveryPythonBusinessToolFieldForExistingTidbData() throws Exception {
        Path projectRoot = Path.of("../AgentScope_project").toAbsolutePath().normalize();
        Path python = projectRoot.resolve(".venv/bin/python");
        assumeTrue(Files.isExecutable(python), "Legacy Python environment is unavailable");
        Map<String, String> databaseEnvironment = databaseEnvironment();

        try (var dataApi =
                        (ServletWebServerApplicationContext)
                                new SpringApplication(BusinessDataApiTestApplication.class)
                                        .run(
                                                "--server.port=0",
                                                "--platform.data-api.token=parity-data-test-token");
                McpClientWrapper pythonCustomer =
                        pythonClient(
                                "python-customer",
                                python,
                                projectRoot,
                                "agent_platform.mcp.customer_relations",
                                databaseEnvironment);
                McpClientWrapper javaCustomer =
                        javaClient(
                                "java-customer", "customer-relations", dataEnvironment(dataApi));
                McpClientWrapper pythonExposure =
                        pythonClient(
                                "python-exposure",
                                python,
                                projectRoot,
                                "agent_platform.mcp.risk_exposures",
                                databaseEnvironment);
                McpClientWrapper javaExposure =
                        javaClient("java-exposure", "risk-exposures", dataEnvironment(dataApi))) {
            initialize(pythonCustomer, javaCustomer, pythonExposure, javaExposure);

            assertToolParity(
                    pythonCustomer,
                    javaCustomer,
                    "search_customers",
                    Map.of("keyword", "恒大", "limit", 20));
            assertToolParity(
                    pythonCustomer,
                    javaCustomer,
                    "get_related_companies",
                    Map.of("customer", "EVERGRANDE", "max_depth", 2));
            assertToolParity(
                    pythonCustomer,
                    javaCustomer,
                    "get_relation_path",
                    Map.of(
                            "source_customer", "YUEJIAN_SUPPLY",
                            "target_customer", "EVERGRANDE",
                            "max_depth", 3));
            assertToolParity(
                    pythonExposure,
                    javaExposure,
                    "get_customer_exposures",
                    Map.of("customer", "EVERGRANDE", "role", "either"));
            assertToolParity(
                    pythonExposure,
                    javaExposure,
                    "aggregate_risk_exposure",
                    Map.of("customers", List.of("EVERGRANDE", "HENGDA_RE")));
        }
    }

    private Map<String, String> dataEnvironment(ServletWebServerApplicationContext dataApi) {
        return Map.of(
                "MCP_PLATFORM_BASE_URL",
                "http://127.0.0.1:" + dataApi.getWebServer().getPort(),
                "MCP_PLATFORM_DATA_TOKEN",
                "parity-data-test-token");
    }

    private McpClientWrapper pythonClient(
            String name,
            Path python,
            Path projectRoot,
            String module,
            Map<String, String> databaseEnvironment) {
        Map<String, String> environment = new LinkedHashMap<>(databaseEnvironment);
        environment.put("PYTHONPATH", projectRoot.resolve("apps/api/src").toString());
        return client(name, python.toString(), List.of("-m", module), environment);
    }

    private McpClientWrapper javaClient(
            String name, String mode, Map<String, String> dataEnvironment) {
        String javaExecutable = Path.of(System.getProperty("java.home"), "bin", "java").toString();
        String classpath =
                System.getProperty(
                        "surefire.test.class.path", System.getProperty("java.class.path"));
        List<String> arguments =
                List.of(
                        "-cp",
                        classpath,
                        PlatformApplication.class.getName(),
                        "--platform.mcp-server=" + mode);
        return client(name, javaExecutable, arguments, dataEnvironment);
    }

    private McpClientWrapper client(
            String name, String command, List<String> arguments, Map<String, String> environment) {
        return McpClientBuilder.create(name)
                .stdioTransport(command, arguments, environment)
                .timeout(Duration.ofSeconds(30))
                .initializationTimeout(Duration.ofSeconds(30))
                .buildAsync()
                .block();
    }

    private void initialize(McpClientWrapper... clients) {
        for (McpClientWrapper client : clients) {
            client.initialize().block();
        }
    }

    private void assertToolParity(
            McpClientWrapper python,
            McpClientWrapper java,
            String tool,
            Map<String, Object> arguments)
            throws Exception {
        McpSchema.CallToolResult pythonResult = python.callTool(tool, arguments).block();
        McpSchema.CallToolResult javaResult = java.callTool(tool, arguments).block();
        assertThat(pythonResult).isNotNull();
        assertThat(javaResult).isNotNull();
        assertThat(javaResult.isError()).isEqualTo(pythonResult.isError());
        assertThat(normalize(javaResult.structuredContent()))
                .as("structured output of %s", tool)
                .isEqualTo(normalize(pythonResult.structuredContent()));
    }

    private JsonNode normalize(Object value) throws Exception {
        return objectMapper.readTree(objectMapper.writeValueAsBytes(value));
    }

    private Map<String, String> databaseEnvironment() throws Exception {
        Properties properties = new Properties();
        try (InputStream input = Files.newInputStream(Path.of(".env.local"))) {
            properties.load(input);
        }
        Map<String, String> environment = new LinkedHashMap<>();
        for (String name :
                List.of("TIDB_HOST", "TIDB_PORT", "TIDB_DATABASE", "TIDB_USER", "TIDB_PASSWORD")) {
            environment.put(name, properties.getProperty(name, ""));
        }
        return Map.copyOf(environment);
    }
}
