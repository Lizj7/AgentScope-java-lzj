package com.hzbank.risk.newsagent.handler.translate;

import cn.hutool.core.util.StrUtil;
import com.hzbank.risk.newsagent.aop.annotation.TranslateMarkerForNumber;
import com.hzbank.risk.newsagent.dto.common.TranslateArgsDTO;
import org.springframework.stereotype.Component;

import java.lang.annotation.Annotation;
import java.math.BigDecimal;
import java.text.DecimalFormat;

/**
 * 数字翻译
 *
 * @author yf014
 */
@Component
public class NumberTranslateHandler implements BaseFieldTranslateHandler {

    @Override
    public Class<? extends Annotation> getFieldTranslateMarker() {
        return TranslateMarkerForNumber.class;
    }

    @Override
    public String fieldTranslate(TranslateArgsDTO translateArgsDto) {
        TranslateMarkerForNumber translateMarkerForNumber = (TranslateMarkerForNumber) translateArgsDto.getAnnotation();
        String numberPattern = translateMarkerForNumber.numberPattern();
        String numberUnit = translateMarkerForNumber.numberUnit();
        BigDecimal bigDecimal = new BigDecimal(translateArgsDto.getSourceFieldValue());
        if (StrUtil.isBlank(numberPattern)) {
            return bigDecimal.stripTrailingZeros().toPlainString().concat(numberUnit);
        } else {
            DecimalFormat decimalFormat = new DecimalFormat(numberPattern);
            return decimalFormat.format(bigDecimal).concat(numberUnit);
        }
    }

}
