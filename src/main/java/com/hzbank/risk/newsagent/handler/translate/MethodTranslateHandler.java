package com.hzbank.risk.newsagent.handler.translate;

import cn.hutool.core.util.StrUtil;
import com.hzbank.risk.newsagent.aop.annotation.TranslateMarkerForMethod;
import com.hzbank.risk.newsagent.dto.common.TranslateArgsDTO;
import org.springframework.stereotype.Component;

import java.lang.annotation.Annotation;
import java.lang.reflect.Method;

/**
 * 对象内自定义翻译
 *
 * @author yf014
 */
@Component
public class MethodTranslateHandler implements BaseFieldTranslateHandler {

    @Override
    public Class<? extends Annotation> getFieldTranslateMarker() {
        return TranslateMarkerForMethod.class;
    }

    @Override
    public String fieldTranslate(TranslateArgsDTO translateArgsDto) throws Exception {
        TranslateMarkerForMethod translateMarkerForMethod = (TranslateMarkerForMethod) translateArgsDto.getAnnotation();
        String methodName = translateMarkerForMethod.methodName();
        // translate + sourceFieldName by default e.g. private String translateStatMap(String statMap)
        if (StrUtil.isBlank(methodName)) {
            methodName = "translate".concat(StrUtil.upperFirst(translateArgsDto.getSourceFieldName()));
        }
        Method method = translateArgsDto.getObject().getClass().getDeclaredMethod(methodName, String.class);
        method.setAccessible(true);
        return method.invoke(translateArgsDto.getObject(), translateArgsDto.getSourceFieldValue()).toString();
    }

}
