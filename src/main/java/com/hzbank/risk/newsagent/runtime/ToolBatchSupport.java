package com.hzbank.risk.newsagent.runtime;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.DeserializationFeature;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.ObjectReader;
import io.agentscope.core.agent.Agent;
import io.agentscope.core.event.AgentEvent;
import io.agentscope.core.event.AgentEventEmitter;
import io.agentscope.core.event.ToolResultEndEvent;
import io.agentscope.core.event.ToolResultStartEvent;
import io.agentscope.core.event.ToolResultTextDeltaEvent;
import io.agentscope.core.message.Msg;
import io.agentscope.core.message.MsgRole;
import io.agentscope.core.message.TextBlock;
import io.agentscope.core.message.ToolResultBlock;
import io.agentscope.core.message.ToolResultState;
import io.agentscope.core.message.ToolUseBlock;
import io.agentscope.core.middleware.ActingInput;
import io.agentscope.core.state.AgentState;
import io.agentscope.core.tool.ToolResultMessageBuilder;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;
import reactor.core.scheduler.Schedulers;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.function.Consumer;
import java.util.function.Function;
import java.util.stream.Collectors;

/** 工作流与脚本门禁共用的 SDK 2.0.3 回执派发和阶段证据配对。 */
final class ToolBatchSupport {
    private static final ObjectReader STRICT_READER = new ObjectMapper().reader()
            .with(DeserializationFeature.FAIL_ON_TRAILING_TOKENS);

    /** 无状态工具类。 */
    private ToolBatchSupport() {}

    /** 合并工具回执中的文本块，并解包 SDK 对 String 返回值做的 JSON 字符串序列化。 */
    static String decodeToolOutput(ToolResultBlock result) {
        if (result == null || result.getOutput() == null) {
            return "";
        }
        String raw = result.getOutput().stream()
                .filter(TextBlock.class::isInstance)
                .map(TextBlock.class::cast)
                .map(TextBlock::getText)
                .filter(Objects::nonNull)
                .collect(Collectors.joining("\n"));
        return unwrapJsonString(raw);
    }

    /** 仅当整段文本是单个合法 JSON 字符串字面量时解包，其余内容原样返回。 */
    static String unwrapJsonString(String raw) {
        if (raw == null) {
            return "";
        }
        String trimmed = raw.strip();
        if (trimmed.length() < 2 || !trimmed.startsWith("\"") || !trimmed.endsWith("\"")) {
            return raw;
        }
        try {
            JsonNode node = STRICT_READER.readTree(trimmed);
            return node != null && node.isTextual() ? node.asText() : raw;
        } catch (JsonProcessingException ignored) {
            return raw;
        }
    }

    /** 被拦截的原始调用和拒绝详情。 */
    record Denied(ToolUseBlock call, Map<String, Object> details) {}

    /** 当前阶段已成功的工具调用，按回执在历史中的顺序排列。 */
    record Success(ToolUseBlock call, ToolResultBlock result, int index) {}

    /** 回溯到阶段推进批次的模型请求，只采纳阶段边界之后且名称和调用编号均匹配的成功回执。 */
    static List<Success> successes(AgentState state, int boundary) {
        List<Msg> history = state.getContext();
        int first = Math.min(Math.max(0, boundary), history.size());
        while (first > 0 && history.get(first - 1).getRole() == MsgRole.TOOL) {
            first--;
        }
        List<Success> successes = new ArrayList<>();
        Map<String, ToolUseBlock> inputs = new HashMap<>();
        for (int i = Math.max(0, first - 1); i < history.size(); i++) {
            Msg message = history.get(i);
            if (message.getRole() == MsgRole.ASSISTANT) {
                inputs.clear();
                for (ToolUseBlock call : message.getContentBlocks(ToolUseBlock.class)) {
                    inputs.put(call.getId(), call);
                }
            } else if (i >= boundary && message.getRole() == MsgRole.TOOL) {
                for (ToolResultBlock result : message.getContentBlocks(ToolResultBlock.class)) {
                    ToolUseBlock call = inputs.remove(result.getId());
                    if (call != null && call.getName().equals(result.getName())
                            && result.getState() == ToolResultState.SUCCESS) {
                        successes.add(new Success(call, result, i));
                    }
                }
            }
        }
        return successes;
    }

    /** 缺失参数按空字符串处理，与工具校验保持一致。 */
    static String argument(ToolUseBlock call, String key) {
        Object value = call.getInput() == null ? null : call.getInput().get(key);
        return value == null ? "" : value.toString();
    }

    /** 【响应式工具批次回调】先串行投递拒绝回执，再对允许的调用派发一次。 */
    static Flux<AgentEvent> dispatch(Agent agent, AgentState state, RuntimeExecutionContext execution,
            List<ToolUseBlock> allowed, List<Denied> denied, String marker, Consumer<Map<String, Object>> audit,
            Function<ActingInput, Flux<AgentEvent>> next) {
        Flux<AgentEvent> receipts = Flux.fromIterable(denied)
                .concatMap(item -> emitDenied(item, agent, state, execution, marker, audit))
                // 2.0.3 的 acting 仅消费中间件流中的停止信号，自建事件还须投递至外层 streamEvents。
                .transformDeferredContextual((events, view) -> AgentEventEmitter.fromContext(view)
                        .map(emitter -> events.doOnNext(emitter::emit)).orElse(events));
        return allowed.isEmpty() ? receipts
                : receipts.concatWith(Flux.defer(() -> next.apply(new ActingInput(allowed))));
    }

    /** 【响应式串行订阅】每个拒绝只写一次上下文，审计切换到弹性线程池后再发出完整事件。 */
    private static Flux<AgentEvent> emitDenied(Denied denied, Agent agent, AgentState state,
            RuntimeExecutionContext execution, String marker, Consumer<Map<String, Object>> audit) {
        ToolUseBlock call = denied.call();
        String id = call.getId();
        String name = call.getName();
        String reply = state.getReplyId();
        var payload = new LinkedHashMap<>(denied.details());
        payload.put("accepted", false);
        payload.put(marker, true);
        payload.put("tool_name", name);
        String json = execution.objectMapper().valueToTree(payload).toString();
        ToolResultBlock result = ToolResultBlock.text(json).withIdAndName(id, name)
                .withState(ToolResultState.DENIED);
        state.contextMutable().add(ToolResultMessageBuilder.buildToolResultMsg(result, call, agent.getName()));
        return Mono.fromRunnable(() -> audit.accept(payload))
                .subscribeOn(Schedulers.boundedElastic())
                .thenMany(Flux.just(new ToolResultStartEvent(reply, id, name),
                        new ToolResultTextDeltaEvent(reply, id, name, json),
                        new ToolResultEndEvent(reply, id, name, ToolResultState.DENIED)));
    }
}
