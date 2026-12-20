package com.hzbank.risk.newsagent.runtime;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.hzbank.risk.newsagent.runtime.StageToolHistory.Pair;
import io.agentscope.core.agent.RuntimeContext;
import io.agentscope.core.message.ContentBlock;
import io.agentscope.core.message.Msg;
import io.agentscope.core.message.TextBlock;
import io.agentscope.core.message.ToolResultBlock;
import io.agentscope.core.message.ToolResultState;
import io.agentscope.core.message.ToolUseBlock;
import io.agentscope.core.middleware.ReasoningInput;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** 对模型输入副本做确定性精简。始终保留调用 ID、工具名、配对关系及最近四轮完整内容。 */
final class StageHistoryCompactor {

    private static final int PROTECTED_ROUNDS = 4;
    private static final int LONG_ARGUMENT = 1024;
    private static final ObjectMapper JSON = new ObjectMapper();

    /** 只处理明确列出的本地工具，不泛化删除历史。 */
    private StageHistoryCompactor() {}

    /** 由新到旧扫描。相同入参的后续成功调用才可作为错误已解决的依据。 */
    static ReasoningInput compact(RuntimeContext context, ReasoningInput input, int tier, Map<String, Integer> counts) {
        Map<String, Pair> original = new HashMap<>();
        for (Pair pair : StageToolHistory.current(context)) {
            original.put(pair.call().getId(), pair);
        }
        List<Msg> projected = new ArrayList<>(input.messages());
        Map<Invocation, Pair> successes = new HashMap<>();
        boolean canRead = input.tools() != null && input.tools().stream()
                .anyMatch(tool -> ReadStageInputTool.NAME.equals(tool.getName()));
        for (Pair pair : StageToolHistory.pairs(input.messages(), StageToolHistory.controlledTools(context))) {
            var call = pair.call();
            Pair raw = original.get(call.getId());
            if (raw == null || !raw.call().getName().equals(call.getName())
                    || !raw.call().getInput().equals(call.getInput()) || !raw.text().equals(pair.text())) {
                continue;
            }
            Invocation key = new Invocation(call.getName(), call.getInput());
            Pair later = successes.get(key);
            if (pair.newer() >= PROTECTED_ROUNDS) {
                if (later != null && later.start() > pair.start()) {
                    compactResult(pair, later, projected, tier, counts);
                }
                if (canRead && pair.succeeded() && tier >= 75) {
                    compactArgument(pair, projected, tier, counts);
                }
            }
            if (pair.succeeded()) {
                successes.putIfAbsent(key, pair);
            }
        }
        return counts.isEmpty() ? input : new ReasoningInput(projected, input.tools(), input.options());
    }

    /** 相同路径、版本、分页和正文的参考文档只留最新副本。错误仅缩短已被同参成功重试解决的长诊断。 */
    private static void compactResult(Pair pair, Pair later, List<Msg> projected, int tier,
            Map<String, Integer> counts) {
        String reason;
        String replacement;
        String decoded = pair.decodedText();
        if (pair.reference() && pair.succeeded() && pair.text().equals(later.text())) {
            reason = "duplicate_reference";
            replacement = "[Identical reference retained at tool_call_id=" + later.call().getId() + "]";
        } else if (tier >= 85 && (pair.result().getState() == ToolResultState.ERROR
                || decoded.stripLeading().startsWith("Error:"))) {
            reason = "resolved_error";
            int prefix = decoded.offsetByCodePoints(0, Math.min(256, decoded.codePointCount(
                    0, decoded.length())));
            replacement = decoded.substring(0, prefix)
                    + " [Earlier error resolved by identical retry " + later.call().getId() + "]";
        } else {
            return;
        }
        if (replacement.length() >= pair.text().length()) {
            return;
        }
        var result = pair.result();
        var shorter = ToolResultBlock.builder().id(result.getId()).name(result.getName())
                .state(result.getState()).metadata(result.getMetadata())
                .output(TextBlock.builder().text(replacement).build()).build();
        replace(projected, pair.end(), result, shorter);
        counts.merge(reason, 1, Integer::sum);
    }

    /** 入参的结构化与原始 JSON 表示必须同步更新，避免网关优先发送旧 content。 */
    private static void compactArgument(Pair pair, List<Msg> projected, int tier, Map<String, Integer> counts) {
        String field = pair.recoverableField();
        ToolUseBlock call = pair.call();
        if (field.isEmpty() || (field.equals("command") && tier < 85)
                || !(call.getInput().get(field) instanceof String value) || value.length() < LONG_ARGUMENT) {
            return;
        }
        var args = new LinkedHashMap<>(call.getInput());
        args.put(field, "[Completed. Original " + value.length() + " chars available via ReadStageInput "
                + "tool_call_id=" + call.getId() + ". Do not repeat.]");
        try {
            var shorter = ToolUseBlock.builder().id(call.getId()).name(call.getName()).state(call.getState())
                    .metadata(call.getMetadata()).input(args).content(JSON.writeValueAsString(args)).build();
            replace(projected, pair.start(), call, shorter);
            counts.merge(call.getName(), 1, Integer::sum);
        } catch (JsonProcessingException ignored) {
            // 无法安全重建参数时保留完整调用，不丢失原始内容。
        }
    }

    /** 每次基于已修改的副本替换一个块，兼容单条消息内多个工具。 */
    private static void replace(List<Msg> messages, int index, ContentBlock original, ContentBlock replacement) {
        Msg msg = messages.get(index);
        List<ContentBlock> blocks = new ArrayList<>(msg.getContent());
        blocks.set(blocks.indexOf(original), replacement);
        messages.set(index, msg.withContent(blocks));
    }

    /** 精确比较工具及所有参数，包含技能名、路径和分页等。 */
    private record Invocation(String name, Map<String, Object> args) {}
}
