package com.agentscope.platform.api.dto;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;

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
        LocalDateTime updatedAt) {
}
