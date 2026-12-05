package com.hzbank.risk.newsagent.mapper.platform.projection;

import lombok.Getter;
import lombok.Setter;

/** 客户舆情快照按客户号查询的敞口查询结果。 */
@Getter
@Setter
public class RiskProfileExposureProjection {

    /** 行内客户号。 */
    private String custNo;

    /** 客户中文名。 */
    private String custName;

//    /** 敞口金额，NULL表示未知，0表示明确为零。 */
//    private java.math.BigDecimal exposureAmount;
//
//    /** 敞口币种，例如CNY、USD。 */
//    private String currency;

    /** 标准化行业集合，使用中文分号；分隔，去重且首尾不带分隔符。 */
    private String industryAgg;

    /** 所属机构。 */
    private String nodeName;

    /** 所属团队。 */
    private String teamName;

    /** 业务品种。 */
    private String busiType;

    /** 用信余额。 */
    private java.math.BigDecimal usedAmt;

    /** 所属条线。 */
    private String bizLine;

    /** 担保方式。 */
    private String guarMode;
}
