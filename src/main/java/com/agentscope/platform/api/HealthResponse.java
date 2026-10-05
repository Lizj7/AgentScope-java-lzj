package com.agentscope.platform.api;

public record HealthResponse(
        String status, String database, boolean deepseekConfigured,
        boolean modelConfigured, String defaultModel, String modelFormat) {

    public HealthResponse(String status, String database, boolean deepseekConfigured) {
        this(status, database, deepseekConfigured, deepseekConfigured, "deepseek-chat", "deepseek");
    }
}
