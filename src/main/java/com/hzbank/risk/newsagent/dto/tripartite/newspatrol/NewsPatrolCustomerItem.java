package com.hzbank.risk.newsagent.dto.tripartite.newspatrol;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * 舆情排查名单 - 客户明细新增入参（精简版）
 * <p>
 * 仅保留调用方必须提供的两个字段；其余落表字段由服务端从
 * bsg_news_cust_profile_snapshot 宽表按 customerCode 补齐，
 * warningDate / sourceBatchNo / uid / sessionId 冗余自所属报表。
 *
 * @author cbow
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
@Schema(name = "NewsPatrolCustomerItem", description = "舆情排查名单-客户明细新增入参(精简)")
public class NewsPatrolCustomerItem {

    /**
     * 客户编号，对应 snapshot.cust_no（NOT NULL）
     */
    @Schema(description = "客户编号，对应 snapshot.cust_no", requiredMode = Schema.RequiredMode.REQUIRED)
    private String customerCode;

    /**
     * 传导类型
     */
    @Schema(description = "传导类型")
    private String conductionType;
}
