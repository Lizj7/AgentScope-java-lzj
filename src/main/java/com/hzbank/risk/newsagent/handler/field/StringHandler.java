package com.hzbank.risk.newsagent.handler.field;

import org.springframework.stereotype.Component;

import java.lang.reflect.Field;
import java.util.Objects;

/**
 * String 类型源字段适配器
 *
 * @author yf014
 */
@Component
public class StringHandler implements BaseFieldTypeHandler {

    @Override
    public Class<?> getFieldType() {
        return String.class;
    }

    @Override
    public String dealFieldValueByFieldType(Object object, Field field) throws Exception {
        if (Objects.isNull(object) || Objects.isNull(field) || !String.class.equals(field.getType())) {
            return null;
        }
        Object fieldValue = field.get(object);
        return Objects.isNull(fieldValue) ? null : fieldValue.toString();
    }

}
