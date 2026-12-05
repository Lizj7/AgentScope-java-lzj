package com.hzbank.risk.newsagent.handler.field;

import org.springframework.stereotype.Component;

import java.lang.reflect.Field;
import java.util.Objects;

/**
 * 布尔类型源字段适配器实现
 *
 * @author yf014
 */
@Component
public class BooleanHandler implements BaseFieldTypeHandler {

    @Override
    public Class<?> getFieldType() {
        return Boolean.class;
    }

    @Override
    public String dealFieldValueByFieldType(Object object, Field field) throws Exception {
        if (Objects.isNull(object) || Objects.isNull(field) || !Boolean.class.equals(field.getType())) {
            return null;
        }
        return Boolean.valueOf(field.getBoolean(object)).toString();
    }

}
