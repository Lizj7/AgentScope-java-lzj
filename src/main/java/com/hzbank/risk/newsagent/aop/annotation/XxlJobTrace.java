package com.hzbank.risk.newsagent.aop.annotation;

import java.lang.annotation.*;

@Target({ElementType.METHOD})
@Retention(RetentionPolicy.RUNTIME)
@Documented
public @interface XxlJobTrace {
    /**
     * 任务名称，用于在 Zipkin/SkyWalking 中显示 Span 名称
     * 如果不填，默认使用方法名
     */
    String value() default "";
}