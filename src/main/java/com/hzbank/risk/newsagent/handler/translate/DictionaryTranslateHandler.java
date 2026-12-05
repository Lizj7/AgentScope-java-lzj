package com.hzbank.risk.newsagent.handler.translate;

import cn.hutool.core.map.MapUtil;
import com.hzbank.risk.newsagent.aop.annotation.TranslateMarkerForDictionary;
import com.hzbank.risk.newsagent.dto.common.TranslateArgsDTO;
import com.hzbank.risk.newsagent.dto.common.TranslateCacheDTO;
import com.hzbank.risk.newsagent.service.common.persistent.SortService;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;

import java.lang.annotation.Annotation;
import java.util.Map;

/**
 * 字典表翻译
 *
 * @author yf014
 */
@Component
@RequiredArgsConstructor(onConstructor = @__(@Autowired))
public class DictionaryTranslateHandler implements BaseFieldTranslateHandler {

    private final SortService sortService;

    @Override
    public Class<? extends Annotation> getFieldTranslateMarker() {
        return TranslateMarkerForDictionary.class;
    }

    @Override
    public String fieldTranslate(TranslateArgsDTO translateArgsDto) {
        TranslateMarkerForDictionary translateMarkerForDictionary = (TranslateMarkerForDictionary) translateArgsDto.getAnnotation();
        // translateCacheDto 以及 multipleMapValue 必不为空
        TranslateCacheDTO translateCacheDto = translateArgsDto.getTranslateCacheDto();
        Map<String, Map<String, String>> multipleMapValue = translateCacheDto.getMultipleMapValue();
        String topSort = translateMarkerForDictionary.topSort();
        if (MapUtil.isEmpty(multipleMapValue.get(topSort))) {
            multipleMapValue.put(topSort, sortService.getSelectMap(topSort));
        }
        return multipleMapValue.get(topSort).get(translateArgsDto.getSourceFieldValue());
    }

}
