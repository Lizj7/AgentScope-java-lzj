package com.hzbank.risk.newsagent.handler.translate;

import com.hzbank.risk.newsagent.aop.annotation.TranslateMarkerForOper;
import com.hzbank.risk.newsagent.dto.common.TranslateArgsDTO;
import com.hzbank.risk.newsagent.service.common.persistent.OperService;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;

import java.lang.annotation.Annotation;

/**
 * 操作员编号翻译
 *
 * @author yf014
 */
@Component
@RequiredArgsConstructor(onConstructor = @__(@Autowired))
public class OperTranslateHandler implements BaseFieldTranslateHandler {

    private final OperService operService;

    @Override
    public Class<? extends Annotation> getFieldTranslateMarker() {
        return TranslateMarkerForOper.class;
    }

    @Override
    public String fieldTranslate(TranslateArgsDTO translateArgsDto) {
        return operService.findOperNameByOperNo(translateArgsDto.getSourceFieldValue());
    }

}
