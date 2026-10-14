package com.agentscope.platform.mcp;

import io.modelcontextprotocol.spec.McpSchema;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** McpToolSchemas 类型，封装当前模块的数据与行为。 */
public final class McpToolSchemas {

    private static final McpSchema.ToolAnnotations READ_ONLY =
            new McpSchema.ToolAnnotations(null, true, false, true, null, null);

    /** 创建业务对象并返回处理结果。 */
    private McpToolSchemas() {}

    /** 处理 tool 对应的业务逻辑。 */
    public static McpSchema.Tool tool(
            String name,
            String description,
            Map<String, Object> properties,
            List<String> required) {
        return McpSchema.Tool.builder()
                .name(name)
                .description(description)
                .inputSchema(
                        new McpSchema.JsonSchema("object", properties, required, false, null, null))
                .outputSchema(Map.of("type", "object", "additionalProperties", true))
                .annotations(READ_ONLY)
                .build();
    }

    /** 处理 string 对应的业务逻辑。 */
    public static Map<String, Object> string(String description) {
        return Map.of("type", "string", "description", description);
    }

    /** 处理 integer 对应的业务逻辑。 */
    public static Map<String, Object> integer(String description, int defaultValue) {
        Map<String, Object> schema = new LinkedHashMap<>();
        schema.put("type", "integer");
        schema.put("description", description);
        schema.put("default", defaultValue);
        return schema;
    }

    /** 处理 stringArray 对应的业务逻辑。 */
    public static Map<String, Object> stringArray(String description) {
        Map<String, Object> schema = new LinkedHashMap<>();
        schema.put("type", List.of("array", "null"));
        schema.put("description", description);
        schema.put("items", Map.of("type", "string"));
        schema.put("default", null);
        return schema;
    }

    /** 处理 requiredStringArray 对应的业务逻辑。 */
    public static Map<String, Object> requiredStringArray(String description) {
        return Map.of(
                "type", "array", "description", description, "items", Map.of("type", "string"));
    }
}
