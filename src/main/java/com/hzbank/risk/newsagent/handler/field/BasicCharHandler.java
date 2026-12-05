package com.hzbank.risk.newsagent.handler.field;

import org.springframework.stereotype.Component;

import java.lang.reflect.Field;
import java.util.Objects;

/**
 * char 类型源字段适配器实现
 *
 * @author yf014
 */
@Component
public class BasicCharHandler implements BaseFieldTypeHandler {

    @Override
    public Class<?> getFieldType() {
        return char.class;
    }

    @Override
    public String dealFieldValueByFieldType(Object object, Field field) throws Exception {
        if (Objects.isNull(object) || Objects.isNull(field) || !char.class.equals(field.getType())) {
            return null;
        }
        return String.valueOf(field.getChar(object));
    }

}
