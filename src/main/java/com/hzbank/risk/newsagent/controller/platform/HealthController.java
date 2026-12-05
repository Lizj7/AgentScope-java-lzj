package com.hzbank.risk.newsagent.controller.platform;

import com.hzbank.risk.newsagent.config.platform.PlatformProperties;
import com.hzbank.risk.newsagent.domain.platform.port.DatabaseHealthPort;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/** HealthController 接口控制器，接收请求并委托业务服务。 */
@RestController
@RequestMapping("/api/v1")
@lombok.RequiredArgsConstructor
public class HealthController {

    private final DatabaseHealthPort databaseHealthPort;

    private final PlatformProperties platformProperties;

    /** 处理 health 对应的业务逻辑。 */
    @GetMapping("/health")
    public HealthResponse health() {
        databaseHealthPort.checkConnectivity();
        return new HealthResponse(
                "ok",
                platformProperties.getDatabaseName(),
                platformProperties.isModelConfigured(),
                platformProperties.getLlmModel(),
                platformProperties.getLlmFormat());
    }
}
