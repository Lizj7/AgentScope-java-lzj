package com.hzbank.risk.newsagent.controller.platform;

/** HealthResponse 类型，封装当前模块的数据与行为。 */
public record HealthResponse(
        String status,
        String database,
        boolean modelConfigured,
        String defaultModel,
        String modelFormat) {
}
