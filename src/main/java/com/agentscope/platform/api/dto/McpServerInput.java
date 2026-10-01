package com.agentscope.platform.api.dto;

import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import java.util.List;
import java.util.Map;

public record McpServerInput(
        @NotBlank
        @Size(min = 2, max = 128)
        @Pattern(regexp = "[a-z0-9][a-z0-9_-]*")
        String name,
        @NotBlank @Size(max = 160) String displayName,
        @Size(max = 2000) String description,
        String transport,
        @Size(max = 500) String command,
        List<String> argsJson,
        @Size(max = 1000) String url,
        @Size(max = 500) String cwd,
        Map<String, String> envRefsJson,
        Map<String, String> headerEnvRefsJson,
        List<String> toolAllowlistJson,
        @DecimalMin("1.0") @DecimalMax("300.0") Double executionTimeout,
        String status) {

    public McpServerInput {
        description = description == null ? "" : description;
        transport = transport == null ? "stdio" : transport;
        argsJson = argsJson == null ? List.of() : List.copyOf(argsJson);
        envRefsJson = envRefsJson == null ? Map.of() : Map.copyOf(envRefsJson);
        headerEnvRefsJson = headerEnvRefsJson == null
                ? Map.of() : Map.copyOf(headerEnvRefsJson);
        toolAllowlistJson = toolAllowlistJson == null
                ? List.of() : List.copyOf(toolAllowlistJson);
        executionTimeout = executionTimeout == null ? 30.0 : executionTimeout;
        status = status == null ? "active" : status;
    }
}
