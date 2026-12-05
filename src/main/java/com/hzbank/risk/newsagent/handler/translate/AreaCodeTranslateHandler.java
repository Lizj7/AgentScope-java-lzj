package com.hzbank.risk.newsagent.handler.translate;

import com.hzbank.risk.newsagent.aop.annotation.TranslateMarkerForNodeArea;
import com.hzbank.risk.newsagent.dto.common.TranslateArgsDTO;
import com.hzbank.risk.newsagent.service.common.persistent.NodeAreaService;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;

import java.lang.annotation.Annotation;

/**
 * 网点名称翻译
 *
 * @author caolei
 * @date 2023-03-13 11:09
 */
@Component
@RequiredArgsConstructor(onConstructor = @__(@Autowired))
public class AreaCodeTranslateHandler implements BaseFieldTranslateHandler {

    private final NodeAreaService nodeAreaService;

    @Override
    public Class<? extends Annotation> getFieldTranslateMarker() {
        return TranslateMarkerForNodeArea.class;
    }

    @Override
    public String fieldTranslate(TranslateArgsDTO translateArgsDto) {
        return nodeAreaService.findAreaNameByCode(translateArgsDto.getSourceFieldValue());
    }

}
