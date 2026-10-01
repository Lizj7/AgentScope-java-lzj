package com.agentscope.platform.runtime;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ObjectNode;
import io.agentscope.core.state.AgentState;
import org.springframework.stereotype.Component;

@Component
public class RuntimeStateCodec {

    private static final String RUNTIME_NAME = "agentscope-java";

    private final ObjectMapper objectMapper;

    public RuntimeStateCodec(ObjectMapper objectMapper) {
        this.objectMapper = objectMapper;
    }

    public ObjectNode emptyEnvelope() {
        ObjectNode node = objectMapper.createObjectNode();
        node.put("runtime", RUNTIME_NAME);
        node.put("version", 1);
        node.putNull("agent_state");
        return node;
    }

    public ObjectNode encode(AgentState state) {
        ObjectNode node = emptyEnvelope();
        try {
            node.set("agent_state", objectMapper.readTree(state.toJson()));
            return node;
        } catch (JsonProcessingException exception) {
            throw new IllegalStateException("Unable to serialize AgentScope Java state", exception);
        }
    }

    public AgentState decode(JsonNode envelope) {
        requireJavaEnvelope(envelope);
        JsonNode state = envelope.path("agent_state");
        if (state.isMissingNode() || state.isNull()) {
            return null;
        }
        return AgentState.fromJsonString(state.toString());
    }

    public void requireJavaEnvelope(JsonNode envelope) {
        if (envelope == null || !RUNTIME_NAME.equals(envelope.path("runtime").asText())) {
            throw new IllegalStateException(
                    "Checkpoint was not created by AgentScope Java and cannot be resumed");
        }
        if (envelope.path("version").asInt() != 1) {
            throw new IllegalStateException("Unsupported AgentScope Java checkpoint version");
        }
    }
}
