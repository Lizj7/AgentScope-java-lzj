package com.hzbank.risk.newsagent.handler.field;

import java.lang.reflect.Field;

/**
 * 源字段适配器接口
 *
 * @author yf014
 */
public interface BaseFieldTypeHandler {

    /**
     * 返回源字段适配器处理的字段类型
     *
     * @return 返回
     */
    Class<?> getFieldType();

    /**
     * 根据字段类型处理字段值
     *
     * @param object 字段所在的对象
     * @param field  字段
     * @return 返回
     * @throws Exception 异常
     */
    String dealFieldValueByFieldType(Object object, Field field) throws Exception;

}
