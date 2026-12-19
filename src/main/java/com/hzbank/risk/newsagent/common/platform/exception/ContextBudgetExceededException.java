package com.hzbank.risk.newsagent.common.platform.exception;

import com.hzbank.risk.newsagent.common.platform.constant.ErrorMessages;

/** 保护内容本身已超出安全输入预算，阻止向网关发出无法安全缩短的请求。 */
public final class ContextBudgetExceededException extends RuntimeException {

    /** 仅暴露数量，不包含消息、工具参数或模型网关配置。 */
    public ContextBudgetExceededException(long estimated, long budget, int reserve) {
        super(ErrorMessages.CONTEXT_BUDGET_EXCEEDED.formatted(estimated, budget, reserve));
    }
}
