package com.hzbank.risk.newsagent.dto.tripartite.relaatlas;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * 关联图谱查询 - 节点数据（关联企业及个人）
 *
 * @author cbow
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
@Schema(name = "RelaAtlasNode", description = "关联图谱节点数据")
public class RelaAtlasNode {

    /**
     * 客户号
     */
    @Schema(description = "客户号")
    private String custNo;

    /**
     * 客户名称
     */
    @Schema(description = "客户名称")
    private String custName;

    /**
     * 客户类型 01：企业 00：个人
     */
    @Schema(description = "客户类型 01：企业 00：个人")
    private String custType;

    /**
     * 客户类型名称
     */
    @Schema(description = "客户类型名称")
    private String custTypeName;

    /**
     * 证件类型名称
     */
    @Schema(description = "证件类型名称")
    private String idTypeName;

    /**
     * 证件号码
     */
    @Schema(description = "证件号码")
    private String idNo;

    /**
     * 与中心客户的确定性最短跳数（0=中心客户，1=1跳间接关联，2=2跳传导，3=3跳，-1=未连通）
     */
    @Schema(description = "与中心客户的最短跳数")
    private Integer hopDistance;

    /**
     * 基于最短跳数的确定性建议传导类型（直接/间接/传导）
     */
    @Schema(description = "建议传导类型（直接/间接/传导）")
    private String suggestedConductionType;

    /**
     * 是否存在于我行客户舆情排查宽表快照中（true=我行在库排查客户，false=非宽表行外节点）
     */
    @Schema(description = "是否存在于我行客户舆情排查宽表快照中")
    private Boolean inRiskProfileSnapshot;

    /**
     * 从中心客户到当前节点的确定性最短关系链摘要
     */
    @Schema(description = "从中心客户到当前节点的最短关系链摘要")
    private String shortestPathSummary;

    // /**
    //  * 节点名称（所属团队等）
    //  */
    // @Schema(description = "节点名称（所属团队等）")
    // private String nodeName;

    // /**
    //  * 经办人名称
    //  */
    // @Schema(description = "经办人名称")
    // private String operName;

    // /**
    //  * 集团名称
    //  */
    // @Schema(description = "集团名称")
    // private String groupName;

    // /**
    //  * 授信额度
    //  */
    // @Schema(description = "授信额度")
    // private String creditAmt;

    // /**
    //  * 用信金额
    //  */
    // @Schema(description = "用信金额")
    // private String creditUseAmt;

    // /**
    //  * 授信状态
    //  */
    // @Schema(description = "授信状态")
    // private String creditState;

    // /**
    //  * 风险状态名称
    //  */
    // @Schema(description = "风险状态名称")
    // private String riskStateName;

    // /**
    //  * 注册资本
    //  */
    // @Schema(description = "注册资本")
    // private String regCap;

    // /**
    //  * 行业描述
    //  */
    // @Schema(description = "行业描述")
    // private String industryphyDesc;

    // /**
    //  * 经营状态名称
    //  */
    // @Schema(description = "经营状态名称")
    // private String xcFlagName;

    // /**
    //  * 法人名称
    //  */
    // @Schema(description = "法人名称")
    // private String legalName;

}
