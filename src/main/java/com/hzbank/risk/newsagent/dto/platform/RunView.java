package com.hzbank.risk.newsagent.dto.platform;

import java.time.LocalDateTime;

/** RunView 类型，封装当前模块的数据与行为。 */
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
        LocalDateTime createdAt) {}
