package com.hzbank.risk.newsagent.enums.common;

/**
 * 翻译失败策略
 *
 * @author 小李白
 * @since 2022-08-31
 */
@SuppressWarnings("unused")
public enum TranslateFailedStrategyEnum {

    /**
     * 翻译失败后什么都不做
     */
    NO_REACT,
    /**
     * 翻译失败后用源字段填充目标字段
     */
    COPY_SOURCE,
    ;

    public static boolean isNoReact(TranslateFailedStrategyEnum translateFailedStrategy) {
        return NO_REACT.equals(translateFailedStrategy);
    }

    public static boolean isCopySource(TranslateFailedStrategyEnum translateFailedStrategy) {
        return COPY_SOURCE.equals(translateFailedStrategy);
    }
}
