package com.hzbank.risk.mcp.common.exception;

public final class DataQueryUnavailableException extends IllegalStateException {

    public DataQueryUnavailableException(String safeMessage) {
        super(safeMessage);
    }
}
