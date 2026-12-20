package com.hzbank.risk.newsagent.runtime;

import com.hzbank.risk.newsagent.util.LogSupport;

import com.hzbank.risk.newsagent.common.platform.constant.RecordStatus;
import com.hzbank.risk.newsagent.runtime.StageArtifactResolver.ResolvedArtifact;
import com.hzbank.risk.newsagent.runtime.StageArtifactResolver.StageArtifactException;
import com.hzbank.risk.newsagent.workflow.platform.WorkflowGuard;
import io.agentscope.core.message.ToolResultBlock;
import io.agentscope.core.message.ToolUseBlock;
import io.agentscope.core.permission.PermissionContextState;
import io.agentscope.core.permission.PermissionDecision;
import io.agentscope.core.state.AgentState;
import io.agentscope.core.tool.ToolBase;
import io.agentscope.core.tool.ToolCallParam;

import reactor.core.publisher.Mono;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** 校验产物所属阶段并持久化当前阶段输出。 */
@lombok.extern.slf4j.Slf4j
public final class PublishStageResultTool extends ToolBase {

    private static final String FILE_REF = "artifact_file_ref";
    private static final Map<String, String> FILE_SCHEMA = Map.of("type", "string", "description",
            "Reuse validated structured JSON from work/<file>.json. Pass its path here and write only a "
                    + "short interpretation in content_markdown without repeating the JSON in data or Markdown.");

    /** 声明阶段产物参数，兼容顶层及 data 内的文件引用。 */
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
                                                        FILE_REF, FILE_SCHEMA,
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
                                                                                FILE_REF, FILE_SCHEMA,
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

    /** 仅终态可使用的报告别名。 */
    private static final String FINAL_REPORT_ALIAS = "final_report";

    /** 统一门禁与发布的取值顺序，顶层非空引用优先。 */
    static String extractArtifactFileRef(Map<String, Object> input) {
        String ref = text(input, FILE_REF);
        if (ref.isBlank() && input.get("data") instanceof Map<?, ?> data && data.get(FILE_REF) != null) {
            ref = data.get(FILE_REF).toString();
        }
        return ref.isBlank() ? "" : ref;
    }

    /** 只有未提供内联结果时才尝试自动关联，无法确定或读取文件时沿用原发布语义。 */
    private ResolvedArtifact autoBind(RuntimeExecutionContext context, AgentState state, Map<String, Object> input) {
        Object data = input.get("data");
        if (context.taskWorkDir() == null || context.sandboxWorkspaceRoot() == null
                || context.officialValidationScriptsBySkill().isEmpty()
                || (data != null && !(data instanceof Map<?, ?> fields && fields.isEmpty()))
                || StageArtifactResolver.containsJson(text(input, "content_markdown"))) {
            return null;
        }
        try {
            return SandboxScriptPolicy.findUniqueValidatedWorkJson(context.sandboxWorkspaceRoot(),
                    context.officialValidationScriptsBySkill(), state,
                    context.workflowGuard().state().getStageStartedAtContextIndex())
                    .map(ref -> StageArtifactResolver.resolveAndRead(context.taskWorkDir(),
                            context.sandboxWorkspaceRoot(), ref, context.objectMapper())).orElse(null);
        } catch (StageArtifactException ignored) {
            // 兜底引用不是模型的显式承诺，文件缺失或内容不合法不能阻断原有发布。
            return null;
        }
    }

    /** 批次预检和实际发布必须使用相同的终态别名规则。 */
    static boolean matchesCurrentStage(WorkflowGuard guard, String requested) {
        return guard.state().getCurrentStage().equals(requested)
                || (FINAL_REPORT_ALIAS.equals(requested) && guard.isAtTerminalStage());
    }

    /** 发布目标错误时告知模型正确阶段，供工具与同批拦截共用。 */
    static Map<String, Object> mismatch(WorkflowGuard guard, String requested, AgentState state) {
        var missing = guard.unmetCurrentRequirements(state);
        return Map.of("code", "stage_output_mismatch",
                "message", "Stage output must match the current workflow stage.",
                "current_stage", guard.state().getCurrentStage(), "requested_stage", requested,
                "missing_tools", missing.get("tools"), "missing_interactions", missing.get("human_interactions"),
                "missing_stage_output", missing.get("stage_output"), "allowed_next", guard.allowedNext(),
                "action_required", "Call PublishStageResult with stage_code equal to current_stage before advancing.");
    }

    /** 【响应式异步工具调用 | 返回 Mono】校验当前阶段并持久化阶段产物与状态快照。 */
    @Override
    public Mono<ToolResultBlock> callAsync(ToolCallParam parameter) {
        RuntimeExecutionContext context =
                parameter.getRuntimeContext().get(RuntimeExecutionContext.class);
        Map<String, Object> input = parameter.getInput();
        String requested = text(input, "stage_code").strip();
        String stageCode = context.workflowGuard().state().getCurrentStage();
        AgentState state = parameter.getRuntimeContext().getAgentState();
        String id = parameter.getToolUseBlock().getId();
        if (!matchesCurrentStage(context.workflowGuard(), requested)) {
            var error = mismatch(context.workflowGuard(), requested, state);
            log.warn("[阶段产物] 阶段产物发布校验失败 code=stage_output_mismatch currentStage={} requestedStage={}",
                    stageCode, LogSupport.summary(requested));
            return Mono.just(context.gateResult(id, getName(), Map.of(
                    "accepted", false, "error", error, "current_stage", stageCode,
                    "action_required", error.get("action_required"))));
        }
        // 显式文件校验必须先于门禁状态变更，拒绝时保留原有的待纠正检查点。
        String ref = extractArtifactFileRef(input);
        ResolvedArtifact artifact;
        try {
            artifact = ref.isEmpty() ? autoBind(context, state, input)
                    : StageArtifactResolver.resolveAndRead(context.taskWorkDir(), context.sandboxWorkspaceRoot(),
                            ref, context.objectMapper());
        } catch (StageArtifactException failure) {
            String action = "请将完整 JSON 写入当前任务 work/，通过正式校验后用正确的 artifact_file_ref 重试。";
            var error = Map.of("code", "invalid_stage_artifact_file", "message", failure.getMessage(),
                    "current_stage", stageCode, "action_required", action);
            log.warn("[阶段产物] 阶段产物文件校验失败 code=invalid_stage_artifact_file currentStage={} ref={} error={}",
                    stageCode, LogSupport.summary(ref), LogSupport.error(failure));
            return Mono.just(context.gateResult(id, getName(), Map.of("accepted", false, "error", error,
                    "current_stage", stageCode, "action_required", action)));
        }
        Map<String, Object> receipt = new LinkedHashMap<>();
        Map<String, Object> persisted = new LinkedHashMap<>(input);
        if (artifact != null) {
            // 不改写 SDK 原始工具调用，历史中仅保留轻量参数和可核验的回执。
            persisted.put("data", StageArtifactResolver.hydrateData(input.get("data"), artifact,
                    context.objectMapper()));
            persisted.put("content_markdown", StageArtifactResolver.hydrateMarkdown(
                    text(input, "content_markdown"), artifact));
            receipt.put(FILE_REF, artifact.relativeRef());
            receipt.put("artifact_sha256", artifact.sha256());
            receipt.put("artifact_bytes", artifact.bytes());
            receipt.put("reused_from_file", true);
            if (ref.isEmpty()) {
                receipt.put("auto_bound_artifact", true);
            }
        }
        WorkflowGuard guard = context.workflowGuard();
        var pending = guard.pendingGateRejection();
        boolean alreadyPublished = guard.state().getCompletedStageOutputs().contains(stageCode);
        String stageResultId = com.hzbank.risk.newsagent.util.IdGenerator.stageResultId();
        receipt.put("accepted", true);
        receipt.put("stage_code", stageCode);
        receipt.put("stage_result_id", stageResultId);
        ToolResultBlock receiptBlock = context.gateResult(id, getName(), receipt);
        try {
            guard.recordStageOutput(stageCode);
            guard.refreshGateRejection(state);
            persistResult(context, state, persisted, stageCode, stageResultId,
                    parameter.getToolUseBlock(), receiptBlock);
        } catch (RuntimeException exception) {
            // 落库失败不能留下准出证据，也不能移除更早已发布的产物。
            if (!alreadyPublished) {
                guard.state().getCompletedStageOutputs().remove(stageCode);
            }
            guard.state().setPendingGateRejection(pending);
            log.error("[阶段产物] 阶段产物落库失败 stage={} stageResultId={}", stageCode, stageResultId, exception);
            throw exception;
        }
        log.info("[阶段产物] 发布成功 stage={} stageResultId={} artifactRef={} bytes={}",
                stageCode, stageResultId,
                artifact == null ? "-" : LogSupport.summary(artifact.relativeRef()),
                artifact == null ? 0 : artifact.bytes());
        return Mono.just(receiptBlock);
    }

    /** 【响应式发布工具回调】产物与已闭合本次回执的门禁检查点同时落库。 */
    private void persistResult(RuntimeExecutionContext context, AgentState state, Map<String, Object> input,
            String stageCode, String stageResultId, ToolUseBlock call, ToolResultBlock receiptBlock) {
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
                        context.encodeStateWithToolResult(state, call, receiptBlock),
                        context.objectMapper().valueToTree(context.workflowGuard().state()));
    }

    /** 【响应式异步权限校验 | 返回 Mono】阶段产物属于平台内部流水记录，默认放行。 */
    @Override
    public Mono<PermissionDecision> checkPermissions(
            Map<String, Object> input, PermissionContextState permissionContext) {
        return Mono.just(PermissionDecision.allow("Stage results are internal journal records."));
    }

    /** 处理 text 对应的业务逻辑。 */
    private static String text(Map<String, Object> values, String key) {
        Object value = values.get(key);
        return value == null ? "" : String.valueOf(value);
    }

    /** 处理 optionalText 对应的业务逻辑。 */
    private String optionalText(Map<String, Object> values, String key, String fallback) {
        String value = text(values, key);
        return value.isBlank() ? fallback : value;
    }
}
