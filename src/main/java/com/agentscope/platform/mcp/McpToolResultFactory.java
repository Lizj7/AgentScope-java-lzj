package com.agentscope.platform.mcp;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import io.modelcontextprotocol.spec.McpSchema;
import org.springframework.stereotype.Component;

@Component
public class McpToolResultFactory {

    private final ObjectMapper objectMapper;

    public McpToolResultFactory(ObjectMapper objectMapper) {
        this.objectMapper = objectMapper;
    }

    public McpSchema.CallToolResult success(Object value) {
        try {
            return McpSchema.CallToolResult.builder()
                    .structuredContent(objectMapper.convertValue(value, Object.class))
                    .addTextContent(objectMapper.writeValueAsString(value))
                    .isError(false)
                    .build();
        } catch (JsonProcessingException exception) {
            throw new IllegalStateException("Unable to serialize MCP tool result", exception);
        }
    }
}
