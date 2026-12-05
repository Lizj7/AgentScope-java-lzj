package com.hzbank.risk.newsagent.factory;

import cn.hutool.core.map.MapUtil;
import com.hzbank.risk.newsagent.handler.translate.BaseFieldTranslateHandler;
import lombok.extern.slf4j.Slf4j;

import java.lang.annotation.Annotation;
import java.util.Map;
import java.util.Objects;

/**
 * @author yf014
 */
@Slf4j
public class FieldTranslateHandlerFactory {

    private static final Map<Class<? extends Annotation>, BaseFieldTranslateHandler> MAP = MapUtil.newHashMap();

    public static BaseFieldTranslateHandler getFieldTranslateHandler(Class<? extends Annotation> annotation) {
        return MAP.get(annotation);
    }

    public static void register(Class<? extends Annotation> annotation, BaseFieldTranslateHandler baseFieldTranslateHandler) {
        if (Objects.isNull(annotation)) {
            log.error("翻译注解为空，无法注册！");
        }
        if (Objects.isNull(baseFieldTranslateHandler)) {
            log.error("翻译注解annotation：[{}]的翻译注解处理器为空，无法注册！", annotation);
        }
        if (Objects.isNull(MAP.get(annotation))) {
            MAP.put(annotation, baseFieldTranslateHandler);
        } else {
            log.error("翻译注解annotation：[{}]的翻译注解处理器已存在，跳过注册！", annotation);
        }
    }

}
