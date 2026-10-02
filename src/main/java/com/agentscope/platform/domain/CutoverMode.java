package com.agentscope.platform.domain;

public enum CutoverMode {
    DRAIN(false),
    SHADOW(false),
    CANARY(true),
    FULL(true),
    ROLLBACK(false);

    private final boolean acceptsNewJavaSessions;

    CutoverMode(boolean acceptsNewJavaSessions) {
        this.acceptsNewJavaSessions = acceptsNewJavaSessions;
    }

    public boolean acceptsNewJavaSessions() {
        return acceptsNewJavaSessions;
    }
}
