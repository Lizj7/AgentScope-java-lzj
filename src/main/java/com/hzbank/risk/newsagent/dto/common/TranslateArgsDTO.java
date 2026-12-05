package com.hzbank.risk.newsagent.dto.common;

import lombok.Builder;
import lombok.Data;

import java.lang.annotation.Annotation;
import java.lang.reflect.Field;

/**
 * 翻译中间传参对象
 *
 * @author yf014
 */
@Data
@Builder
public class TranslateArgsDTO {

    /**
     * 翻译字段
     */
    private Field field;

    /**
     * 翻译字段所在的对象
     */
    private Object object;

    /**
     * 翻译字段上对应的翻译注解
     */
    private Annotation annotation;

    /**
     * 翻译源字段属性名
     */
    private String sourceFieldName;

    /**
     * 翻译源字段值
     */
    private String sourceFieldValue;

    /**
     * 翻译值缓存
     */
    private TranslateCacheDTO translateCacheDto;

}
