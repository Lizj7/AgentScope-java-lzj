package com.agentscope.platform.runtime;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ObjectNode;
import com.agentscope.platform.domain.CutoverMode;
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

    public ObjectNode emptyEnvelope(CutoverMode cutoverMode) {
        ObjectNode node = emptyEnvelope();
        ObjectNode cutover = objectMapper.createObjectNode();
        cutover.put("mode", cutoverMode.name());
        cutover.put("cohort", "java-" + cutoverMode.name().toLowerCase(java.util.Locale.ROOT));
        node.set("cutover", cutover);
        return node;
    }

    public ObjectNode encode(AgentState state) {
        return encode(state, null);
    }

    public ObjectNode encode(AgentState state, JsonNode previousEnvelope) {
        ObjectNode node = emptyEnvelope();
        if (previousEnvelope != null && previousEnvelope.path("cutover").isObject()) {
            node.set("cutover", previousEnvelope.path("cutover").deepCopy());
        }
        try {
            node.set("agent_state", objectMapper.readTree(state.toJson()));
            return node;
        } catch (JsonProcessingException exception) {
            throw new IllegalStateException("Unable to serialize AgentScope Java state", exception);
        }
    }

    public AgentState decode(JsonNode envelope) {
        return decode(envelope, null);
    }

    public AgentState decode(JsonNode envelope, String expectedSessionId) {
        requireJavaEnvelope(envelope);
        JsonNode state = envelope.path("agent_state");
        if (state.isMissingNode() || state.isNull()) {
            return null;
        }
        AgentState agentState = AgentState.fromJsonString(state.toString());
        if (expectedSessionId != null && !expectedSessionId.equals(agentState.getSessionId())) {
            throw new IllegalStateException("Checkpoint session identity does not match the request");
        }
        if (!"platform".equals(agentState.getUserId())) {
            throw new IllegalStateException("Checkpoint user identity is invalid");
        }
        return agentState;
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
