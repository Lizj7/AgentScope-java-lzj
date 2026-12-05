package com.hzbank.risk.newsagent.workflow.platform;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** WorkflowState 类型，封装当前模块的数据与行为。 */
public class WorkflowState {

    private String currentStage;

    private List<String> visitedStages = new ArrayList<>();

    private int stageStartedAtContextIndex;

    private List<String> completedInteractions = new ArrayList<>();

    private List<String> completedStageOutputs = new ArrayList<>();

    private List<Map<String, Object>> violations = new ArrayList<>();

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
