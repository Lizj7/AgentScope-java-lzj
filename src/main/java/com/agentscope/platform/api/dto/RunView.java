package com.agentscope.platform.api.dto;

import java.time.LocalDateTime;

public record RunView(
        String id,
        String agentId,
        String runType,
        String status,
        String inputText,
        String outputText,
        String errorMessage,
        String modelName,
        LocalDateTime startedAt,
        LocalDateTime finishedAt,
        LocalDateTime createdAt) {
}
