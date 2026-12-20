package com.hzbank.risk.newsagent.runtime;

import com.hzbank.risk.newsagent.runtime.async.AsyncServiceJobRegistry;
import io.agentscope.core.agent.RuntimeContext;
import io.agentscope.core.message.Msg;
import io.agentscope.core.message.MsgRole;
import io.agentscope.core.message.TextBlock;
import io.agentscope.core.message.ToolResultBlock;
import io.agentscope.core.message.ToolResultState;
import io.agentscope.core.message.ToolUseBlock;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.regex.Pattern;

/** 只识别完整、无歧义且不含人工交互的调用批次。按 assistant 轮次保护最近历史。 */
final class StageToolHistory {

    private static final Pattern EXIT_ZERO = Pattern.compile("^Exit code:[ \\t]*0(?:\\R|$)");
    private static final Set<String> LOCAL_TOOLS =
            Set.of("read_file", "load_skill_through_path", "write_file", "execute");

    /** 静态工具类。 */
    private StageToolHistory() {}

    /** 在未改写的检查点中定位当前阶段，排除更早阶段及 ID 不唯一的调用。 */
    static List<Pair> current(RuntimeContext context) {
        var execution = context.get(RuntimeExecutionContext.class);
        if (execution == null || execution.workflowGuard() == null) {
            return List.of();
        }
        int boundary = execution.workflowGuard().state().getStageStartedAtContextIndex();
        return pairs(context.getAgentState().getContext(), controlledTools(context)).stream()
                .filter(pair -> pair.start() >= boundary).toList();
    }

    /** 保护同轮所有本地调用，防止压缩后丢失外部工具的输入依据。 */
    static Set<String> controlledTools(RuntimeContext context) {
        var registry = context.get(AsyncServiceJobRegistry.class);
        return registry == null ? Set.of() : registry.names();
    }

    /** 返回原始消息的下标和一一配对的调用，调用 ID 重复时整组跳过。 */
    static List<Pair> pairs(List<Msg> messages, Set<String> controlled) {
        Map<String, Integer> counts = new HashMap<>();
        for (Msg msg : messages) {
            for (ToolUseBlock call : msg.getContentBlocks(ToolUseBlock.class)) {
                counts.merge(call.getId(), 1, Integer::sum);
            }
        }
        var pairs = new ArrayList<Pair>();
        int newerRounds = 0;
        for (int i = messages.size() - 1; i >= 0; i--) {
            Msg msg = messages.get(i);
            if (msg.getRole() == MsgRole.ASSISTANT) {
                collectBatch(messages, i, newerRounds++, counts, pairs, controlled);
            }
        }
        return pairs;
    }

    /** 工具结果可能乱序或在一个 TOOL 消息内返回。整组完整后才允许精简其中的本地工具。 */
    private static void collectBatch(List<Msg> messages, int start, int newer, Map<String, Integer> counts,
            List<Pair> pairs, Set<String> controlled) {
        Map<String, ToolUseBlock> pending = new HashMap<>();
        for (ToolUseBlock call : messages.get(start).getContentBlocks(ToolUseBlock.class)) {
            if (call.getId() == null || call.getId().isBlank() || counts.get(call.getId()) != 1
                    || "RequestHumanInput".equals(call.getName()) || controlled.contains(call.getName())) {
                return;
            }
            pending.put(call.getId(), call);
        }
        if (pending.isEmpty()) {
            return;
        }
        List<Pair> batch = new ArrayList<>();
        for (int i = start + 1; i < messages.size() && messages.get(i).getRole() == MsgRole.TOOL; i++) {
            for (ToolResultBlock result : messages.get(i).getContentBlocks(ToolResultBlock.class)) {
                var call = pending.remove(result.getId());
                if (call == null || !call.getName().equals(result.getName()) || result.isSuspended()
                        || (result.getState() != ToolResultState.SUCCESS
                        && result.getState() != ToolResultState.ERROR)) {
                    return;
                }
                if (LOCAL_TOOLS.contains(call.getName()) && call.getInput() != null
                        && result.getOutput().size() == 1 && result.getOutput().get(0) instanceof TextBlock text
                        && text.getText() != null && !text.getText().isBlank()) {
                    batch.add(new Pair(start, i, newer, call, result, text.getText()));
                }
            }
        }
        if (pending.isEmpty()) {
            pairs.addAll(batch);
        }
    }

    /** 仅按 SDK 已知协议确认成功。业务 MCP、工作流门禁、人工响应均不进入候选。 */
    record Pair(int start, int end, int newer, ToolUseBlock call, ToolResultBlock result, String text) {

        /** 返回解包 JSON 字符串序列化后的文本回执。 */
        String decodedText() {
            return ToolBatchSupport.unwrapJsonString(text);
        }

        /** 工具框架 SUCCESS 有时仍包含命令失败或写入失败。 */
        boolean succeeded() {
            String decoded = decodedText();
            if (result.getState() != ToolResultState.SUCCESS || decoded.stripLeading().startsWith("Error:")
                    || decoded.contains("\"offloaded\":true")) {
                return false;
            }
            return switch (call.getName()) {
                case "execute" -> EXIT_ZERO.matcher(decoded).find() && !decoded.endsWith("(output was truncated)");
                case "write_file" -> call.getInput().get("path") instanceof String path && !path.isBlank()
                        && matchesWriteReceipt(decoded.strip(), path);
                case "load_skill_through_path" -> decoded.startsWith("Loaded immutable session SKILL: ");
                case "read_file" -> true;
                default -> false;
            };
        }

        /** 兼容绝对路径入参被 SDK 归一化为相对工作区路径后的写入回执。 */
        private static boolean matchesWriteReceipt(String decoded, String path) {
            String prefix = "Written to ";
            if (!decoded.startsWith(prefix)) {
                return false;
            }
            String written = decoded.substring(prefix.length());
            if (written.isBlank()) {
                return false;
            }
            if (written.equals(path)) {
                return true;
            }
            String normalizedWritten = stripLeadingDotSlash(written);
            String normalizedPath = stripLeadingDotSlash(path);
            return normalizedWritten.equals(normalizedPath) || normalizedPath.endsWith("/" + normalizedWritten);
        }

        /** 去除单个或多个前导 {@code ./}。 */
        private static String stripLeadingDotSlash(String value) {
            String result = value;
            while (result.startsWith("./")) {
                result = result.substring(2);
            }
            return result;
        }

        /** 仅允许精简固定技能版本中的 references，正文、其他任务文件及不同分页都保留。 */
        boolean reference() {
            if (!(call.getInput().get("path") instanceof String path) || path.contains("..")) {
                return false;
            }
            return switch (call.getName()) {
                case "load_skill_through_path" -> path.startsWith("references/")
                        && call.getInput().containsKey("skillId");
                case "read_file" -> ("/" + path).contains("/skills/") && path.contains("/references/");
                default -> false;
            };
        }

        /** 对成功写入和执行过的入参提供精确的历史回查，避免依赖文件当前内容。 */
        String recoverableField() {
            return switch (call.getName()) {
                case "write_file" -> "content";
                case "execute" -> "command";
                default -> "";
            };
        }
    }
}
