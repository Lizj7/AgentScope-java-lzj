package com.agentscope.platform.api;

import static org.assertj.core.api.Assertions.assertThat;

import com.agentscope.platform.config.PlatformProperties;
import com.agentscope.platform.domain.port.DatabaseHealthPort;

import org.junit.jupiter.api.Test;

import java.util.concurrent.atomic.AtomicBoolean;

class HealthControllerTest {

    @Test
    void shouldProbeExistingDatabaseAndReturnCompatibleResponse() {
        AtomicBoolean checked = new AtomicBoolean(false);
        DatabaseHealthPort databaseHealthPort = () -> checked.set(true);
        PlatformProperties properties = new PlatformProperties();
        properties.setDatabaseName("agentscope_platform");

        HealthController controller = new HealthController(databaseHealthPort, properties);

        HealthResponse response = controller.health();

        assertThat(checked).isTrue();
        assertThat(response.status()).isEqualTo("ok");
        assertThat(response.database()).isEqualTo("agentscope_platform");
        assertThat(response.deepseekConfigured()).isFalse();
    }

    @Test
    void shouldReportGenericGatewayConfigurationWithoutLeakingItsCredential() {
        PlatformProperties properties = new PlatformProperties();
        properties.setLlmBaseUrl("http://gateway.internal/v1");
        properties.setLlmApiKey("private-test-key");
        properties.setLlmModel("qwen-internal");
        HealthResponse response = new HealthController(() -> {}, properties).health();
        assertThat(response.modelConfigured()).isTrue();
        assertThat(response.defaultModel()).isEqualTo("qwen-internal");
        assertThat(response.modelFormat()).isEqualTo("openai");
        assertThat(response.toString()).doesNotContain("private-test-key");
    }
}
