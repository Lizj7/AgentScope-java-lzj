package com.agentscope.platform.api;

public record HealthResponse(String status, String database, boolean deepseekConfigured) {
}
