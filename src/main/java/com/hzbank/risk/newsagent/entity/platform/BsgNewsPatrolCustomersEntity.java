package com.hzbank.risk.newsagent.entity.platform;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;

import lombok.Getter;
import lombok.Setter;

/** bsg_news_patrol_customers 表的持久化实体（舆情排查名单-客户信息）。 */
@Getter
@Setter
@TableName(value = "bsg_news_patrol_customers", resultMap = "patrolCustomer")
public class BsgNewsPatrolCustomersEntity {

    /** 记录主键ID，自增。 */
    @TableId(value = "id", type = IdType.AUTO)
    private Long id;

    /** 记录唯一标识UUID（冗余自所属报表，整批共用同一值）。 */
    @TableField("uid")
    private String uid;

    /** 智能体会话ID（冗余自所属报表，整批共用同一值）；MCP 侧透传，可空。 */
    @TableField("session_id")
    private String sessionId;

    /** 所属报表ID，关联 bsg_news_patrol_report.id。 */
    @TableField("report_id")
    private Long reportId;

    /** 客户编号，对应 snapshot.cust_no。 */
    @TableField("customer_code")
    private String customerCode;

    /** 客户名称。 */
    @TableField("customer_name")
    private String customerName;

    /** 客户类型：个人/企业。 */
    @TableField("customer_type")
    private String customerType;

    /** 预警日期(执行当日)。 */
    @TableField("warning_date")
    private java.time.LocalDate warningDate;

    /** 标准化行业集合，使用中文分号；分隔，去重且首尾不带分隔符。 */
    @TableField("industry_agg")
    private String industryAgg;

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

    /** 用信余额展示字符串（固定两位小数），非数据库列，仅查询/导出链路填充。 */
    @TableField(exist = false)
    private String usedAmtStr;

    /** 所属条线。 */
    @TableField("biz_line")
    private String bizLine;

    /** 担保方式。 */
    @TableField("guar_mode")
    private String guarMode;

    /** 传导类型。 */
    @TableField("conduction_type")
    private String conductionType;

    /** 客户与涉险主体的关联关系。 */
    @TableField("relation_desc")
    private String relationDesc;

    /** 该客户对应的完整风险传导链。 */
    @TableField("conduction_path")
    private String conductionPath;

    /** 来源数据批次号，用于加工核验和追溯。 */
    @TableField("source_batch_no")
    private String sourceBatchNo;

    /** 记录创建时间，UTC。 */
    @TableField("created_time")
    private java.time.LocalDateTime createdTime;

    /** 记录更新时间，UTC。 */
    @TableField("updated_time")
    private java.time.LocalDateTime updatedTime;
}
