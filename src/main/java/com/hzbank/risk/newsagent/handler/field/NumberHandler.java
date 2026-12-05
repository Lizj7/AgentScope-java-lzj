package com.hzbank.risk.newsagent.handler.field;

import org.springframework.stereotype.Component;

import java.lang.reflect.Field;
import java.util.Objects;

/**
 * 继承 Number 类型源字段适配器实现
 *
 * @author yf014
 */
@Component
public class NumberHandler implements BaseFieldTypeHandler {

    @Override
    public Class<?> getFieldType() {
        return Number.class;
    }

    @Override
    public String dealFieldValueByFieldType(Object object, Field field) throws Exception {
        if (Objects.isNull(object) || Objects.isNull(field) || !Number.class.isAssignableFrom(field.getType())) {
            return null;
        }
        return Objects.isNull(field.get(object)) ? null : field.get(object).toString();
    }

}
