package com.hzbank.risk.newsagent.domain.platform;

/** CutoverMode 类型，封装当前模块的数据与行为。 */

public enum CutoverMode {
    DRAIN(false),
    SHADOW(false),
    CANARY(true),
    FULL(true),
    ROLLBACK(false);

    private final boolean acceptsNewJavaSessions;

    /** 创建业务对象并返回处理结果。 */
    CutoverMode(boolean acceptsNewJavaSessions) {
        this.acceptsNewJavaSessions = acceptsNewJavaSessions;
    }

    /** 处理 acceptsNewJavaSessions 对应的业务逻辑。 */
    public boolean acceptsNewJavaSessions() {
        return acceptsNewJavaSessions;
    }
}
