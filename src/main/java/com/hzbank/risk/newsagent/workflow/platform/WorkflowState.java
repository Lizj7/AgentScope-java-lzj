package com.hzbank.risk.newsagent.workflow.platform;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** 保存会话的阶段、准出证据和待纠正的门禁拒绝。 */
public class WorkflowState {

    private String currentStage;

    private List<String> visitedStages = new ArrayList<>();

    private int stageStartedAtContextIndex;

    private List<String> completedInteractions = new ArrayList<>();

    private List<String> completedStageOutputs = new ArrayList<>();

    private List<Map<String, Object>> violations = new ArrayList<>();

    private PendingGateRejection pendingGateRejection;

    /** 新会话从首条上下文起收集首阶段的准出证据。 */
    public static WorkflowState initial(String initialStage) {
        WorkflowState state = new WorkflowState();
        state.setCurrentStage(initialStage);
        state.getVisitedStages().add(initialStage);
        state.setStageStartedAtContextIndex(0);
        return state;
    }

    /** 旧检查点没有此字段，默认未锁定。 */
    public PendingGateRejection getPendingGateRejection() {
        return pendingGateRejection;
    }

    /** 保存或清除跨轮次纠正状态。 */
    public void setPendingGateRejection(PendingGateRejection pendingGateRejection) {
        this.pendingGateRejection = pendingGateRejection;
    }

    /** 最近一次阶段推进拒绝及仍需补齐的证据。 */
    public record PendingGateRejection(
            String code, String message, String currentStage, String requestedStage,
            List<String> missingTools, List<String> missingInteractions,
            boolean missingStageOutput, int consecutiveRejections) {

        /** 固化缺项列表，兼容检查点中的空集合字段。 */
        public PendingGateRejection {
            missingTools = missingTools == null ? List.of() : List.copyOf(missingTools);
            missingInteractions = missingInteractions == null ? List.of() : List.copyOf(missingInteractions);
        }
    }

    /** 读取当前对象的配置或业务属性。 */
    public String getCurrentStage() {
        return currentStage;
    }

    /** 设置当前对象的配置或业务属性。 */
    public void setCurrentStage(String currentStage) {
        this.currentStage = currentStage;
    }

    /** 读取当前对象的配置或业务属性。 */
    public List<String> getVisitedStages() {
        return visitedStages;
    }

    /** 设置当前对象的配置或业务属性。 */
    public void setVisitedStages(List<String> visitedStages) {
        this.visitedStages = new ArrayList<>(visitedStages == null ? List.of() : visitedStages);
    }

    /** 读取当前对象的配置或业务属性。 */
    public int getStageStartedAtContextIndex() {
        return stageStartedAtContextIndex;
    }

    /** 设置当前对象的配置或业务属性。 */
    public void setStageStartedAtContextIndex(int stageStartedAtContextIndex) {
        this.stageStartedAtContextIndex = stageStartedAtContextIndex;
    }

    /** 读取当前对象的配置或业务属性。 */
    public List<String> getCompletedInteractions() {
        return completedInteractions;
    }

    /** 设置当前对象的配置或业务属性。 */
    public void setCompletedInteractions(List<String> completedInteractions) {
        this.completedInteractions =
                new ArrayList<>(completedInteractions == null ? List.of() : completedInteractions);
    }

    /** 读取当前对象的配置或业务属性。 */
    public List<String> getCompletedStageOutputs() {
        return completedStageOutputs;
    }

    /** 设置当前对象的配置或业务属性。 */
    public void setCompletedStageOutputs(List<String> completedStageOutputs) {
        this.completedStageOutputs =
                new ArrayList<>(completedStageOutputs == null ? List.of() : completedStageOutputs);
    }

    /** 读取当前对象的配置或业务属性。 */
    public List<Map<String, Object>> getViolations() {
        return violations;
    }

    /** 设置当前对象的配置或业务属性。 */
    public void setViolations(List<Map<String, Object>> violations) {
        this.violations = new ArrayList<>();
        if (violations != null) {
            violations.forEach(value -> this.violations.add(new LinkedHashMap<>(value)));
        }
    }
}
