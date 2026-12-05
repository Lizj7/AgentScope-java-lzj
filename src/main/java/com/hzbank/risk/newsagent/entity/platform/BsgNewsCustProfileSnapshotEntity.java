package com.hzbank.risk.newsagent.entity.platform;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;

import lombok.Getter;
import lombok.Setter;

/** bsg_news_cust_profile_snapshot 表的持久化实体（客户舆情排查宽表：客户范围、行业聚合及敞口日期快照）。 */
@Getter
@Setter
@TableName("bsg_news_cust_profile_snapshot")
public class BsgNewsCustProfileSnapshotEntity {

    /** 自增 ID。 */
    @TableId(value = "id", type = IdType.AUTO)
    private Long id;

    /** 行内客户号，主键。 */
    @TableField("cust_no")
    private String custNo;

    /** 客户名称。 */
    @TableField("cust_name")
    private String custName;

    /** 客户类型：个人、企业。 */
    @TableField("cust_type")
    private String custType;

    /** 标准化行业集合，使用中文分号；分隔，去重且首尾不带分隔符。 */
    @TableField("industry_agg")
    private String industryAgg;

    /** 主营业务。 */
    @TableField("main_business")
    private String mainBusiness;

    /** 企业产品构成。 */
    @TableField("product_composition")
    private String productComposition;

    /** 贸易类型。 */
    @TableField("trade_type")
    private String tradeType;

    /** 所属机构。 */
    @TableField("node_name")
    private String nodeName;

    /** 所属团队。 */
    @TableField("team_name")
    private String teamName;

    /** 业务品种。 */
    @TableField("busi_type")
    private String busiType;

    /** 用信余额。 */
    @TableField("used_amt")
    private java.math.BigDecimal usedAmt;

    /** 所属条线。 */
    @TableField("biz_line")
    private String bizLine;

    /** 担保方式。 */
    @TableField("guar_mode")
    private String guarMode;

    /** 记录创建时间，UTC。 */
    @TableField("created_time")
    private java.time.LocalDateTime createdTime;

    /** 记录更新时间，UTC。 */
    @TableField("updated_time")
    private java.time.LocalDateTime updatedTime;
}
