package com.hzbank.risk.newsagent.handler.field;

import org.springframework.stereotype.Component;

import java.lang.reflect.Field;
import java.util.Objects;

/**
 * 基础整型类型源字段适配器实现
 *
 * @author yf014
 */
@Component
public class BasicIntegerHandler implements BaseFieldTypeHandler {

    @Override
    public Class<?> getFieldType() {
        return int.class;
    }

    @Override
    public String dealFieldValueByFieldType(Object object, Field field) throws Exception {
        if (Objects.isNull(object) || Objects.isNull(field) || !int.class.equals(field.getType())) {
            return null;
        }
        return Integer.valueOf(field.getInt(object)).toString();
    }

}
