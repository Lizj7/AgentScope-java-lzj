package com.agentscope.platform.config;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.boot.test.context.ConfigDataApplicationContextInitializer;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;

/** 验证五套环境配置实际加载 bootstrap，且所有环境保持手工迁移模式。 */
class EnvironmentProfilesTest {

    @ParameterizedTest
    @ValueSource(strings = {"dev", "sit", "uat", "prd-st", "prd-lp"})
    void mcpLoadsItsOwnBootstrapWithoutDatabaseConfiguration(String profile) {
        new ApplicationContextRunner()
                .withPropertyValues(
                        "spring.config.name=application-mcp",
                        "spring.profiles.active=" + profile,
                        "MCP_PLATFORM_BASE_URL=http://127.0.0.1:8000",
                        "MCP_PLATFORM_DATA_TOKEN=test_data_token",
                        "MCP_HTTP_TOKEN=test_http_token",
                        "LOG_LEVEL=WARN")
                .withInitializer(new ConfigDataApplicationContextInitializer())
                .run(
                        context -> {
                            assertThat(context).hasNotFailed();
                            var environment = context.getEnvironment();
                            assertThat(environment.getProperty("spring.application.name"))
                                    .isEqualTo("agentscope-business-mcp");
                            assertThat(environment.getProperty("logging.level.root"))
                                    .isEqualTo("WARN");
                            assertThat(
                                            environment.getProperty(
                                                    "spring.lifecycle.timeout-per-shutdown-phase"))
                                    .isEqualTo("30s");
                            assertThat(environment.getProperty("spring.datasource.url")).isNull();
                            assertThat(environment.getProperty("mcp.platform-data.base-url"))
                                    .isEqualTo("http://127.0.0.1:8000");
                        });
    }

    @ParameterizedTest
    @ValueSource(strings = {"dev", "sit", "uat", "prd-st", "prd-lp"})
    void platformLoadsApplicationAndBootstrapForEachEnvironment(String profile) {
        new ApplicationContextRunner()
                .withPropertyValues(
                        "spring.profiles.active=" + profile,
                        "TIDB_HOST=127.0.0.1",
                        "TIDB_DATABASE=agentscope_profile_test",
                        "TIDB_USER=test_user",
                        "TIDB_PASSWORD=test_password",
                        "TIDB_POOL_SIZE=7",
                        "LOG_LEVEL=WARN")
                .withInitializer(new ConfigDataApplicationContextInitializer())
                .run(
                        context -> {
                            assertThat(context).hasNotFailed();
                            var environment = context.getEnvironment();
                            assertThat(environment.getProperty("spring.sql.init.mode"))
                                    .isEqualTo("never");
                            assertThat(
                                            environment.getProperty(
                                                    "spring.datasource.hikari.maximum-pool-size"))
                                    .isEqualTo("7");
                            assertThat(environment.getProperty("logging.level.root"))
                                    .isEqualTo("WARN");
                            assertThat(
                                            environment.getProperty(
                                                    "spring.lifecycle.timeout-per-shutdown-phase"))
                                    .isEqualTo("30s");
                            assertThat(environment.getProperty("mybatis-plus.mapper-locations"))
                                    .isEqualTo("classpath*:/mapper/**/*.xml");
                            if (!"dev".equals(profile)) {
                                assertThat(environment.getProperty("spring.datasource.url"))
                                        .contains(
                                                "agentscope_profile_test",
                                                "sslMode=VERIFY_IDENTITY");
                            }
                        });
    }
}
