package com.hzbank.risk.newsagent.handler.field;

import org.springframework.stereotype.Component;

import java.lang.reflect.Field;
import java.util.Objects;

/**
 * 基础单精度浮点数类型源字段适配器实现
 *
 * @author yf014
 */
@Component
public class BasicFloatHandler implements BaseFieldTypeHandler {

    @Override
    public Class<?> getFieldType() {
        return float.class;
    }

    @Override
    public String dealFieldValueByFieldType(Object object, Field field) throws Exception {
        if (Objects.isNull(object) || Objects.isNull(field) || !float.class.equals(field.getType())) {
            return null;
        }
        return Float.valueOf(field.getFloat(object)).toString();
    }

}
