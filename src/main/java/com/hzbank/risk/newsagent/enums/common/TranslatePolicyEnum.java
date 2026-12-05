package com.hzbank.risk.newsagent.enums.common;

/**
 * 翻译政策
 *
 * @author 小李白
 * @since 2022-08-31
 */
@SuppressWarnings("unused")
public enum TranslatePolicyEnum {

    /**
     * 无视一切, 重新按照注解指定翻译方式翻译
     */
    ALWAYS_RETRANSLATE,
    /**
     * 如果目标字段非空, 跳过不翻译
     */
    IGNORE_EXIST,
    ;

    public static boolean isAlwaysRetranslate(TranslatePolicyEnum translatePolicy) {
        return ALWAYS_RETRANSLATE.equals(translatePolicy);
    }

    public static boolean isIgnoreExist(TranslatePolicyEnum translatePolicy) {
        return ALWAYS_RETRANSLATE.equals(translatePolicy);
    }
}
