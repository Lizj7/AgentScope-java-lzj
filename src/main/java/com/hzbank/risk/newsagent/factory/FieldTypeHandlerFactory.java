package com.hzbank.risk.newsagent.factory;

import cn.hutool.core.map.MapUtil;
import com.hzbank.risk.newsagent.handler.field.BaseFieldTypeHandler;
import lombok.extern.slf4j.Slf4j;

import java.util.Map;
import java.util.Objects;

/**
 * @author yf014
 */
@Slf4j
public class FieldTypeHandlerFactory {

    private static final Map<Class<?>, BaseFieldTypeHandler> MAP = MapUtil.newHashMap();

    public static BaseFieldTypeHandler getFileTypeHandler(Class<?> clazz) {
        if (Number.class.isAssignableFrom(clazz)) {
            clazz = Number.class;
        }
        return MAP.get(clazz);
    }

    public static void register(Class<?> clazz, BaseFieldTypeHandler baseFieldTypeHandler) {
        if (Objects.isNull(clazz)) {
            log.error("翻译字段class为空，无法注册！");
        }
        if (Objects.isNull(baseFieldTypeHandler)) {
            log.error("翻译字段class：[{}]的翻译字段值处理器为空，无法注册！", clazz);
        }
        if (Objects.isNull(MAP.get(clazz))) {
            MAP.put(clazz, baseFieldTypeHandler);
        } else {
            log.error("翻译字段class：[{}]的翻译字段值处理器已存在，跳过注册！", clazz);
        }
    }

}
