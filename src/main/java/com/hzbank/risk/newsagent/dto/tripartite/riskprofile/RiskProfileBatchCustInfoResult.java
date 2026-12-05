package com.hzbank.risk.newsagent.dto.tripartite.riskprofile;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.List;

/**
 * 客户舆情快照 - 按客户号集合批量查询返回结果（确定性按 custNo 升序）。
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
@Schema(name = "RiskProfileBatchCustInfoResult", description = "按客户号集合批量查询客户画像与敞口返回结果")
public class RiskProfileBatchCustInfoResult {

    /** 去重后实际请求的客户号数量。 */
    @Schema(description = "去重后请求的客户号数量")
    private int requestedCount;

    /** 在快照宽表中命中的客户数量。 */
    @Schema(description = "在快照宽表中命中的客户数量")
    private int foundCount;

    /** 命中的客户信息列表（按 custNo 升序排列）。 */
    @Schema(description = "命中的客户信息列表（按 custNo 升序排列）")
    private List<RiskProfileCustInfo> records;

    /** 未在快照宽表中命中的客户号列表（按字典序升序排列）。 */
    @Schema(description = "未在快照宽表中命中的客户号列表")
    private List<String> notFoundCustNos;
}
