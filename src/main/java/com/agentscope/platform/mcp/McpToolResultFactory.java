package com.agentscope.platform.mcp;

import com.agentscope.platform.common.constant.ErrorMessages;
import com.agentscope.platform.common.exception.DataQueryUnavailableException;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;

import io.modelcontextprotocol.spec.McpSchema;

import org.springframework.stereotype.Component;

import java.util.function.Supplier;

/** McpToolResultFactory 类型，封装当前模块的数据与行为。 */
@Component
@lombok.RequiredArgsConstructor
public class McpToolResultFactory {

    private final ObjectMapper objectMapper;

    /** 处理 success 对应的业务逻辑。 */
    public McpSchema.CallToolResult success(Object value) {
        try {
            return McpSchema.CallToolResult.builder()
                    .structuredContent(objectMapper.convertValue(value, Object.class))
                    .addTextContent(objectMapper.writeValueAsString(value))
                    .isError(false)
                    .build();
        } catch (JsonProcessingException exception) {
            throw new IllegalStateException(
                    ErrorMessages.UNABLE_TO_SERIALIZE_MCP_TOOL_RESULT, exception);
        }
    }

    /** 处理 query 对应的业务逻辑。 */
    public McpSchema.CallToolResult query(Supplier<Object> query) {
        try {
            return success(query.get());
        } catch (DataQueryUnavailableException exception) {
            return McpSchema.CallToolResult.builder()
                    .isError(true)
                    .addTextContent(exception.getMessage())
                    .build();
        }
    }
}
