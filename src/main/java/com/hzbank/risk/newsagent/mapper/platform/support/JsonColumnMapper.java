package com.hzbank.risk.newsagent.mapper.platform.support;

import com.hzbank.risk.newsagent.common.platform.constant.ErrorMessages;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ArrayNode;
import com.fasterxml.jackson.databind.node.ObjectNode;

import org.springframework.dao.DataRetrievalFailureException;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.Map;

/** JsonColumnMapper 类型，封装当前模块的数据与行为。 */
@Component
@lombok.RequiredArgsConstructor
public class JsonColumnMapper {

    private static final TypeReference<List<String>> STRING_LIST = new TypeReference<>() {};

    private static final TypeReference<Map<String, String>> STRING_MAP = new TypeReference<>() {};

    private final ObjectMapper objectMapper;

    /** 处理 objectNode 对应的业务逻辑。 */
    public JsonNode objectNode(Object value) {
        return readTree(value, objectMapper.createObjectNode());
    }

    /** 处理 arrayNode 对应的业务逻辑。 */
    public JsonNode arrayNode(Object value) {
        return readTree(value, objectMapper.createArrayNode());
    }

    /** 处理 stringList 对应的业务逻辑。 */
    public List<String> stringList(Object value) {
        JsonNode node = arrayNode(value);
        try {
            return objectMapper.convertValue(node, STRING_LIST);
        } catch (IllegalArgumentException exception) {
            throw new DataRetrievalFailureException(
                    ErrorMessages.INVALID_JSON_STORED_IN_DATABASE, exception);
        }
    }

    /** 处理 stringMap 对应的业务逻辑。 */
    public Map<String, String> stringMap(Object value) {
        JsonNode node = objectNode(value);
        try {
            return objectMapper.convertValue(node, STRING_MAP);
        } catch (IllegalArgumentException exception) {
            throw new DataRetrievalFailureException(
                    ErrorMessages.INVALID_JSON_STORED_IN_DATABASE, exception);
        }
    }

    /** 转换为目标业务数据格式。 */
    public String toJson(Object value) {
        try {
            return objectMapper.writeValueAsString(value);
        } catch (JsonProcessingException exception) {
            throw new IllegalArgumentException(
                    ErrorMessages.UNABLE_TO_SERIALIZE_JSON_DATABASE_VALUE, exception);
        }
    }

    /** 读取并校验目标资源内容。 */
    private JsonNode readTree(Object value, JsonNode defaultValue) {
        if (value == null) {
            return defaultValue;
        }
        if (value instanceof JsonNode jsonNode) {
            return jsonNode;
        }
        if (value instanceof byte[] bytes) {
            return parse(new String(bytes, java.nio.charset.StandardCharsets.UTF_8), defaultValue);
        }
        return parse(value.toString(), defaultValue);
    }

    /** 解析输入数据并校验格式。 */
    private JsonNode parse(String value, JsonNode defaultValue) {
        if (value.isBlank()) {
            return defaultValue;
        }
        try {
            JsonNode node = objectMapper.readTree(value);
            if (node == null) {
                return defaultValue;
            }
            if (defaultValue instanceof ObjectNode && !node.isObject()) {
                throw new DataRetrievalFailureException(
                        ErrorMessages.EXPECTED_A_JSON_OBJECT_COLUMN);
            }
            if (defaultValue instanceof ArrayNode && !node.isArray()) {
                throw new DataRetrievalFailureException(ErrorMessages.EXPECTED_A_JSON_ARRAY_COLUMN);
            }
            return node;
        } catch (JsonProcessingException exception) {
            throw invalidJson(exception);
        }
    }

    /** 处理 invalidJson 对应的业务逻辑。 */
    private DataRetrievalFailureException invalidJson(JsonProcessingException exception) {
        return new DataRetrievalFailureException(
                ErrorMessages.INVALID_JSON_STORED_IN_DATABASE, exception);
    }
}
