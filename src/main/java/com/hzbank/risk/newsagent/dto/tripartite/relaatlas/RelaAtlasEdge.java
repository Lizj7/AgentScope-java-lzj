package com.hzbank.risk.newsagent.dto.tripartite.relaatlas;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * 关联图谱查询 - 边数据（节点间关系）
 *
 * @author cbow
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
@Schema(name = "RelaAtlasEdge", description = "关联图谱边数据")
public class RelaAtlasEdge {

    /**
     * 起始节点客户号
     */
    @Schema(description = "起始节点客户号")
    private String fromId;

    /**
     * 终止节点客户号
     */
    @Schema(description = "终止节点客户号")
    private String toId;

    /**
     * 关系标签
     */
    @Schema(description = "关系标签")
    private String edgeLabel;

    /**
     * 关系标签详情（如：控股:3.67%）
     */
    @Schema(description = "关系标签详情（如：控股:3.67%）")
    private String edgeLabelDetail;

    /**
     * 颜色标识
     */
    @Schema(description = "颜色标识")
    private String color;

}
