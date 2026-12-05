package com.hzbank.risk.newsagent.dto.tripartite.bdsearch;

import com.fasterxml.jackson.annotation.JsonInclude;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * 百度千帆AI智能搜索 - 搜索资源类型过滤
 * <p>
 * 单次搜索最大返回数量。支持设置网页、视频搜索模态，网页 topK 最大取值为50，视频 topK 最大为10。
 *
 * @author cbow
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
@JsonInclude(JsonInclude.Include.ALWAYS)
@Schema(name = "BdSearchResourceTypeFilter", description = "搜索资源类型过滤")
public class BdSearchResourceTypeFilter {

    /**
     * 指定模态最大返回个数。
     * <p>
     * 注意：下游百度Go服务要求该字段为 int 类型（JSON 数字），传字符串会报
     * "cannot unmarshal string into ... top_k of type int"，故此处用 Integer。
     */
    @Schema(description = "指定模态最大返回个数（int）")
    private Integer topK;

    /**
     * 搜索资源类型。可选值：web：网页 video：视频。现阶段仅支持网页搜索。
     */
    @Schema(description = "搜索资源类型，可选值 web：网页 video：视频")
    private String type;

}
