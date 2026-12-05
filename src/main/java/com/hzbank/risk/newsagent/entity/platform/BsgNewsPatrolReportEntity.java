package com.hzbank.risk.newsagent.entity.platform;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;

import lombok.Getter;
import lombok.Setter;

/** bsg_news_patrol_report 表的持久化实体（舆情排查-分析报表）。 */
@Getter
@Setter
@TableName("bsg_news_patrol_report")
public class BsgNewsPatrolReportEntity {

    /** 记录主键ID，自增。 */
    @TableId(value = "id", type = IdType.AUTO)
    private Long id;

    /** 记录唯一标识UUID，落表时由服务端自动生成。 */
    @TableField("uid")
    private String uid;

    /** 产生本报表的智能体会话ID，用于溯源；MCP 侧透传，可空。 */
    @TableField("session_id")
    private String sessionId;

    /** 报告标题，如"恒大暴雷对杭银影响分析报告"。 */
    @TableField("report_title")
    private String reportTitle;

    /** 报告摘要(PublishStageResult.summary)。 */
    @TableField("report_summary")
    private String reportSummary;

    /** 约千字 Markdown 分析报告正文(content_markdown)。 */
    @TableField("report_markdown")
    private String reportMarkdown;

    /** 预警日期(执行当日)。 */
    @TableField("warning_date")
    private java.time.LocalDate warningDate;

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
