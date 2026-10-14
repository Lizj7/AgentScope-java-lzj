package com.agentscope.platform.mcp;


import static org.assertj.core.api.Assertions.assertThat;

import com.agentscope.mcp.McpApplication;
import com.agentscope.mcp.PlatformDataClient;
import com.agentscope.mcp.PlatformDataClientProperties;
import com.agentscope.platform.config.PlatformProperties;
import com.agentscope.platform.runtime.McpClientFactory;
import com.agentscope.platform.runtime.RuntimeModels.McpBinding;
import com.fasterxml.jackson.databind.ObjectMapper;

import io.agentscope.core.tool.Toolkit;
import io.agentscope.core.tool.mcp.McpClientBuilder;
import io.agentscope.core.tool.mcp.McpClientWrapper;
import io.modelcontextprotocol.spec.McpSchema;

import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.web.servlet.context.ServletWebServerApplicationContext;
import org.springframework.mock.env.MockEnvironment;

import java.math.BigDecimal;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.file.Path;
import java.time.Duration;
import java.util.List;
import java.util.Map;
import java.util.concurrent.Callable;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

class BusinessMcpHttpIntegrationTest {

    @TempDir static Path tempDirectory;

    private static ServletWebServerApplicationContext context;

    private static ServletWebServerApplicationContext platform;

    private static String baseUrl;

    @BeforeAll
    static void startService() throws Exception {
        String databaseUrl = BusinessMcpTestDatabase.create(tempDirectory);
        platform =
                (ServletWebServerApplicationContext)
                        new SpringApplication(BusinessDataApiTestApplication.class)
                                .run(
                                        "--server.port=0",
                                        "--spring.config.import=",
                                        "--spring.datasource.url=" + databaseUrl,
                                        "--spring.datasource.username=sa",
                                        "--spring.datasource.password=",
                                        "--spring.datasource.driver-class-name=org.h2.Driver",
                                        "--platform.data-api.token=integration-data-token");
        context =
                (ServletWebServerApplicationContext)
                        McpApplication.application()
                                .run(
                                        "--server.port=0",
                                        "--spring.config.import=",
                                        "--mcp.platform-data.base-url=http://127.0.0.1:"
                                                + platform.getWebServer().getPort(),
                                        "--mcp.platform-data.token=integration-data-token",
                                        // Even explicit database properties must not create a data
                                        // source in the tool service.
                                        "--spring.datasource.url=jdbc:mysql://invalid.example:1/forbidden",
                                        "--mcp.http.token=integration-test-token");
        baseUrl = "http://127.0.0.1:" + context.getWebServer().getPort();
    }

    @AfterAll
    static void stopService() {
        if (context != null) {
            context.close();
        }
        if (platform != null) {
            platform.close();
        }
    }

    @Test
    void shouldExposeThreeIsolatedEndpointsAndExistingBusinessResults() {
        try (McpClientWrapper customer = client("customer-relations");
                McpClientWrapper business = client("business-fund-relations");
                McpClientWrapper risk = client("risk-exposures")) {
            assertThat(names(customer))
                    .containsExactly(
                            "search_customers", "get_related_companies", "get_relation_path");
            assertThat(names(business))
                    .containsExactly(
                            "search_business_entities",
                            "get_business_partners",
                            "get_fund_flows",
                            "get_business_relation_path");
            assertThat(names(risk))
                    .containsExactly(
                            "get_customer_exposures",
                            "aggregate_risk_exposure",
                            "screen_bank_credit_customers");

            Map<String, Object> relations =
                    result(
                            customer,
                            "get_related_companies",
                            Map.of("customer", "EVERGRANDE", "max_depth", 1));
            assertThat((List<?>) relations.get("relations")).hasSize(1);
            assertThat(relations.get("evidence_notice").toString()).contains("模拟");
            assertThat(
                            (List<?>)
                                    result(
                                                    customer,
                                                    "search_customers",
                                                    Map.of("keyword", "EVERGRANDE"))
                                            .get("candidates"))
                    .hasSize(1);
            assertThat(
                            (List<?>)
                                    result(
                                                    customer,
                                                    "get_relation_path",
                                                    Map.of(
                                                            "source_customer",
                                                            "EVERGRANDE",
                                                            "target_customer",
                                                            "PROPERTY"))
                                            .get("path"))
                    .hasSize(2);
            Map<String, Object> partners =
                    result(
                            business,
                            "get_business_partners",
                            Map.of("customer", "PROPERTY", "role", "upstream"));
            assertThat((List<?>) partners.get("partners")).hasSize(1);
            assertThat(
                            (List<?>)
                                    result(
                                                    business,
                                                    "search_business_entities",
                                                    Map.of("keyword", "SUPPLIER"))
                                            .get("candidates"))
                    .hasSize(1);
            assertThat(
                            (List<?>)
                                    result(
                                                    business,
                                                    "get_fund_flows",
                                                    Map.of(
                                                            "customer",
                                                            "PROPERTY",
                                                            "direction",
                                                            "outflow"))
                                            .get("flows"))
                    .hasSize(1);
            assertThat(
                            (List<?>)
                                    result(
                                                    business,
                                                    "get_business_relation_path",
                                                    Map.of(
                                                            "source_customer",
                                                            "SUPPLIER",
                                                            "target_customer",
                                                            "PROPERTY"))
                                            .get("path"))
                    .hasSize(2);
            assertThat(result(risk, "get_customer_exposures", Map.of("customer", "EVERGRANDE")))
                    .containsEntry("record_count", 1);
            assertThat(
                            result(
                                    risk,
                                    "aggregate_risk_exposure",
                                    Map.of("customers", List.of("EVERGRANDE"))))
                    .containsEntry("record_count", 1);
            assertThat(
                            result(
                                    risk,
                                    "screen_bank_credit_customers",
                                    Map.of(
                                            "bank_code",
                                            "HANGZHOU_BANK",
                                            "customer_codes",
                                            List.of("SIM_XINGLAN_AUTO"),
                                            "as_of_date",
                                            "2026-09-30")))
                    .containsEntry("credit_customer_codes", List.of("SIM_XINGLAN_AUTO"));
        }
    }

    @Test
    void shouldShareOneServiceAcrossConcurrentClientsAndSurviveClientClose() throws Exception {
        ExecutorService executor = Executors.newFixedThreadPool(4);
        try (McpClientWrapper survivor = client("customer-relations")) {
            List<Callable<Map<String, Object>>> calls =
                    java.util.stream.IntStream.range(0, 12)
                            .mapToObj(
                                    index ->
                                            (Callable<Map<String, Object>>)
                                                    () -> {
                                                        try (McpClientWrapper client =
                                                                client("customer-relations")) {
                                                            return result(
                                                                    client,
                                                                    "get_related_companies",
                                                                    Map.of(
                                                                            "customer",
                                                                            index % 2 == 0
                                                                                    ? "EVERGRANDE"
                                                                                    : "MISSING",
                                                                            "max_depth",
                                                                            1));
                                                        }
                                                    })
                            .toList();
            var futures = executor.invokeAll(calls);
            for (int index = 0; index < futures.size(); index++) {
                assertThat((List<?>) futures.get(index).get().get("relations"))
                        .hasSize(index % 2 == 0 ? 1 : 0);
            }
            assertThat(names(survivor)).hasSize(3);
        } finally {
            executor.shutdownNow();
        }
        try (McpClientWrapper resumed = client("customer-relations")) {
            assertThat(names(resumed)).hasSize(3);
        }
    }

    @Test
    void shouldUsePlatformFactoryAndSeparateToolAllowlists() {
        McpClientFactory factory =
                new McpClientFactory(
                        new PlatformProperties(),
                        new MockEnvironment()
                                .withProperty(
                                        "TEST_MCP_AUTHORIZATION", "Bearer integration-test-token"));
        Toolkit first = new Toolkit();
        Toolkit second = new Toolkit();
        try (var firstConnections = factory.connect(List.of(binding("search_customers")), first);
                var secondConnections =
                        factory.connect(List.of(binding("get_relation_path")), second)) {
            assertThat(first.getToolNames()).containsExactly("search_customers");
            assertThat(second.getToolNames()).containsExactly("get_relation_path");
        }
        assertThat(factory.testConnection(binding("search_customers")))
                .extracting(tool -> tool.name())
                .containsExactly("search_customers");
    }

    @Test
    void shouldAdaptOldStdioBindingWithoutResolvingDatabaseCredentialReferences() {
        McpClientFactory factory =
                new McpClientFactory(
                        new PlatformProperties(),
                        new MockEnvironment()
                                .withProperty("platform.data-api.token", "integration-data-token")
                                .withProperty(
                                        "server.port",
                                        Integer.toString(platform.getWebServer().getPort())));
        String classpath =
                System.getProperty(
                        "surefire.test.class.path", System.getProperty("java.class.path"));
        McpBinding legacy =
                new McpBinding(
                        "old-id",
                        "customer_relations",
                        "stdio",
                        "{java}",
                        List.of(
                                "-cp",
                                classpath,
                                com.agentscope.platform.PlatformApplication.class.getName(),
                                "--platform.mcp-server=customer-relations",
                                "--spring.config.import="),
                        null,
                        null,
                        Map.of("TIDB_PASSWORD", "MISSING_OLD_DATABASE_SECRET"),
                        Map.of(),
                        List.of(),
                        10);
        assertThat(factory.testConnection(legacy))
                .extracting(tool -> tool.name())
                .containsExactly("search_customers", "get_related_companies", "get_relation_path");
    }

    @Test
    void shouldRejectUnauthorizedRequestsAndExcludePlatformApiAndWorkers() throws Exception {
        HttpClient client = HttpClient.newHttpClient();
        HttpRequest unauthorized =
                HttpRequest.newBuilder(URI.create(baseUrl + "/mcp/customer-relations"))
                        .GET()
                        .build();
        assertThat(client.send(unauthorized, HttpResponse.BodyHandlers.discarding()).statusCode())
                .isEqualTo(401);
        HttpRequest origin =
                HttpRequest.newBuilder(unauthorized.uri())
                        .header("Authorization", "Bearer integration-test-token")
                        .header("Origin", "https://untrusted.example")
                        .GET()
                        .build();
        assertThat(client.send(origin, HttpResponse.BodyHandlers.discarding()).statusCode())
                .isEqualTo(403);
        HttpRequest platform =
                HttpRequest.newBuilder(URI.create(baseUrl + "/api/v1/agents")).GET().build();
        assertThat(client.send(platform, HttpResponse.BodyHandlers.discarding()).statusCode())
                .isEqualTo(404);
        HttpRequest health =
                HttpRequest.newBuilder(URI.create(baseUrl + "/actuator/health")).GET().build();
        assertThat(client.send(health, HttpResponse.BodyHandlers.discarding()).statusCode())
                .isEqualTo(200);
        assertThat(context.containsBean("agentRuntimeExecutor")).isFalse();
        assertThat(context.containsBean("chatRuntimeExecutor")).isFalse();
        assertThat(context.getBeansOfType(javax.sql.DataSource.class)).isEmpty();
        assertThat(context.getBeansOfType(org.springframework.jdbc.core.JdbcTemplate.class))
                .isEmpty();
        assertThat(
                        context.getBeansOfType(
                                com.agentscope.platform.persistence.repository
                                        .CustomerRelationRepository.class))
                .isEmpty();
        assertThat(
                        context.getBeansOfType(
                                com.agentscope.platform.mcp.customer.CustomerRelationService.class))
                .isEmpty();
        assertThat(context.getEnvironment().getProperty("spring.application.name"))
                .isEqualTo("agentscope-business-mcp");
    }

    @Test
    void shouldPreserveDecimalAmountsAcrossPlatformHttpBoundary() {
        Map<String, Object> data =
                context.getBean(PlatformDataClient.class)
                        .aggregateRiskExposure(List.of("EVERGRANDE"));
        Map<?, ?> totals = (Map<?, ?>) data.get("totals");
        assertThat(totals.get("unsecured_amount")).isInstanceOf(BigDecimal.class);
        assertThat((BigDecimal) totals.get("unsecured_amount")).isEqualByComparingTo("50.05");
    }

    @Test
    void shouldReportUpstreamAuthenticationAndNetworkFailuresWithoutSensitiveDetails() {
        PlatformDataClientProperties properties = new PlatformDataClientProperties();
        properties.setBaseUrl("http://127.0.0.1:" + platform.getWebServer().getPort());
        properties.setToken("wrong-service-token");
        PlatformDataClient unauthorized =
                new com.agentscope.mcp.McpToolConfiguration()
                        .platformDataClient(properties, new ObjectMapper());
        org.assertj.core.api.Assertions.assertThatThrownBy(
                        () -> unauthorized.searchCustomers("EVERGRANDE", 20))
                .isInstanceOf(IllegalStateException.class)
                .hasMessage("平台数据接口请求失败")
                .hasNoCause();
        // Port zero cannot be an upstream service; timeout is bounded and no business fallback is
        // allowed.
        properties.setBaseUrl("http://127.0.0.1:0");
        properties.setTimeoutSeconds(1);
        PlatformDataClient unavailable =
                new com.agentscope.mcp.McpToolConfiguration()
                        .platformDataClient(properties, new ObjectMapper());
        org.assertj.core.api.Assertions.assertThatThrownBy(
                        () -> unavailable.searchCustomers("EVERGRANDE", 20))
                .isInstanceOf(IllegalStateException.class)
                .hasMessage("平台数据接口暂时不可用")
                .hasNoCause();
        assertThat(
                        new com.agentscope.mcp.PlatformDataHealthIndicator(unavailable)
                                .health()
                                .getStatus()
                                .getCode())
                .isEqualTo("DOWN");
    }

    @Test
    void shouldReturnMcpToolErrorWhenPlatformRejectsDataCredential() {
        try (var service =
                (ServletWebServerApplicationContext)
                        McpApplication.application()
                                .run(
                                        "--server.port=0",
                                        "--spring.config.import=",
                                        "--mcp.platform-data.base-url=http://127.0.0.1:"
                                                + platform.getWebServer().getPort(),
                                        "--mcp.platform-data.token=wrong-data-token",
                                        "--mcp.http.token=test-outer-token")) {
            try (McpClientWrapper client =
                    McpClientBuilder.create("upstream-error-test")
                            .streamableHttpTransport(
                                    "http://127.0.0.1:"
                                            + service.getWebServer().getPort()
                                            + "/mcp/customer-relations")
                            .header("Authorization", "Bearer test-outer-token")
                            .timeout(Duration.ofSeconds(10))
                            .buildAsync()
                            .block()) {
                client.initialize().block();
                McpSchema.CallToolResult result =
                        client.callTool("search_customers", Map.of("keyword", "EVERGRANDE"))
                                .block();
                assertThat(result.isError()).isTrue();
                assertThat(result.content())
                        .allSatisfy(
                                content -> {
                                    if (content instanceof McpSchema.TextContent text) {
                                        assertThat(text.text())
                                                .contains("平台数据接口请求失败")
                                                .doesNotContain(
                                                        "wrong-data-token", "test-outer-token");
                                    }
                                });
            }
        }
    }

    private McpBinding binding(String tool) {
        return new McpBinding(
                "customer-id",
                "customer_relations",
                "http",
                null,
                List.of(),
                baseUrl + "/mcp/customer-relations",
                null,
                Map.of(),
                Map.of("Authorization", "TEST_MCP_AUTHORIZATION"),
                List.of(tool),
                10);
    }

    private McpClientWrapper client(String domain) {
        return McpClientBuilder.create(domain + "-test")
                .streamableHttpTransport(baseUrl + "/mcp/" + domain)
                .header("Authorization", "Bearer integration-test-token")
                .timeout(Duration.ofSeconds(10))
                .initializationTimeout(Duration.ofSeconds(10))
                .buildAsync()
                .block();
    }

    private List<String> names(McpClientWrapper client) {
        client.initialize().block();
        return client.listTools().block().stream().map(McpSchema.Tool::name).toList();
    }

    @SuppressWarnings("unchecked")
    private Map<String, Object> result(
            McpClientWrapper client, String tool, Map<String, Object> arguments) {
        client.initialize().block();
        McpSchema.CallToolResult result = client.callTool(tool, arguments).block();
        assertThat(result).isNotNull();
        assertThat(result.isError()).isFalse();
        return (Map<String, Object>) result.structuredContent();
    }
}
