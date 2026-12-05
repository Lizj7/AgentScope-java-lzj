package com.hzbank.risk.newsagent.dto.tripartite.relaatlas;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * 关联图谱查询 - 请求参数
 * <p>
 * 接口：/risk/relaAtlas/queryRelaData
 * 当传入中心客户客户号，查询层级以及关联类型时，返回所有中心客户相关联的关联企业及个人数据。
 *
 * @author cbow
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
@Schema(name = "RelaAtlasQueryRequest", description = "关联图谱查询请求参数")
public class RelaAtlasQueryRequest {

    /**
     * 智能体会话ID（当前 agent session），用于调用留痕溯源；可空
     */
    @Schema(description = "智能体会话ID(agent session)，用于溯源；可空")
    private String sessionId;

    /**
     * 查询客户号（中心客户）
     */
    @Schema(description = "查询客户号", requiredMode = Schema.RequiredMode.REQUIRED)
    private String objId;

    /**
     * 查询层级，固定为3，不对外暴露
     */
    @Schema(hidden = true)
    private String level;

    /**
     * 最小股权比例，固定为0.05，不对外暴露
     */
    @Schema(hidden = true)
    private String minConProp;

    /**
     * 最大子节点个数，默认不做限制
     */
    @Schema(description = "最大子节点个数，默认不做限制")
    private String maxLoadedCount;

    /**
     * 是否剔除行外客户，固定为0（不剔除），不对外暴露
     */
    @Schema(hidden = true)
    private String myBankFlag;

    /**
     * 关系类型，多个以英文逗号分隔，默认返回所有关系类型
     */
    @Schema(description = "关系类型，多个以英文逗号分隔，默认返回所有关系类型")
    private String relaTypes;

}
