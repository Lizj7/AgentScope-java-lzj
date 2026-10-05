package com.agentscope.platform.api;

import com.agentscope.platform.config.PlatformProperties;
import com.agentscope.platform.domain.port.DatabaseHealthPort;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1")
public class HealthController {

    private final DatabaseHealthPort databaseHealthPort;

    private final PlatformProperties platformProperties;

    public HealthController(
            DatabaseHealthPort databaseHealthPort,
            PlatformProperties platformProperties) {
        this.databaseHealthPort = databaseHealthPort;
        this.platformProperties = platformProperties;
    }

    @GetMapping("/health")
    public HealthResponse health() {
        databaseHealthPort.checkConnectivity();
        return new HealthResponse(
                "ok",
                platformProperties.getDatabaseName(),
                platformProperties.isDeepseekConfigured(),
                platformProperties.isModelConfigured(),
                platformProperties.getLlmModel(),
                platformProperties.getLlmFormat());
    }
}
