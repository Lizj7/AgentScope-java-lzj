package com.hzbank.risk.newsagent.handler.translate;

import com.hzbank.risk.newsagent.aop.annotation.TranslateMarkerForNode;
import com.hzbank.risk.newsagent.dto.common.TranslateArgsDTO;
import com.hzbank.risk.newsagent.service.common.persistent.NodeService;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;

import java.lang.annotation.Annotation;

/**
 * 机构号翻译
 *
 * @author yf014
 */
@Component
@RequiredArgsConstructor(onConstructor = @__(@Autowired))
public class NodeTranslateHandler implements BaseFieldTranslateHandler {

    private final NodeService nodeService;

    @Override
    public Class<? extends Annotation> getFieldTranslateMarker() {
        return TranslateMarkerForNode.class;
    }

    @Override
    public String fieldTranslate(TranslateArgsDTO translateArgsDto) {
        return nodeService.findNodeNameByNodeNo(translateArgsDto.getSourceFieldValue());
    }

}
