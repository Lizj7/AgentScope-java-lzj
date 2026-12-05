package com.hzbank.risk.newsagent.dto.tripartite.bdsearch;

import com.fasterxml.jackson.annotation.JsonInclude;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * 百度千帆AI智能搜索 - 检索过滤条件
 * <p>
 * 根据 SearchFilter 下的子条件做检索过滤。
 *
 * @author cbow
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
@JsonInclude(JsonInclude.Include.ALWAYS)
@Schema(name = "BdSearchFilter", description = "检索过滤条件")
public class BdSearchFilter {

    /**
     * 条件查询
     */
    @Schema(description = "条件查询")
    private BdSearchMatch match;

    /**
     * 范围查询
     */
    @Schema(description = "范围查询")
    private BdSearchRange range;

}
