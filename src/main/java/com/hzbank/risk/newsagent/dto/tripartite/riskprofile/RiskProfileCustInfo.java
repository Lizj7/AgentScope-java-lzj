package com.hzbank.risk.newsagent.dto.tripartite.riskprofile;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;

/**
 * 客户舆情快照 - 按客户号查询返回的客户信息条目
 *
 * @author cbow
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
@Schema(name = "RiskProfileCustInfo", description = "客户舆情快照按客户号查询返回的客户信息条目")
public class RiskProfileCustInfo {

    /**
     * 行内客户号
     */
    @Schema(description = "行内客户号")
    private String custNo;

    /**
     * 客户中文名
     */
    @Schema(description = "客户中文名")
    private String custName;

    /**
     * 标准化行业集合，使用中文分号；分隔，去重且首尾不带分隔符
     */
    @Schema(description = "标准化行业集合，使用中文分号；分隔，去重且首尾不带分隔符")
    private String industryAgg;

    /**
     * 所属机构
     */
    @Schema(description = "所属机构")
    private String nodeName;

    /**
     * 所属团队
     */
    @Schema(description = "所属团队")
    private String teamName;

    /**
     * 业务品种
     */
    @Schema(description = "业务品种")
    private String busiType;

    /**
     * 用信余额
     */
    @Schema(description = "用信余额")
    private BigDecimal usedAmt;

    /**
     * 所属条线
     */
    @Schema(description = "所属条线")
    private String bizLine;

    /**
     * 担保方式
     */
    @Schema(description = "担保方式")
    private String guarMode;
}
