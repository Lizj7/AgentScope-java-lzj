package com.agentscope.platform.workflow;

import java.util.List;
import java.util.Map;

public class WorkflowDefinitionException extends RuntimeException {

    private final List<Map<String, String>> errors;

    public WorkflowDefinitionException(List<Map<String, String>> errors) {
        super(errors.isEmpty() ? "Invalid workflow" : errors.get(0).get("message"));
        this.errors = List.copyOf(errors);
    }

    public List<Map<String, String>> getErrors() {
        return errors;
    }
}
