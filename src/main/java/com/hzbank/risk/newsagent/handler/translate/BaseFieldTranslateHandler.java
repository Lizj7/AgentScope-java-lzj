package com.hzbank.risk.newsagent.handler.translate;

import com.hzbank.risk.newsagent.dto.common.TranslateArgsDTO;

import java.lang.annotation.Annotation;

/**
 * 字段翻译接口
 *
 * @author yf014
 */
public interface BaseFieldTranslateHandler {

    /**
     * 返回翻译字段所加的翻译注解
     *
     * @return 返回
     */
    Class<? extends Annotation> getFieldTranslateMarker();

    /**
     * 字段翻译
     *
     * @param translateArgsDto 翻译中间传参对象
     * @return 返回
     * @throws Exception 异常
     */
    String fieldTranslate(TranslateArgsDTO translateArgsDto) throws Exception;

}
