package com.hzbank.risk.newsagent.entity.platform;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;

import lombok.Getter;
import lombok.Setter;

/** bsg_news_cust_updown_relation 表的持久化实体（客户上下游关系）。 */
@Getter
@Setter
@TableName("bsg_news_cust_updown_relation")
public class BsgNewsCustUpdownRelationEntity {

    /** 自增主键。 */
    @TableId(value = "id", type = IdType.AUTO)
    private Long id;

    /** 客户名称。 */
    @TableField("cust_name")
    private String custName;

    /** 客户编号（行内客户号）。 */
    @TableField("cust_no")
    private String custNo;

    /** 客户类型：1 个人，2 企业。 */
    @TableField("cust_type")
    private Integer custType;

    /** 关联公司名称（上游供应商或下游客户的公司名）。 */
    @TableField("related_company_name")
    private String relatedCompanyName;

    /** 关联公司客户号。 */
    @TableField("related_company_cust_no")
    private String relatedCompanyCustNo;

    /** 上下游类型：0 上游供应商，1 下游客户。 */
    @TableField("relation_type")
    private Integer relationType;

    /** 占比类型：0 供应占比，1 销售占比。 */
    @TableField("ratio_type")
    private Integer ratioType;

    /** 占比值（百分比，如 25.50 表示 25.5%）。 */
    @TableField("ratio_value")
    private java.math.BigDecimal ratioValue;

    /** 记录创建时间。 */
    @TableField("create_time")
    private java.time.LocalDateTime createTime;

    /** 记录更新时间。 */
    @TableField("update_time")
    private java.time.LocalDateTime updateTime;
}
