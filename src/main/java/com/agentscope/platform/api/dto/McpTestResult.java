package com.agentscope.platform.api.dto;

import java.util.List;

public record McpTestResult(String status, String server, List<McpToolView> tools) {

    public record McpToolView(String name, String description) {
    }
}
