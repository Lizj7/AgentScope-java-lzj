package com.hzbank.risk.newsagent.workflow.platform;

import com.hzbank.risk.newsagent.common.platform.constant.ErrorMessages;

import io.agentscope.core.message.Msg;
import io.agentscope.core.message.ToolResultBlock;
import io.agentscope.core.message.ToolResultState;
import io.agentscope.core.state.AgentState;

import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/** 按绑定的工作流声明校验阶段推进和最终准出。 */
public final class WorkflowGuard {

    private final WorkflowManifestValidator.WorkflowSpec spec;

    private final WorkflowState state;

    /** 恢复旧检查点时从头保留尚未进入首阶段的工具调用。 */
    public WorkflowGuard(WorkflowManifestValidator.WorkflowSpec spec, WorkflowState state) {
        this.spec = spec;
        this.state = state == null ? WorkflowState.initial(spec.initial()) : state;
        String current = this.state.getCurrentStage();
        if (current == null) {
            this.state.setCurrentStage(spec.initial());
            this.state.setStageStartedAtContextIndex(0);
        } else if (!spec.stages().containsKey(current)) {
            throw new IllegalArgumentException(
                    ErrorMessages.PERSISTED_WORKFLOW_STAGE
                            + current
                            + ErrorMessages.IS_NOT_IN_THE_WORKFLOW_SPEC);
        }
        addDistinct(this.state.getVisitedStages(), this.state.getCurrentStage());
    }

    /** 返回当前会话的工作流检查点。 */
    public WorkflowState state() {
        return state;
    }

    /** 登记已完成的人工交互类型。 */
    public void recordHumanInteraction(String interactionType) {
        addDistinct(state.getCompletedInteractions(), interactionType);
    }

    /** 登记已发布产物的阶段。 */
    public void recordStageOutput(String stageCode) {
        addDistinct(state.getCompletedStageOutputs(), stageCode);
    }

    /** 当前阶段声明的合法后继。 */
    public List<String> allowedNext() {
        return spec.stages().get(state.getCurrentStage()).next();
    }

    /** 只读预判结果，供批次预检和实际推进共享。 */
    public record TransitionPreview(
            boolean accepted, String code, String message, List<String> missingTools,
            List<String> missingInteractions, boolean missingStageOutput,
            List<String> allowedNext, String actionRequired) {

        /** 固化预判时的缺项与后继。 */
        public TransitionPreview {
            missingTools = List.copyOf(missingTools);
            missingInteractions = List.copyOf(missingInteractions);
            allowedNext = List.copyOf(allowedNext);
        }

        /** 工具、审计和拦截回执共用的拒绝详情。 */
        public Map<String, Object> details(String current, String target) {
            Map<String, Object> details = new LinkedHashMap<>();
            details.put("code", code);
            details.put("message", message);
            details.put("current_stage", current);
            details.put("requested_stage", target);
            details.put("missing_tools", missingTools);
            details.put("missing_interactions", missingInteractions);
            details.put("missing_stage_output", missingStageOutput);
            details.put("allowed_next", allowedNext);
            details.put("action_required", actionRequired);
            return details;
        }
    }

    /** 只预认同批前置的当前阶段发布，工具和交互始终以真实完成记录为准。 */
    public TransitionPreview previewTransition(String target, AgentState agentState,
            boolean assumeCurrentStageOutputPublished) {
        String current = state.getCurrentStage();
        Missing missing = missingRequirements(agentState);
        boolean output = missing.output() && !assumeCurrentStageOutputPublished;
        String code = null;
        String message = null;
        if (target == null || !spec.stages().containsKey(target)) {
            code = "unknown_stage";
            message = "Unknown workflow stage '" + target + "'";
        } else if (!target.equals(current)) {
            if (!allowedNext().contains(target)) {
                code = "invalid_transition";
                message = "Cannot transition from '" + current + "' to '" + target + "'";
            } else if (!missing.tools().isEmpty() || !missing.interactions().isEmpty() || output) {
                code = "unmet_exit_requirements";
                message = "Stage '" + current + "' has unmet exit requirements";
            }
        }
        String action = "Stay in current_stage. Complete missing tools and interactions. "
                + "If missing_stage_output, call PublishStageResult with stage_code=current_stage. "
                + (isAtTerminalStage() ? "Only then give the final answer."
                        : "Then call UpdateStage only for an allowed_next stage.");
        return new TransitionPreview(code == null, code, message, missing.tools(), missing.interactions(),
                output, allowedNext(), code == null ? "" : action);
    }

    /** 同批多次推进时，在独立状态上预检后续调用，不更改实际检查点。 */
    public WorkflowGuard previewAfterTransition(String target, AgentState agentState, boolean published) {
        WorkflowState projected = WorkflowState.initial(target);
        projected.setCompletedInteractions(state.getCompletedInteractions());
        projected.setCompletedStageOutputs(state.getCompletedStageOutputs());
        if (published) {
            addDistinct(projected.getCompletedStageOutputs(), state.getCurrentStage());
        }
        projected.setStageStartedAtContextIndex(agentState.getContext().size());
        return new WorkflowGuard(spec, projected);
    }

    /** 提交预判结果。重复进入当前阶段不得截断已有证据。 */
    public Map<String, Object> transition(String target, AgentState agentState) {
        String current = state.getCurrentStage();
        TransitionPreview preview = previewTransition(target, agentState, false);
        if (!preview.accepted()) {
            Map<String, Object> violation = preview.details(current, target);
            state.getViolations().add(violation);
            // 终态没有合法后继，误调推进只熔断同批后续调用，避免跨轮锁死。
            if (!isAtTerminalStage()) {
                var previous = pendingGateRejection();
                state.setPendingGateRejection(new WorkflowState.PendingGateRejection(
                        preview.code(), preview.message(), current, target, preview.missingTools(),
                        preview.missingInteractions(), preview.missingStageOutput(),
                        previous == null ? 1 : previous.consecutiveRejections() + 1));
            }
            return Map.of("accepted", false, "error", violation, "current_stage", current,
                    "allowed_next", allowedNext(), "action_required", preview.actionRequired());
        }
        clearPendingGateRejection();
        if (target.equals(current)) {
            return Map.of("accepted", true, "current_stage", current,
                    "allowed_next", allowedNext(), "already_in_stage", true);
        }
        state.setCurrentStage(target);
        addDistinct(state.getVisitedStages(), target);
        // 已在上下文中的成功回执属于上一阶段，不能作为下一阶段的准出证据。
        state.setStageStartedAtContextIndex(agentState == null ? 0 : agentState.getContext().size());
        return Map.of("accepted", true, "current_stage", target, "allowed_next", allowedNext());
    }

    /** 当前待纠正的拒绝，未锁定时为空。 */
    public WorkflowState.PendingGateRejection pendingGateRejection() {
        return state.getPendingGateRejection();
    }

    /** 解除纠正锁定，保留历史拒绝。 */
    public void clearPendingGateRejection() {
        state.setPendingGateRejection(null);
    }

    /** 清除历史终态锁并更新缺项。非终态的非法目标仍需合法推进来纠正。 */
    public void refreshGateRejection(AgentState agentState) {
        var pending = pendingGateRejection();
        if (pending != null && isAtTerminalStage()) {
            clearPendingGateRejection();
            return;
        }
        if (pending == null || !"unmet_exit_requirements".equals(pending.code())) {
            return;
        }
        Missing missing = missingRequirements(agentState);
        if (missing.empty()) {
            clearPendingGateRejection();
        } else {
            state.setPendingGateRejection(new WorkflowState.PendingGateRejection(
                    pending.code(), pending.message(), pending.currentStage(), pending.requestedStage(),
                    missing.tools(), missing.interactions(), missing.output(), pending.consecutiveRejections()));
        }
    }

    /** 仅判断阶段类型，供终态产物别名校验使用。 */
    public boolean isAtTerminalStage() {
        String current = state.getCurrentStage();
        return current != null && spec.stages().get(current).terminal();
    }

    /** 终态也必须满足全部准出要求。 */
    public boolean canFinish(AgentState agentState) {
        return isAtTerminalStage() && missingRequirements(agentState).empty();
    }

    /** 当前阶段缺项的结构化快照。 */
    private record Missing(List<String> tools, List<String> interactions, boolean output) {
        /** 三类证据须同时满足。 */
        boolean empty() {
            return tools.isEmpty() && interactions.isEmpty() && !output;
        }

        /** 转为续跑和失败事件共用的字段。 */
        Map<String, Object> asMap() {
            return Map.of("tools", tools, "human_interactions", interactions, "stage_output", output);
        }
    }

    /** 列出当前阶段尚未满足的准出条件。 */
    public Map<String, Object> unmetCurrentRequirements(AgentState agentState) {
        return missingRequirements(agentState).asMap();
    }

    /** 从检查点和当前阶段的成功回执计算缺项。 */
    private Missing missingRequirements(AgentState agentState) {
        String current = state.getCurrentStage();
        WorkflowManifestValidator.WorkflowExitRequirements requirements =
                spec.stages().get(current).exitRequires();
        Set<String> tools = successfulToolNames(agentState, state.getStageStartedAtContextIndex());
        List<String> missingTools =
                requirements.tools().stream()
                        .filter(tool -> !tools.contains(tool))
                        .sorted()
                        .toList();
        List<String> missingInteractions =
                requirements.humanInteractions().stream()
                        .filter(value -> !state.getCompletedInteractions().contains(value))
                        .sorted()
                        .toList();
        boolean missingOutput =
                requirements.stageOutput() && !state.getCompletedStageOutputs().contains(current);
        return new Missing(missingTools, missingInteractions, missingOutput);
    }

    /** 构造提前结束或终态准出未满足的错误，供续跑和最终失败复用。 */
    public Map<String, Object> completionError(AgentState agentState) {
        boolean terminal = isAtTerminalStage();
        Missing missing = missingRequirements(agentState);
        if (terminal && missing.empty()) {
            return Map.of();
        }
        Map<String, Object> error = new LinkedHashMap<>();
        error.put("code", terminal ? "terminal_stage_requirements_unmet" : "premature_completion");
        error.put("message", terminal ? "Terminal stage has unmet exit requirements"
                : "Agent returned a final answer before reaching a terminal workflow stage");
        error.put("current_stage", state.getCurrentStage());
        error.put("allowed_next", allowedNext());
        error.put("unmet_requirements", missing.asMap());
        if (terminal) {
            error.put("missing_tools", missing.tools());
            error.put("missing_interactions", missing.interactions());
            error.put("missing_stage_output", missing.output());
        }
        return error;
    }

    /** 去除 MCP 服务器前缀，保留工具名本身可能包含的双下划线。 */
    public static String shortToolName(String name) {
        int separator = name.startsWith("mcp__") ? name.indexOf("__", 5) : -1;
        return separator < 0 ? name : name.substring(separator + 2);
    }

    /** 仅统计阶段边界后的成功回执，兼容 MCP 完整名称及短名。 */
    static Set<String> successfulToolNames(AgentState state, int startIndex) {
        Set<String> names = new LinkedHashSet<>();
        if (state == null || state.getContext().isEmpty()) {
            return names;
        }
        int first = Math.min(Math.max(0, startIndex), state.getContext().size());
        for (Msg message : state.getContext().subList(first, state.getContext().size())) {
            for (ToolResultBlock result : message.getContentBlocks(ToolResultBlock.class)) {
                if (result.getState() == ToolResultState.SUCCESS && result.getName() != null) {
                    names.add(result.getName());
                    names.add(shortToolName(result.getName()));
                }
            }
        }
        return names;
    }

    /** 按首次出现顺序去重。 */
    private void addDistinct(List<String> values, String value) {
        if (value != null && !value.isBlank() && !values.contains(value.strip())) {
            values.add(value.strip());
        }
    }
}
