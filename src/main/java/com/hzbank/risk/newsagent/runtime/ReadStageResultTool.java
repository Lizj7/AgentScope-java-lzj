package com.hzbank.risk.newsagent.runtime;

import com.fasterxml.jackson.core.JsonProcessingException;
import io.agentscope.core.message.ToolResultBlock;
import io.agentscope.core.message.ToolResultState;
import io.agentscope.core.permission.PermissionContextState;
import io.agentscope.core.permission.PermissionDecision;
import io.agentscope.core.tool.ToolBase;
import io.agentscope.core.tool.ToolCallParam;
import reactor.core.publisher.Mono;

import java.util.List;
import java.util.Map;

/** 只读回查当前 SDK 会话中已成功发布的阶段产物，禁止跨会话按主键读取。 */
final class ReadStageResultTool extends ToolBase {

    private static final int PAGE_SIZE = 4000;

    /** 仅允许按发布回执和偏移量读取指定字段，避免将整份长报告重新塞回上下文。 */
    ReadStageResultTool() {
        super(ToolBase.builder().name("ReadStageResult")
                .description("Read one page of an accepted stage result in this session. "
                        + "Use next_offset until null for full evidence. Data pages are JSON text fragments.")
                .inputSchema(Map.of("type", "object", "properties", Map.of(
                        "stage_result_id", Map.of("type", "string"),
                        "field", Map.of("type", "string", "enum", List.of("data", "content_markdown", "summary")),
                        "offset", Map.of("type", "integer", "minimum", 0)),
                        "required", List.of("stage_result_id", "field")))
                .readOnly(true).concurrencySafe(true));
    }

    /** 【响应式工具调用】按本次运行上下文配对回执，分页返回原始字段。 */
    @Override
    public Mono<ToolResultBlock> callAsync(ToolCallParam param) {
        var context = param.getRuntimeContext();
        var execution = context.get(RuntimeExecutionContext.class);
        var mapper = execution.objectMapper();
        var args = param.getInput();
        String field = String.valueOf(args.get("field"));
        String callId = param.getToolUseBlock().getId();
        try {
            int start = Integer.parseInt(String.valueOf(args.getOrDefault("offset", 0)));
            if (start >= 0 && List.of("data", "content_markdown", "summary").contains(field)) {
                for (var result : StagePublication.accepted(context.getAgentState().getContext(), mapper)) {
                    if (!result.id().equals(args.get("stage_result_id"))) {
                        continue;
                    }
                    String text = fieldText(execution, result, field);
                    if (start > text.length()
                            || (start < text.length() && Character.isLowSurrogate(text.charAt(start)))) {
                        break;
                    }
                    int end = start + Math.min(PAGE_SIZE, text.length() - start);
                    if (end < text.length() && Character.isLowSurrogate(text.charAt(end))) {
                        end--;
                    }
                    var page = mapper.createObjectNode().put("stage_result_id", result.id())
                            .put("field", field).put("offset", start).put("text", text.substring(start, end));
                    if (end < text.length()) {
                        page.put("next_offset", end);
                    } else {
                        page.putNull("next_offset");
                    }
                    return Mono.just(ToolResultBlock.text(page.toString())
                            .withIdAndName(callId, getName()).withState(ToolResultState.SUCCESS));
                }
            }
        } catch (StageArtifactResolver.StageArtifactException failure) {
            return Mono.just(ToolResultBlock.error(failure.getMessage()).withIdAndName(callId, getName())
                    .withState(ToolResultState.ERROR));
        } catch (NumberFormatException | JsonProcessingException ignored) {
            // 统一返回工具错误，不在响应中暴露调用参数、正文或其他会话信息。
        }
        return Mono.just(ToolResultBlock.error("Invalid page or unavailable stage result in this session.")
                .withIdAndName(callId, getName()));
    }

    /** 每页都复核发布时的摘要，文件不可用时禁止用轻量入参冒充完整结果。 */
    private String fieldText(RuntimeExecutionContext execution, StagePublication result, String field)
            throws JsonProcessingException {
        var mapper = execution.objectMapper();
        boolean data = "data".equals(field);
        Object value = result.input().getOrDefault(field, data ? Map.of() : "");
        if (!"summary".equals(field) && !result.artifactFileRef().isBlank() && !result.artifactSha256().isBlank()) {
            var artifact = StageArtifactResolver.verifyAndReadBySha256(execution.taskWorkDir(),
                    execution.sandboxWorkspaceRoot(), result.artifactFileRef(), result.artifactSha256(), mapper);
            value = data ? StageArtifactResolver.hydrateData(value, artifact, mapper)
                    : StageArtifactResolver.hydrateMarkdown(value == null ? "" : value.toString(), artifact);
        }
        return data ? mapper.writeValueAsString(value) : String.valueOf(value);
    }

    /** 【异步权限校验】仅访问当前会话已经发布的结果。 */
    @Override
    public Mono<PermissionDecision> checkPermissions(Map<String, Object> input, PermissionContextState context) {
        return Mono.just(PermissionDecision.allow("Read this session's accepted stage results."));
    }
}
