package com.agentscope.platform.api;

import static org.assertj.core.api.Assertions.assertThat;

import com.agentscope.platform.config.PlatformProperties;
import com.agentscope.platform.domain.port.DatabaseHealthPort;
import java.util.concurrent.atomic.AtomicBoolean;
import org.junit.jupiter.api.Test;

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
}
