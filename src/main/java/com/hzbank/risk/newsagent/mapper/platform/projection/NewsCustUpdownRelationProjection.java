package com.hzbank.risk.newsagent.mapper.platform.projection;

import lombok.Getter;
import lombok.Setter;

/** 客户上下游关系按客户号批量查询的完整记录投影（含全部业务列）。 */
@Getter
@Setter
public class NewsCustUpdownRelationProjection {

    /** 自增主键。 */
    private Long id;

    /** 客户名称。 */
    private String custName;

    /** 客户编号（行内客户号）。 */
    private String custNo;

    /** 客户类型：1 个人，2 企业。 */
    private Integer custType;

    /** 关联公司名称。 */
    private String relatedCompanyName;

    /** 关联公司客户号。 */
    private String relatedCompanyCustNo;

    /** 上下游类型：0 上游供应商，1 下游客户。 */
    private Integer relationType;

    /** 占比类型：0 供应占比，1 销售占比。 */
    private Integer ratioType;

    /** 占比值（百分比，如 25.50 表示 25.5%）。 */
    private java.math.BigDecimal ratioValue;

    /** 记录创建时间。 */
    private java.time.LocalDateTime createTime;

    /** 记录更新时间。 */
    private java.time.LocalDateTime updateTime;
}
