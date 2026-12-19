package com.hzbank.risk.newsagent.runtime;

import io.agentscope.core.message.ToolResultBlock;
import io.agentscope.core.message.ToolResultState;
import io.agentscope.core.permission.PermissionContextState;
import io.agentscope.core.permission.PermissionDecision;
import io.agentscope.core.tool.ToolBase;
import io.agentscope.core.tool.ToolCallParam;
import reactor.core.publisher.Mono;

import java.util.List;
import java.util.Map;

/** 只读回查当前阶段成功的沙箱写入或命令原文。仅读 SDK 快照，无文件访问或命令重放。 */
final class ReadStageInputTool extends ToolBase {

    static final String NAME = "ReadStageInput";

    /** 工具只接收调用标识和页偏移，不允许传入会话、路径或任意字段。 */
    ReadStageInputTool() {
        super(ToolBase.builder().name(NAME)
                .description("Read the original input of a compacted write_file or execute in this stage. "
                        + "Use the tool_call_id from history. Follow next_offset until null. Never re-execute it.")
                .inputSchema(Map.of("type", "object", "properties", Map.of(
                        "tool_call_id", Map.of("type", "string"),
                        "offset", Map.of("type", "integer", "minimum", 0)),
                        "required", List.of("tool_call_id")))
                .readOnly(true).concurrencySafe(true));
    }

    /** 【响应式工具调用】重新核对当前阶段边界及回执，分页取原文。 */
    @Override
    public Mono<ToolResultBlock> callAsync(ToolCallParam param) {
        var context = param.getRuntimeContext();
        var execution = context.get(RuntimeExecutionContext.class);
        String id = param.getToolUseBlock().getId();
        try {
            int start = Integer.parseInt(String.valueOf(param.getInput().getOrDefault("offset", 0)));
            for (var pair : StageToolHistory.current(context)) {
                String field = pair.recoverableField();
                if (field.isEmpty() || !pair.call().getId().equals(param.getInput().get("tool_call_id"))
                        || !pair.succeeded() || !(pair.call().getInput().get(field) instanceof String text)) {
                    continue;
                }
                if (start < 0 || start >= text.length() || Character.isLowSurrogate(text.charAt(start))) {
                    break;
                }
                int end = start + Math.min(4000, text.length() - start);
                if (end < text.length() && Character.isLowSurrogate(text.charAt(end))) {
                    end--;
                }
                var page = execution.objectMapper().createObjectNode().put("tool_call_id", pair.call().getId())
                        .put("field", field).put("offset", start).put("text", text.substring(start, end));
                page.put("next_offset", end == text.length() ? null : Integer.valueOf(end));
                return Mono.just(ToolResultBlock.text(page.toString())
                        .withIdAndName(id, NAME).withState(ToolResultState.SUCCESS));
            }
        } catch (NumberFormatException ignored) {
            // 不回显原始参数。
        }
        return Mono.just(ToolResultBlock.error("Unavailable stage input or invalid offset.").withIdAndName(id, NAME));
    }

    /** 【异步权限校验】不读取其他任务或业务工具。 */
    @Override
    public Mono<PermissionDecision> checkPermissions(Map<String, Object> input, PermissionContextState context) {
        return Mono.just(PermissionDecision.allow("Read this stage's own completed sandbox inputs."));
    }
}
