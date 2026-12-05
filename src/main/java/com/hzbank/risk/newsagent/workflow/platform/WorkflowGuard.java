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

/** WorkflowGuard 类型，封装当前模块的数据与行为。 */
public final class WorkflowGuard {

    private final WorkflowManifestValidator.WorkflowSpec spec;

    private final WorkflowState state;

    /** 创建业务对象并返回处理结果。 */
    public WorkflowGuard(WorkflowManifestValidator.WorkflowSpec spec, WorkflowState state) {
        this.spec = spec;
        this.state = state == null ? new WorkflowState() : state;
        String current = this.state.getCurrentStage();
        if (current != null && !spec.stages().containsKey(current)) {
            throw new IllegalArgumentException(
                    ErrorMessages.PERSISTED_WORKFLOW_STAGE
                            + current
                            + ErrorMessages.IS_NOT_IN_THE_WORKFLOW_SPEC);
        }
    }

    /** 处理 state 对应的业务逻辑。 */
    public WorkflowState state() {
        return state;
    }

    /** 处理 recordHumanInteraction 对应的业务逻辑。 */
    public void recordHumanInteraction(String interactionType) {
        addDistinct(state.getCompletedInteractions(), interactionType);
    }

    /** 处理 recordStageOutput 对应的业务逻辑。 */
    public void recordStageOutput(String stageCode) {
        addDistinct(state.getCompletedStageOutputs(), stageCode);
    }

    /** 处理 allowedNext 对应的业务逻辑。 */
    public List<String> allowedNext() {
        if (state.getCurrentStage() == null) {
            return List.of(spec.initial());
        }
        return spec.stages().get(state.getCurrentStage()).next();
    }

    /** 处理 transition 对应的业务逻辑。 */
    public Map<String, Object> transition(String target, AgentState agentState) {
        String current = state.getCurrentStage();
        if (!spec.stages().containsKey(target)) {
            return reject(
                    "unknown_stage", "Unknown workflow stage '" + target + "'", target, Map.of());
        }
        if (current == null && !spec.initial().equals(target)) {
            return reject(
                    "invalid_initial_stage",
                    "Workflow must start at '" + spec.initial() + "'",
                    target,
                    Map.of());
        }
        if (target.equals(current)) {
            return accepted(current);
        }
        if (current != null && !spec.stages().get(current).next().contains(target)) {
            return reject(
                    "invalid_transition",
                    "Cannot transition from '" + current + "' to '" + target + "'",
                    target,
                    Map.of());
        }
        if (current != null) {
            Map<String, Object> unmet = unmetCurrentRequirements(agentState);
            boolean missingOutput = Boolean.TRUE.equals(unmet.get("stage_output"));
            if (!list(unmet, "tools").isEmpty()
                    || !list(unmet, "human_interactions").isEmpty()
                    || missingOutput) {
                return reject(
                        "unmet_exit_requirements",
                        "Stage '" + current + "' has unmet exit requirements",
                        target,
                        Map.of(
                                "missing_tools", list(unmet, "tools"),
                                "missing_interactions", list(unmet, "human_interactions"),
                                "missing_stage_output", missingOutput));
            }
        }
        state.setCurrentStage(target);
        addDistinct(state.getVisitedStages(), target);
        int contextSize = agentState == null ? 0 : agentState.getContext().size();
        // Results already in the context belong to the prior stage and cannot satisfy a new stage's
        // gate.
        state.setStageStartedAtContextIndex(contextSize);
        return accepted(target);
    }

    /** 处理 canFinish 对应的业务逻辑。 */
    public boolean canFinish() {
        String current = state.getCurrentStage();
        return current != null && spec.stages().get(current).terminal();
    }

    /** 处理 unmetCurrentRequirements 对应的业务逻辑。 */
    public Map<String, Object> unmetCurrentRequirements(AgentState agentState) {
        String current = state.getCurrentStage();
        if (current == null) {
            return Map.of(
                    "tools", List.of(), "human_interactions", List.of(), "stage_output", false);
        }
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
        return Map.of(
                "tools", missingTools,
                "human_interactions", missingInteractions,
                "stage_output", missingOutput);
    }

    /** 处理 completionError 对应的业务逻辑。 */
    public Map<String, Object> completionError() {
        if (canFinish()) {
            return Map.of();
        }
        Map<String, Object> error = new LinkedHashMap<>();
        error.put("code", "premature_completion");
        error.put(
                "message",
                "Agent returned a final answer before reaching a terminal workflow stage");
        error.put("current_stage", state.getCurrentStage());
        error.put("allowed_next", allowedNext());
        return error;
    }

    /** 处理 successfulToolNames 对应的业务逻辑。 */
    static Set<String> successfulToolNames(AgentState state, int startIndex) {
        Set<String> names = new LinkedHashSet<>();
        if (state == null || state.getContext().isEmpty()) {
            return names;
        }
        int first = Math.min(Math.max(0, startIndex), state.getContext().size());
        for (Msg message : state.getContext().subList(first, state.getContext().size())) {
            for (ToolResultBlock result : message.getContentBlocks(ToolResultBlock.class)) {
                if (result.getState() == ToolResultState.SUCCESS) {
                    names.add(result.getName());
                    if (result.getName().startsWith("mcp__") && result.getName().contains("__")) {
                        names.add(
                                result.getName().substring(result.getName().lastIndexOf("__") + 2));
                    }
                }
            }
        }
        return names;
    }

    /** 处理 accepted 对应的业务逻辑。 */
    private Map<String, Object> accepted(String stage) {
        return Map.of("accepted", true, "current_stage", stage, "allowed_next", allowedNext());
    }

    /** 处理 reject 对应的业务逻辑。 */
    private Map<String, Object> reject(
            String code, String message, String target, Map<String, Object> details) {
        Map<String, Object> violation = new LinkedHashMap<>();
        violation.put("code", code);
        violation.put("message", message);
        violation.put("current_stage", state.getCurrentStage());
        violation.put("requested_stage", target);
        violation.putAll(details);
        state.getViolations().add(violation);
        Map<String, Object> response = new LinkedHashMap<>();
        response.put("accepted", false);
        response.put("error", violation);
        response.put("current_stage", state.getCurrentStage());
        response.put("allowed_next", allowedNext());
        return response;
    }

    /** 处理 list 对应的业务逻辑。 */
    @SuppressWarnings("unchecked")
    private List<String> list(Map<String, Object> values, String key) {
        return (List<String>) values.get(key);
    }

    /** 处理 addDistinct 对应的业务逻辑。 */
    private void addDistinct(List<String> values, String value) {
        if (value != null && !value.isBlank() && !values.contains(value.strip())) {
            values.add(value.strip());
        }
    }
}
