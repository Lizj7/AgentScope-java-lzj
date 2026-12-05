package com.hzbank.risk.newsagent.enums.common;

import java.util.stream.Stream;

/**
 * 模板要素类型
 *
 * @author yf014
 */
@SuppressWarnings("unused")
public enum TemplateFactTypeEnum {

    /**
     * 日期类型
     */
    FACTOR_TYPE_DATE(1, "日期类型"),
    /**
     * 固定字符串
     */
    FACTOR_TYPE_FIXED_STRING(2, "固定字符串"),
    /**
     * 自定义字符串
     */
    FACTOR_TYPE_CUSTOM_STRING(3, "自定义字符串"),
    /**
     * 序列号
     */
    FACTOR_TYPE_SERIAL(4, "序列号"),
    ;

    private Integer factType;

    private String factTypeCn;

    TemplateFactTypeEnum(Integer factType, String factTypeCn) {
        this.factType = factType;
        this.factTypeCn = factTypeCn;
    }

    public Integer getFactType() {
        return factType;
    }

    public String getFactTypeCn() {
        return factTypeCn;
    }

    public static TemplateFactTypeEnum getByFactType(Integer factType) {
        return Stream.of(TemplateFactTypeEnum.values())
                .filter(templateFactTypeEnum -> templateFactTypeEnum.factType.equals(factType))
                .findAny().orElse(null);
    }
}
