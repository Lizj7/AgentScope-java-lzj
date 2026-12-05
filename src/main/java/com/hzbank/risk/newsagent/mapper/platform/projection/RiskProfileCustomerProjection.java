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
}
