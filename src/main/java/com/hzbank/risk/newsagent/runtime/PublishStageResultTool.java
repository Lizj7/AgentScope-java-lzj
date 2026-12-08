package com.hzbank.risk.newsagent.runtime;

import com.hzbank.risk.newsagent.common.platform.constant.RecordStatus;

import io.agentscope.core.message.TextBlock;
import io.agentscope.core.message.ToolResultBlock;
import io.agentscope.core.message.ToolResultState;
import io.agentscope.core.permission.PermissionContextState;
import io.agentscope.core.permission.PermissionDecision;
import io.agentscope.core.state.AgentState;
import io.agentscope.core.tool.ToolBase;
import io.agentscope.core.tool.ToolCallParam;

import reactor.core.publisher.Mono;

import java.util.List;
import java.util.Map;

/** PublishStageResultTool 类型，封装当前模块的数据与行为。 */
public final class PublishStageResultTool extends ToolBase {

    /** 创建业务对象并返回处理结果。 */
    public PublishStageResultTool() {
        super(
                ToolBase.builder()
                        .name("PublishStageResult")
                        .description(
                                "Persist a complete readable result for the current workflow"
                                    + " stage. For the terminal save-data stage, pass the uid"
                                    + " returned by news_save_data as data.uid so the final"
                                    + " result carries the report/customer-list identifier as an"
                                    + " independent field.")
                        .inputSchema(
                                Map.of(
                                        "type", "object",
                                        "properties",
                                                Map.of(
                                                        "stage_code", Map.of("type", "string"),
                                                        "stage_name", Map.of("type", "string"),
                                                        "status", Map.of("type", "string"),
                                                        "summary",
                                                                Map.of(
                                                                        "type",
                                                                        "string",
                                                                        "description",
                                                                        "Concise Markdown stage"
                                                                                + " summary"
                                                                                + " strictly around"
                                                                                + " 40-60 Chinese"
                                                                                + " characters"
                                                                                + " (about 50"
                                                                                + " chars). Must"
                                                                                + " use Markdown"
                                                                                + " **bold** to"
                                                                                + " highlight the"
                                                                                + " core verdict"
                                                                                + " and key numbers"
                                                                                + " in 1 compact"
                                                                                + " line so the UI"
                                                                                + " renders bold"
                                                                                + " highlights; keep"
                                                                                + " full details in"
                                                                                + " content_markdown."),
                                                        "content_markdown",
                                                                Map.of("type", "string"),
                                                        "data",
                                                                Map.of(
                                                                        "type",
                                                                        "object",
                                                                        "description",
                                                                        "Structured stage payload."
                                                                                + " For the terminal"
                                                                                + " save-data stage, must"
                                                                                + " carry 'uid' — the"
                                                                                + " value returned by"
                                                                                + " news_save_data"
                                                                                + " (shared by the report"
                                                                                + " and its customer"
                                                                                + " list).",
                                                                        "properties",
                                                                        Map.of(
                                                                                "uid",
                                                                                Map.of(
                                                                                        "type",
                                                                                        "string",
                                                                                        "description",
                                                                                        "Report/customer-list"
                                                                                                + " uid"
                                                                                                + " returned by"
                                                                                                + " news_save_data"
                                                                                                + " (terminal"
                                                                                                + " stage only)."
                                                                                        )),
                                                                        "additionalProperties",
                                                                        true)),
                                        "required",
                                                List.of(
                                                        "stage_code",
                                                        "stage_name",
                                                        "summary",
                                                        "content_markdown")))
                        .readOnly(false)
                        .concurrencySafe(false));
    }

    /**
     * SKILL 约定终版报告用 {@code final_report} 标识，但 manifest 中 terminal 阶段名是
     * {@code report_generation}。此前二者必须严格相等，导致 agent 按 SKILL 传 final_report
     * 被拒（stage_output_mismatch）。
     * 现允许在 terminal 阶段将 final_report 归一化为当前阶段名。
     */
    private static final String FINAL_REPORT_ALIAS = "final_report";

    /** 【响应式异步工具调用 | 返回 Mono】校验当前阶段并持久化阶段产物与状态快照。 */
    @Override
    public Mono<ToolResultBlock> callAsync(ToolCallParam parameter) {
        RuntimeExecutionContext context =
                parameter.getRuntimeContext().get(RuntimeExecutionContext.class);
        Map<String, Object> input = parameter.getInput();
        String requested = text(input, "stage_code").strip();
        String currentStage = context.workflowGuard().state().getCurrentStage();
        // final_report 是终版报告的约定别名；仅当它与当前阶段不同时才做归一化。
        String stageCode =
                !requested.equals(currentStage) && FINAL_REPORT_ALIAS.equals(requested)
                        ? currentStage
                        : requested;
        if (!stageCode.equals(currentStage)) {
            return Mono.just(
                    response(
                            parameter,
                            "{\"accepted\":false,\"error\":{\"code\":\"stage_output_mismatch\","
                                    + "\"current_stage\":\""
                                    + escape(currentStage == null ? "" : currentStage)
                                    + "\"}}"));
        }
        AgentState state = parameter.getRuntimeContext().getAgentState();
        context.workflowGuard().recordStageOutput(stageCode);
        // 先确定主键再落库，以便随响应回传供审计追溯。
        String stageResultId = com.hzbank.risk.newsagent.util.IdGenerator.stageResultId();
        context.journalService()
                .persistStageResult(
                        stageResultId,
                        context.sessionId(),
                        context.runId(),
                        stageCode,
                        text(input, "stage_name"),
                        optionalText(input, "status", RecordStatus.COMPLETED),
                        text(input, "summary"),
                        text(input, "content_markdown"),
                        input.getOrDefault("data", Map.of()),
                        context.stateCodec().encode(state, context.checkpointEnvelope()),
                        context.objectMapper().valueToTree(context.workflowGuard().state()));
        return Mono.just(
                response(
                        parameter,
                        "{\"accepted\":true,\"stage_code\":\""
                                + escape(stageCode)
                                + "\",\"stage_result_id\":\""
                                + stageResultId
                                + "\"}"));
    }

    /** 【响应式异步权限校验 | 返回 Mono】阶段产物属于平台内部流水记录，默认放行。 */
    @Override
    public Mono<PermissionDecision> checkPermissions(
            Map<String, Object> input, PermissionContextState permissionContext) {
        return Mono.just(PermissionDecision.allow("Stage results are internal journal records."));
    }

    /** 处理 response 对应的业务逻辑。 */
    private ToolResultBlock response(ToolCallParam parameter, String value) {
        return ToolResultBlock.builder()
                .id(parameter.getToolUseBlock().getId())
                .name(getName())
                .output(TextBlock.builder().text(value).build())
                .state(ToolResultState.SUCCESS)
                .build();
    }

    /** 处理 text 对应的业务逻辑。 */
    private String text(Map<String, Object> values, String key) {
        Object value = values.get(key);
        return value == null ? "" : String.valueOf(value);
    }

    /** 处理 optionalText 对应的业务逻辑。 */
    private String optionalText(Map<String, Object> values, String key, String fallback) {
        String value = text(values, key);
        return value.isBlank() ? fallback : value;
    }

    /** 处理 escape 对应的业务逻辑。 */
    private String escape(String value) {
        return value.replace("\\", "\\\\").replace("\"", "\\\"");
    }
}
