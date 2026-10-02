package com.agentscope.platform.persistence;

public class StaleRuntimeExecutionException extends IllegalStateException {

    public StaleRuntimeExecutionException(String message) {
        super(message);
    }
}
