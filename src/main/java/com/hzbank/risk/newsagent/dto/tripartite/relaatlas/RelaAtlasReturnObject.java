package com.hzbank.risk.newsagent.dto.tripartite.relaatlas;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.List;

/**
 * 关联图谱查询 - 产品报文（返回数据）
 *
 * @author cbow
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
@Schema(name = "RelaAtlasReturnObject", description = "关联图谱查询返回数据")
public class RelaAtlasReturnObject {

    /**
     * 节点列表（关联企业及个人）
     */
    @Schema(description = "节点列表（关联企业及个人）")
    private List<RelaAtlasNode> nodes;

    /**
     * 边列表（节点间关系）
     */
    @Schema(description = "边列表（节点间关系）")
    private List<RelaAtlasEdge> edges;

    /**
     * 数据日期
     */
    @Schema(description = "数据日期")
    private String dataDate;

    /**
     * 实际查询层级
     */
    @Schema(description = "实际查询层级")
    private Integer level;

    /**
     * 提示信息
     */
    @Schema(description = "提示信息")
    private String message;

}
