package com.hzbank.risk.newsagent.dto.tripartite.newspatrol;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

/**
 * 舆情排查 - 分析报表新增入参（含客户名单）
 * <p>
 * 对应 bsg_news_patrol_report 表，除自增主键 id 外其余字段均可赋值；
 * 同时携带 {@link #customers} 一并落 bsg_news_patrol_customers。
 *
 * @author cbow
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
@Schema(name = "NewsPatrolReportCreateRequest", description = "舆情排查-分析报表新增入参(含客户名单)")
public class NewsPatrolReportCreateRequest {

    /**
     * 智能体会话ID（当前产生本报表的 agent session），用于溯源；可空
     */
    @Schema(description = "智能体会话ID(当前产生本报表的agent session)，用于溯源；可空")
    private String sessionId;

    /**
     * 报告标题，如"恒大暴雷对杭银影响分析报告"
     */
    @Schema(description = "报告标题，如\"恒大暴雷对杭银影响分析报告\"")
    private String reportTitle;

    /**
     * 报告摘要(PublishStageResult.summary)
     */
    @Schema(description = "报告摘要(PublishStageResult.summary)")
    private String reportSummary;

    /**
     * 约千字 Markdown 分析报告正文(content_markdown)
     */
    @Schema(description = "约千字 Markdown 分析报告正文(content_markdown)")
    private String reportMarkdown;

    /**
     * 预警日期(执行当日)
     */
    @Schema(description = "预警日期(执行当日)")
    private LocalDate warningDate;

    /**
     * 来源数据批次号，用于加工核验和追溯
     */
    @Schema(description = "来源数据批次号，用于加工核验和追溯")
    private String sourceBatchNo;

    /**
     * 记录创建时间，UTC；不传时服务端按当前时刻填充
     */
    @Schema(description = "记录创建时间，UTC；不传时服务端按当前时刻填充")
    private LocalDateTime createdTime;

    /**
     * 记录更新时间，UTC
     */
    @Schema(description = "记录更新时间，UTC")
    private LocalDateTime updatedTime;

    /**
     * 客户名单明细（可空），随报表一并落 bsg_news_patrol_customers
     */
    @Schema(description = "客户名单明细（可空），随报表一并落 bsg_news_patrol_customers")
    private List<NewsPatrolCustomerItem> customers;
}
