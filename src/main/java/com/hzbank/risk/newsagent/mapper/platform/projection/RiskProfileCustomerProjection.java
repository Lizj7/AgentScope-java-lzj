package com.hzbank.risk.newsagent.mapper.platform.projection;

import lombok.Getter;
import lombok.Setter;

/** 客户舆情快照按行业模糊检索的客户查询结果。 */
@Getter
@Setter
public class RiskProfileCustomerProjection {

    /** 行内客户号。 */
    private String custNo;

    /** 客户名称。 */
    private String custName;

    /** 客户聚合行业描述（industry_agg），用于逐条甄别行业归属。 */
    private String industryAgg;
}
