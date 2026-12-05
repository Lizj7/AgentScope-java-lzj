package com.hzbank.risk.newsagent.dto.tripartite.riskprofile;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.List;

/**
 * 客户舆情快照 - 按客户号集合批量查询客户相关信息请求参数。
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
@Schema(name = "RiskProfileBatchCustNoQueryRequest", description = "客户舆情快照按客户号集合批量查询请求参数")
public class RiskProfileBatchCustNoQueryRequest {

    /** 智能体会话ID（当前 agent session），用于调用留痕溯源；可空。 */
    @Schema(description = "智能体会话ID(agent session)，用于溯源；可空")
    private String sessionId;

    /** 行内客户号列表，至少包含一个非空客户号。 */
    @Schema(description = "行内客户号列表", requiredMode = Schema.RequiredMode.REQUIRED)
    private List<String> custNos;
}
