package com.hzbank.risk.newsagent.dto.tripartite.riskprofile;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * 客户舆情快照 - 按行业检索词查询返回的客户条目
 *
 * @author cbow
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
@Schema(name = "RiskProfileCustomerItem", description = "客户舆情快照按行业检索词查询返回的客户条目")
public class RiskProfileCustomerItem {

    /**
     * 行内客户号
     */
    @Schema(description = "行内客户号")
    private String custNo;

    /**
     * 客户名称
     */
    @Schema(description = "客户名称")
    private String custName;

    /**
     * 客户聚合行业描述（industry_agg）
     */
    @Schema(description = "客户聚合行业描述（industry_agg）")
    private String industryAgg;
}
