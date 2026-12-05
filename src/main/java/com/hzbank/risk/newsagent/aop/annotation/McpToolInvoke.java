package com.hzbank.risk.newsagent.aop.annotation;

import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/**
 * 标记该接口为智能体 MCP tool 数据端点，由 McpToolInvokeAspect 拦截并落库留痕记录。
 *
 * <p>显式声明留痕范围：新增 MCP 数据端点需主动标注本注解才纳入留痕。
 */
@Target(ElementType.METHOD)
@Retention(RetentionPolicy.RUNTIME)
public @interface McpToolInvoke {}
