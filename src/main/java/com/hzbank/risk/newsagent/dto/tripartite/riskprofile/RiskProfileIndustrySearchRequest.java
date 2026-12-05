package com.hzbank.risk.newsagent.dto.tripartite.riskprofile;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * 客户舆情快照 - 按行业检索词查询请求参数
 * <p>
 * 接口：/mcp/riskProfile/searchByIndustry
 * 根据传入的行业检索词，对 industry_agg 字段模糊匹配，返回客户号与客户名称。
 *
 * @author cbow
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
@Schema(name = "RiskProfileIndustrySearchRequest", description = "客户舆情快照按行业检索词查询请求参数")
public class RiskProfileIndustrySearchRequest {

    /**
     * 智能体会话ID（当前 agent session），用于调用留痕溯源；可空
     */
    @Schema(description = "智能体会话ID(agent session)，用于溯源；可空")
    private String sessionId;

    /**
     * 行业检索词，用于对 industry_agg 字段做 LIKE 模糊匹配
     */
    @Schema(description = "行业检索词，用于对 industry_agg 字段做 LIKE 模糊匹配", requiredMode = Schema.RequiredMode.REQUIRED)
    private String keyword;
}
