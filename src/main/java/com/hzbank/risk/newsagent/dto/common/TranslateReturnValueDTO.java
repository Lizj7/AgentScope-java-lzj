package com.hzbank.risk.newsagent.dto.common;

import com.hzbank.risk.newsagent.enums.common.TranslateFailedStrategyEnum;
import com.hzbank.risk.newsagent.enums.common.TranslatePolicyEnum;
import lombok.Builder;
import lombok.Data;

/**
 * @author yf014
 */
@Data
@Builder
public class TranslateReturnValueDTO {

    /**
     * 指定翻译后的属性字段名
     */
    private String[] includeFields;

    /**
     * 指定不需要的翻译后的属性字段名
     */
    private String[] excludeFields;

    /**
     * 指定翻译策略，默认无视已有值，按照注解翻译覆盖
     */
    private TranslatePolicyEnum policy;

    /**
     * 指定翻译失败策略，默认失败直接跳过
     */
    private TranslateFailedStrategyEnum failedStrategy;

}
