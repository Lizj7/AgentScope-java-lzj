package com.hzbank.risk.newsagent.dto.tripartite.relaatlas;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * 关联图谱查询 - 响应参数
 *
 * @author cbow
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
@Schema(name = "RelaAtlasResponse", description = "关联图谱查询响应参数")
public class RelaAtlasResponse {

    /**
     * 成功标志 true：成功 false：失败
     */
    @Schema(description = "成功标志 true：成功 false：失败")
    private Boolean successed;

    /**
     * 返回状态码
     */
    @Schema(description = "返回状态码")
    private Long exceptionCode;

    /**
     * 返回信息
     */
    @Schema(description = "返回信息")
    private String exceptionMsg;

    /**
     * 返回数据（节点与边）
     */
    @Schema(description = "返回数据（节点与边）")
    private RelaAtlasReturnObject returnObject;

}
