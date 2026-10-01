package com.agentscope.platform.persistence;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ArrayNode;
import com.fasterxml.jackson.databind.node.ObjectNode;
import java.util.List;
import java.util.Map;
import org.springframework.dao.DataRetrievalFailureException;
import org.springframework.stereotype.Component;

@Component
public class JsonColumnMapper {

    private static final TypeReference<List<String>> STRING_LIST = new TypeReference<>() {
    };

    private static final TypeReference<Map<String, String>> STRING_MAP = new TypeReference<>() {
    };

    private final ObjectMapper objectMapper;

    public JsonColumnMapper(ObjectMapper objectMapper) {
        this.objectMapper = objectMapper;
    }

    public JsonNode objectNode(Object value) {
        return readTree(value, objectMapper.createObjectNode());
    }

    public JsonNode arrayNode(Object value) {
        return readTree(value, objectMapper.createArrayNode());
    }

    public List<String> stringList(Object value) {
        JsonNode node = arrayNode(value);
        try {
            return objectMapper.convertValue(node, STRING_LIST);
        } catch (IllegalArgumentException exception) {
            throw new DataRetrievalFailureException("Invalid JSON stored in database", exception);
        }
    }

    public Map<String, String> stringMap(Object value) {
        JsonNode node = objectNode(value);
        try {
            return objectMapper.convertValue(node, STRING_MAP);
        } catch (IllegalArgumentException exception) {
            throw new DataRetrievalFailureException("Invalid JSON stored in database", exception);
        }
    }

    public String toJson(Object value) {
        try {
            return objectMapper.writeValueAsString(value);
        } catch (JsonProcessingException exception) {
            throw new IllegalArgumentException("Unable to serialize JSON database value", exception);
        }
    }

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
                throw new DataRetrievalFailureException("Expected a JSON object column");
            }
            if (defaultValue instanceof ArrayNode && !node.isArray()) {
                throw new DataRetrievalFailureException("Expected a JSON array column");
            }
            return node;
        } catch (JsonProcessingException exception) {
            throw invalidJson(exception);
        }
    }

    private DataRetrievalFailureException invalidJson(JsonProcessingException exception) {
        return new DataRetrievalFailureException("Invalid JSON stored in database", exception);
    }
}
