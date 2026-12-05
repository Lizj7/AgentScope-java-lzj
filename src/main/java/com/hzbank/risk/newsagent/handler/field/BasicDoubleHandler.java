package com.hzbank.risk.newsagent.handler.field;

import org.springframework.stereotype.Component;

import java.lang.reflect.Field;
import java.util.Objects;

/**
 * 基础双精度浮点数类型源字段适配器实现
 *
 * @author yf014
 */
@Component
public class BasicDoubleHandler implements BaseFieldTypeHandler {

    @Override
    public Class<?> getFieldType() {
        return double.class;
    }

    @Override
    public String dealFieldValueByFieldType(Object object, Field field) throws Exception {
        if (Objects.isNull(object) || Objects.isNull(field) || !double.class.equals(field.getType())) {
            return null;
        }
        return Double.valueOf(field.getDouble(object)).toString();
    }

}
