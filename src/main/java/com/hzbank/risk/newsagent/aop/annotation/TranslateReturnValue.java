package com.hzbank.risk.newsagent.aop.annotation;

import com.hzbank.risk.newsagent.enums.common.TranslateFailedStrategyEnum;
import com.hzbank.risk.newsagent.enums.common.TranslatePolicyEnum;

import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/**
 * 业务类翻译切面注解
 *
 * @author 小李白
 * @since 2022-08-31
 */
@Target(ElementType.METHOD)
@Retention(RetentionPolicy.RUNTIME)
public @interface TranslateReturnValue {

    /**
     * 指定翻译后的属性字段名
     *
     * @return 返回
     */
    String[] includeFields() default {};

    /**
     * 指定不需要的翻译后的属性字段名
     *
     * @return 返回
     */
    String[] excludeFields() default {};

    /**
     * 指定翻译策略，默认无视已有值，按照注解翻译覆盖
     *
     * @return 返回
     */
    TranslatePolicyEnum policy() default TranslatePolicyEnum.ALWAYS_RETRANSLATE;

    /**
     * 指定翻译失败策略，默认失败直接跳过
     *
     * @return 返回
     */
    TranslateFailedStrategyEnum failedStrategy() default TranslateFailedStrategyEnum.NO_REACT;

}
