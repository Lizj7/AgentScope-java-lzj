package com.hzbank.risk.newsagent.handler.field;

import org.springframework.stereotype.Component;

import java.lang.reflect.Field;
import java.util.Objects;

/**
 * 基础短整型类型源字段适配器实现
 *
 * @author yf014
 */
@Component
public class BasicShortHandler implements BaseFieldTypeHandler {

    @Override
    public Class<?> getFieldType() {
        return short.class;
    }

    @Override
    public String dealFieldValueByFieldType(Object object, Field field) throws Exception {
        if (Objects.isNull(object) || Objects.isNull(field) || !short.class.equals(field.getType())) {
            return null;
        }
        return Short.valueOf(field.getShort(object)).toString();
    }

}
