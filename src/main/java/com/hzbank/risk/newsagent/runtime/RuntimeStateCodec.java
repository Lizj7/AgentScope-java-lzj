package com.hzbank.risk.newsagent.runtime;

import com.hzbank.risk.newsagent.common.platform.constant.ErrorMessages;
import com.hzbank.risk.newsagent.domain.platform.CutoverMode;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ObjectNode;

import io.agentscope.core.message.ContentBlock;
import io.agentscope.core.message.Msg;
import io.agentscope.core.message.MsgRole;
import io.agentscope.core.message.ToolUseBlock;
import io.agentscope.core.state.AgentState;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

/** RuntimeStateCodec 类型，封装当前模块的数据与行为。 */
@Component
@lombok.RequiredArgsConstructor
public class RuntimeStateCodec {

    private static final Logger LOGGER = LoggerFactory.getLogger(RuntimeStateCodec.class);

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
        // 净化历史上下文中非法的 tool call arguments：上一轮 run 在工具调用派发前中断/失败时，
        // SDK 响应解析器可能把"非空但非合法 JSON"的原始片段写入 ToolUseBlock.content 并持久化；
        // 恢复回放时 OpenAIMessageConverter 会原样透传该值作为 function.arguments，触发上游网关
        // 400（"Assistant tool call function.arguments must be valid JSON"）。此处统一兜底修正。
        sanitizeContextToolCalls(agentState, expectedSessionId);
        if (expectedSessionId != null && !expectedSessionId.equals(agentState.getSessionId())) {
            throw new IllegalStateException(
                    ErrorMessages.CHECKPOINT_SESSION_IDENTITY_DOES_NOT_MATCH_THE_REQUEST);
        }
        if (!"platform".equals(agentState.getUserId())) {
            throw new IllegalStateException(ErrorMessages.CHECKPOINT_USER_IDENTITY_IS_INVALID);
        }
        return agentState;
    }

    /**
     * 遍历会话上下文，将 assistant 消息中携带非法 JSON arguments 原始内容的 {@link ToolUseBlock}
     * 替换为基于其结构化 input 重新序列化的合法 JSON，避免回放时被上游模型网关拒绝。
     *
     * <p>仅改写非法项，合法块零扰动；input 缺失或无法序列化时使用 {@code "{}"} 兜底，
     * 保证回放给模型的 function.arguments 恒为合法 JSON 对象。
     */
    private void sanitizeContextToolCalls(AgentState state, String sessionId) {
        List<Msg> context = state.contextMutable();
        List<Msg> sanitized = new ArrayList<>(context.size());
        int fixed = 0;
        for (Msg msg : context) {
            if (msg.getRole() != MsgRole.ASSISTANT) {
                sanitized.add(msg);
                continue;
            }
            List<ToolUseBlock> toolBlocks = msg.getContentBlocks(ToolUseBlock.class);
            if (toolBlocks.isEmpty()) {
                sanitized.add(msg);
                continue;
            }
            boolean dirty = false;
            for (ToolUseBlock block : toolBlocks) {
                if (isValidJsonObject(block.getContent())) {
                    continue;
                }
                LOGGER.warn(
                        "[CHECKPOINT] session {} 检查点存在非法 tool call arguments，已自动净化: "
                                + "tool={}, id={}",
                        sessionId,
                        block.getName(),
                        block.getId());
                dirty = true;
                break;
            }
            if (!dirty) {
                sanitized.add(msg);
                continue;
            }
            List<ContentBlock> rebuilt = new ArrayList<>();
            for (ContentBlock block : msg.getContent()) {
                rebuilt.add(sanitizeToolUseBlock(block));
            }
            fixed++;
            sanitized.add(msg.withContent(rebuilt));
        }
        if (fixed > 0) {
            context.clear();
            context.addAll(sanitized);
        }
    }

    /** 单个 ContentBlock 净化：仅修复 ToolUseBlock 的非法 content，其余块原样保留。 */
    private ContentBlock sanitizeToolUseBlock(ContentBlock block) {
        if (!(block instanceof ToolUseBlock toolUse)) {
            return block;
        }
        if (isValidJsonObject(toolUse.getContent())) {
            return block;
        }
        String argsJson;
        try {
            Map<String, Object> input = toolUse.getInput();
            argsJson = (input == null || input.isEmpty()) ? "{}" : objectMapper.writeValueAsString(input);
        } catch (JsonProcessingException exception) {
            // 极端情况：结构化输入本身不可序列化。按最小改动原则不静默降级，直接抛出。
            throw new IllegalStateException(
                    ErrorMessages.UNABLE_TO_SERIALIZE_AGENTSCOPE_JAVA_STATE, exception);
        }
        return ToolUseBlock.builder()
                .id(toolUse.getId())
                .name(toolUse.getName())
                .input(toolUse.getInput())
                .content(argsJson)
                .metadata(toolUse.getMetadata())
                .state(toolUse.getState())
                .build();
    }

    /** 判断字符串是否为合法 JSON 对象（与 SDK JsonUtils.isValidJsonObject 语义一致）。 */
    private boolean isValidJsonObject(String value) {
        if (value == null || value.isBlank()) {
            return true; // 空内容由 SDK resolveToolCallArgsJson 回退到 input 序列化，安全
        }
        try {
            return objectMapper.readTree(value).isObject();
        } catch (JsonProcessingException exception) {
            return false;
        }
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
