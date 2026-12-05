package com.hzbank.risk.newsagent.dto.platform;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;

/** McpServerView 类型，封装当前模块的数据与行为。 */
public record McpServerView(
        String id,
        String name,
        String displayName,
        String description,
        String transport,
        String command,
        List<String> argsJson,
        String url,
        String cwd,
        Map<String, String> envRefsJson,
        Map<String, String> headerEnvRefsJson,
        List<String> toolAllowlistJson,
        double executionTimeout,
        String status,
        LocalDateTime createdAt,
        LocalDateTime updatedAt) {}
