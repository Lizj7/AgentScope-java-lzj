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
