package com.hzbank.risk.newsagent.common.platform.exception;

/**
 * Safe data-boundary failure: messages must not include upstream payloads, addresses, or
 * credentials.
 */
public final class DataQueryUnavailableException extends IllegalStateException {

    /** 创建业务对象并返回处理结果。 */
    public DataQueryUnavailableException(String safeMessage) {
        super(safeMessage);
    }
}
