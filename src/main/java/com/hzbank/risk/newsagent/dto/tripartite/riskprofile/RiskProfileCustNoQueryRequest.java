package com.hzbank.risk.newsagent.dto.tripartite.riskprofile;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * 客户舆情快照 - 按客户号查询客户相关信息请求参数
 * <p>
 * 接口：/mcp/riskProfile/queryCustInfoByCustNo
 * 根据传入的客户号，返回该客户各币种下的敞口金额，以及行业、机构、团队、业务品种、用信余额、条线、担保方式等信息。
 *
 * @author cbow
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
@Schema(name = "RiskProfileCustNoQueryRequest", description = "客户舆情快照按客户号查询客户相关信息请求参数")
public class RiskProfileCustNoQueryRequest {

    /**
     * 智能体会话ID（当前 agent session），用于调用留痕溯源；可空
     */
    @Schema(description = "智能体会话ID(agent session)，用于溯源；可空")
    private String sessionId;

    /**
     * 行内客户号
     */
    @Schema(description = "行内客户号", requiredMode = Schema.RequiredMode.REQUIRED)
    private String custNo;
}
