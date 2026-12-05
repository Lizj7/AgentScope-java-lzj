package com.hzbank.risk.newsagent.handler.translate;

import com.hzbank.risk.newsagent.aop.annotation.TranslateMarkerForCust;
import com.hzbank.risk.newsagent.dto.common.TranslateArgsDTO;
import com.hzbank.risk.newsagent.service.common.persistent.CustService;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;

import java.lang.annotation.Annotation;

/**
 * 客户号翻译
 *
 * @author yf014
 */
@Component
@RequiredArgsConstructor(onConstructor = @__(@Autowired))
public class CustTranslateHandler implements BaseFieldTranslateHandler {

    private final CustService custService;

    @Override
    public Class<? extends Annotation> getFieldTranslateMarker() {
        return TranslateMarkerForCust.class;
    }

    @Override
    public String fieldTranslate(TranslateArgsDTO translateArgsDto) {
        return custService.findCustNameByCustNo(translateArgsDto.getSourceFieldValue());
    }

}
