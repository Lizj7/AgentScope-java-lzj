package com.hzbank.risk.newsagent.handler.field;

import org.springframework.stereotype.Component;

import java.lang.reflect.Field;
import java.util.Objects;

/**
 * 基础字节类型源字段适配器实现
 *
 * @author yf014
 */
@Component
public class BasicByteHandler implements BaseFieldTypeHandler {

    @Override
    public Class<?> getFieldType() {
        return byte.class;
    }

    @Override
    public String dealFieldValueByFieldType(Object object, Field field) throws Exception {
        if (Objects.isNull(object) || Objects.isNull(field) || !byte.class.equals(field.getType())) {
            return null;
        }
        return Byte.valueOf(field.getByte(object)).toString();
    }

}
