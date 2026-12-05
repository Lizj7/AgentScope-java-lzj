package com.hzbank.risk.newsagent.handler.translate;

import cn.hutool.core.util.StrUtil;
import com.hzbank.risk.newsagent.aop.annotation.TranslateMarkerForEnum;
import com.hzbank.risk.newsagent.config.TranslationProperties;
import com.hzbank.risk.newsagent.dto.common.TranslateArgsDTO;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;

import java.lang.annotation.Annotation;
import java.lang.reflect.Method;
import java.util.Objects;

/**
 * 枚举翻译
 *
 * @author yf014
 */
@Slf4j
@Component
@RequiredArgsConstructor(onConstructor = @__(@Autowired))
public class EnumTranslateHandler implements BaseFieldTranslateHandler {

    private final TranslationProperties translationProperties;

    @Override
    public Class<? extends Annotation> getFieldTranslateMarker() {
        return TranslateMarkerForEnum.class;
    }

    @Override
    public String fieldTranslate(TranslateArgsDTO translateArgsDto) throws Exception {
        TranslateMarkerForEnum translateMarkerForEnum = (TranslateMarkerForEnum) translateArgsDto.getAnnotation();
        Class<?> enumClazz = translateMarkerForEnum.enumClazz();
        if (TranslateMarkerForEnum.class.equals(enumClazz)) {
            log.info("选取枚举值翻译策略未指定枚举类");
            return null;
        }
        String enumFieldName = translateArgsDto.getSourceFieldName();
        String enumFieldAlias = translateMarkerForEnum.enumFieldAlias();
        if (StrUtil.isNotBlank(enumFieldAlias)) {
            if (translationProperties.isEnableDebug()) {
                log.info("正在翻译：{} 字段，且存在别名：{} ", enumFieldName, enumFieldAlias);
            }
            enumFieldName = enumFieldAlias;
        } else {
            if (translationProperties.isEnableDebug()) {
                log.info("正在翻译：{} 字段", enumFieldName);
            }
        }
        String enumFieldNameUpperFirst = StrUtil.upperFirst(enumFieldName);
        String declaredMethod = "getBy".concat(enumFieldNameUpperFirst);
        Object sourceFieldValue = translateArgsDto.getSourceFieldValue();
        Method getEnum;
        try {
            // 默认获取 .getByXXX(String xxx) 方法
            getEnum = enumClazz.getDeclaredMethod(declaredMethod, String.class);
        } catch (NoSuchMethodException e) {
            // 默认获取方法如果抛异常 NoSuchMethodException，则获取 .getByXXX(Integer xxx) 方法
            getEnum = enumClazz.getDeclaredMethod(declaredMethod, Integer.class);
            sourceFieldValue = Integer.parseInt(translateArgsDto.getSourceFieldValue());
        }
        Object enumObject = getEnum.invoke(translateArgsDto.getObject(), sourceFieldValue);
        if (Objects.isNull(enumObject)) {
            return null;
        }
        Method getEnumCn = enumClazz.getDeclaredMethod("get".concat(enumFieldNameUpperFirst)
                .concat(translationProperties.getLabelForAutoTrimSuffix()));
        Object result = getEnumCn.invoke(enumObject);
        return Objects.isNull(result) ? null : result.toString();
    }

}
