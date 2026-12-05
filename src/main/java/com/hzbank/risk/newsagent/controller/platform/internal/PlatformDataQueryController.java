package com.hzbank.risk.newsagent.controller.platform.internal;

import com.hzbank.risk.newsagent.domain.platform.port.DatabaseHealthPort;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.Map;

/**
 * 平台内部数据健康检查边界（供独立 MCP 服务如 risk-news-mcp 探活）。
 */
@RestController
@RequestMapping("/internal/v1/data")
@lombok.RequiredArgsConstructor
public class PlatformDataQueryController {

    private final DatabaseHealthPort health;

    /** 探活检查：校验平台数据库连通性。 */
    @GetMapping("/health")
    public Map<String, Object> checkDatabaseHealth() {
        health.checkConnectivity();
        return Map.of("status", "ok");
    }
}
