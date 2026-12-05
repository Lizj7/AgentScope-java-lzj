package com.hzbank.risk.newsagent.dto.tripartite.bdsearch;

import com.fasterxml.jackson.annotation.JsonInclude;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.List;

/**
 * 百度千帆AI智能搜索 - 业务参数
 *
 * @author cbow
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
@JsonInclude(JsonInclude.Include.ALWAYS)
@Schema(name = "BdSearchParams", description = "业务参数")
public class BdSearchParams {

    /**
     * 搜索输入；普通搜索接口无上下文功能，list长度仅为1，即当前搜索query
     */
    @Schema(description = "搜索输入，list长度仅为1，即当前搜索query")
    private List<BdSearchMessage> messages;

    /**
     * 单次搜索最大返回数量。支持设置网页、视频搜索模态
     */
    @Schema(hidden = true)
    private List<BdSearchResourceTypeFilter> resourceTypeFilter;

    /**
     * 根据 SearchFilter 下的子条件做检索过滤
     */
    @Schema(hidden = true)
    private BdSearchFilter searchFilter;

    /**
     * 根据网页发布时间进行筛选。枚举值：week:最近7天 month：最近30天 semiyear：最近180天 year：最近365天
     */
    @Schema(hidden = true)
    private String searchRecencyFilter;

    /**
     * 使用的搜索引擎版本；固定值：baidu_search_v2
     */
    @Schema(hidden = true)
    private String searchSource;

}
