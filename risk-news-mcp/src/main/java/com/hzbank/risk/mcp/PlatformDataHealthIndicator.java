package com.hzbank.risk.mcp;

import org.springframework.boot.actuate.health.Health;
import org.springframework.boot.actuate.health.HealthIndicator;

/** PlatformDataHealthIndicator 类型，封装当前模块的数据与行为。 */
@lombok.RequiredArgsConstructor
public final class PlatformDataHealthIndicator implements HealthIndicator {

    private final PlatformDataClient client;

    /** 处理 health 对应的业务逻辑。 */
    @Override
    public Health health() {
        try {
            client.checkAvailability();
            return Health.up().build();
        } catch (RuntimeException exception) {
            return Health.down().withDetail("reason", "platform_data_api_unavailable").build();
        }
    }
}
