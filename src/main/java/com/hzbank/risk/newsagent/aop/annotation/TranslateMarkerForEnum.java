package com.hzbank.risk.newsagent.aop.annotation;

import com.hzbank.risk.newsagent.constant.CommonConstant;
import org.springframework.core.annotation.AliasFor;

import java.lang.annotation.*;

/**
 * 枚举翻译
 * 注解加在翻译后字段上生效
 *
 * @author yf014
 */
@SuppressWarnings("unused")
@Documented
@TranslateMarkerMeta
@Target(ElementType.FIELD)
@Retention(RetentionPolicy.RUNTIME)
public @interface TranslateMarkerForEnum {

    /**
     * 指定被翻译源字段 不填且目标翻译字段以 Cn 结尾默认找去掉 Cn 的源字段 如果不以 Cn 结尾视为无效代理
     * e.g. statMapCn 不填 labelFor 会找 statMap 字段
     *
     * @return 返回
     */
    @AliasFor(annotation = TranslateMarkerMeta.class)
    String labelFor() default CommonConstant.EMPTY;

    /**
     * 是否翻译，默认为 true
     */
    @AliasFor(annotation = TranslateMarkerMeta.class)
    boolean defaultTranslate() default true;

    /**
     * 指定寻找枚举类的 class
     *
     * @return 返回
     */
    Class<?> enumClazz();

    /**
     * 枚举类中字段名，不填则用源字段名去枚举类中反射对应的 getByXxx 和 getByXxxCn 方法
     *
     * @return 返回
     */
    String enumFieldAlias() default CommonConstant.EMPTY;

}
