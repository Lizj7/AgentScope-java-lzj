package com.hzbank.risk.newsagent.runtime;

import com.hzbank.risk.newsagent.common.platform.constant.ErrorMessages;
import com.hzbank.risk.newsagent.domain.platform.CutoverMode;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ObjectNode;

import io.agentscope.core.state.AgentState;

import org.springframework.stereotype.Component;

/** RuntimeStateCodec 类型，封装当前模块的数据与行为。 */
@Component
@lombok.RequiredArgsConstructor
public class RuntimeStateCodec {

    private static final String RUNTIME_NAME = "agentscope-java";

    private final ObjectMapper objectMapper;

    /** 处理 emptyEnvelope 对应的业务逻辑。 */
    public ObjectNode emptyEnvelope() {
        ObjectNode node = objectMapper.createObjectNode();
        node.put("runtime", RUNTIME_NAME);
        node.put("version", 1);
        node.putNull("agent_state");
        return node;
    }

    /** 处理 emptyEnvelope 对应的业务逻辑。 */
    public ObjectNode emptyEnvelope(CutoverMode cutoverMode) {
        ObjectNode node = emptyEnvelope();
        ObjectNode cutover = objectMapper.createObjectNode();
        cutover.put("mode", cutoverMode.name());
        cutover.put("cohort", "java-" + cutoverMode.name().toLowerCase(java.util.Locale.ROOT));
        node.set("cutover", cutover);
        return node;
    }

    /** 处理 encode 对应的业务逻辑。 */
    public ObjectNode encode(AgentState state) {
        return encode(state, null);
    }

    /** 处理 encode 对应的业务逻辑。 */
    public ObjectNode encode(AgentState state, JsonNode previousEnvelope) {
        ObjectNode node = emptyEnvelope();
        if (previousEnvelope != null && previousEnvelope.path("cutover").isObject()) {
            node.set("cutover", previousEnvelope.path("cutover").deepCopy());
        }
        try {
            node.set("agent_state", objectMapper.readTree(state.toJson()));
            return node;
        } catch (JsonProcessingException exception) {
            throw new IllegalStateException(
                    ErrorMessages.UNABLE_TO_SERIALIZE_AGENTSCOPE_JAVA_STATE, exception);
        }
    }

    /** 处理 decode 对应的业务逻辑。 */
    public AgentState decode(JsonNode envelope) {
        return decode(envelope, null);
    }

    /** 处理 decode 对应的业务逻辑。 */
    public AgentState decode(JsonNode envelope, String expectedSessionId) {
        requireJavaEnvelope(envelope);
        JsonNode state = envelope.path("agent_state");
        if (state.isMissingNode() || state.isNull()) {
            return null;
        }
        AgentState agentState = AgentState.fromJsonString(state.toString());
        if (expectedSessionId != null && !expectedSessionId.equals(agentState.getSessionId())) {
            throw new IllegalStateException(
                    ErrorMessages.CHECKPOINT_SESSION_IDENTITY_DOES_NOT_MATCH_THE_REQUEST);
        }
        if (!"platform".equals(agentState.getUserId())) {
            throw new IllegalStateException(ErrorMessages.CHECKPOINT_USER_IDENTITY_IS_INVALID);
        }
        return agentState;
    }

    /** 检查业务前置条件，不满足时抛出统一异常。 */
    public void requireJavaEnvelope(JsonNode envelope) {
        if (envelope == null || !RUNTIME_NAME.equals(envelope.path("runtime").asText())) {
            throw new IllegalStateException(
                    ErrorMessages
                            .CHECKPOINT_WAS_NOT_CREATED_BY_AGENTSCOPE_JAVA_AND_CANNOT_BE_RESUMED);
        }
        if (envelope.path("version").asInt() != 1) {
            throw new IllegalStateException(
                    ErrorMessages.UNSUPPORTED_AGENTSCOPE_JAVA_CHECKPOINT_VERSION);
        }
    }
}
