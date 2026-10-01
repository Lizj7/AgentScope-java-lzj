package com.agentscope.platform.workflow;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

public class WorkflowState {

    private String currentStage;

    private List<String> visitedStages = new ArrayList<>();

    private int stageStartedAtContextIndex;

    private List<String> completedInteractions = new ArrayList<>();

    private List<String> completedStageOutputs = new ArrayList<>();

    private List<Map<String, Object>> violations = new ArrayList<>();

    public String getCurrentStage() {
        return currentStage;
    }

    public void setCurrentStage(String currentStage) {
        this.currentStage = currentStage;
    }

    public List<String> getVisitedStages() {
        return visitedStages;
    }

    public void setVisitedStages(List<String> visitedStages) {
        this.visitedStages = new ArrayList<>(visitedStages == null ? List.of() : visitedStages);
    }

    public int getStageStartedAtContextIndex() {
        return stageStartedAtContextIndex;
    }

    public void setStageStartedAtContextIndex(int stageStartedAtContextIndex) {
        this.stageStartedAtContextIndex = stageStartedAtContextIndex;
    }

    public List<String> getCompletedInteractions() {
        return completedInteractions;
    }

    public void setCompletedInteractions(List<String> completedInteractions) {
        this.completedInteractions = new ArrayList<>(
                completedInteractions == null ? List.of() : completedInteractions);
    }

    public List<String> getCompletedStageOutputs() {
        return completedStageOutputs;
    }

    public void setCompletedStageOutputs(List<String> completedStageOutputs) {
        this.completedStageOutputs = new ArrayList<>(
                completedStageOutputs == null ? List.of() : completedStageOutputs);
    }

    public List<Map<String, Object>> getViolations() {
        return violations;
    }

    public void setViolations(List<Map<String, Object>> violations) {
        this.violations = new ArrayList<>();
        if (violations != null) {
            violations.forEach(value -> this.violations.add(new LinkedHashMap<>(value)));
        }
    }
}
