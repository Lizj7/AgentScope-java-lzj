package com.hzbank.risk.newsagent.aop.annotation;

import com.hzbank.risk.newsagent.constant.CommonConstant;

import java.lang.annotation.*;

/**
 * 翻译标记字段元注解
 *
 * @author 小李白
 */
@Documented
@Retention(RetentionPolicy.RUNTIME)
@Target({ElementType.FIELD, ElementType.ANNOTATION_TYPE})
public @interface TranslateMarkerMeta {

    /**
     * 指定被翻译源字段
     */
    String labelFor() default CommonConstant.EMPTY;

    /**
     * 是否翻译，默认为 true
     */
    boolean defaultTranslate() default true;

}
