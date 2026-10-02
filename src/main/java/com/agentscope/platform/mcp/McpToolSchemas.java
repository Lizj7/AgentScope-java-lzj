package com.agentscope.platform.mcp;

import io.modelcontextprotocol.spec.McpSchema;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

public final class McpToolSchemas {

    private static final McpSchema.ToolAnnotations READ_ONLY = new McpSchema.ToolAnnotations(
            null, true, false, true, null, null);

    private McpToolSchemas() {
    }

    public static McpSchema.Tool tool(
            String name,
            String description,
            Map<String, Object> properties,
            List<String> required) {
        return McpSchema.Tool.builder()
                .name(name)
                .description(description)
                .inputSchema(new McpSchema.JsonSchema(
                        "object", properties, required, false, null, null))
                .outputSchema(Map.of("type", "object", "additionalProperties", true))
                .annotations(READ_ONLY)
                .build();
    }

    public static Map<String, Object> string(String description) {
        return Map.of("type", "string", "description", description);
    }

    public static Map<String, Object> integer(String description, int defaultValue) {
        Map<String, Object> schema = new LinkedHashMap<>();
        schema.put("type", "integer");
        schema.put("description", description);
        schema.put("default", defaultValue);
        return schema;
    }

    public static Map<String, Object> stringArray(String description) {
        Map<String, Object> schema = new LinkedHashMap<>();
        schema.put("type", List.of("array", "null"));
        schema.put("description", description);
        schema.put("items", Map.of("type", "string"));
        schema.put("default", null);
        return schema;
    }

    public static Map<String, Object> requiredStringArray(String description) {
        return Map.of(
                "type", "array",
                "description", description,
                "items", Map.of("type", "string"));
    }
}
