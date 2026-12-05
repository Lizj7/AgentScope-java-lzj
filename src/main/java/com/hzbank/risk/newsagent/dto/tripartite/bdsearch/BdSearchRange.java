package com.hzbank.risk.newsagent.dto.tripartite.bdsearch;

import com.fasterxml.jackson.annotation.JsonInclude;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * 百度千帆AI智能搜索 - 范围查询
 * <p>
 * 注意：目前提供固定套餐，其他值非法。
 * now/d、now-1w/d：一周；now-2w/d：两周；now-1M/d：一个月；now-3M/d：三个月；now-6M/d：六个月；now-1y/d：一年。
 *
 * @author cbow
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
@JsonInclude(JsonInclude.Include.ALWAYS)
@Schema(name = "BdSearchRange", description = "范围查询")
public class BdSearchRange {

    /**
     * 网页发布时间范围查询
     */
    @Schema(description = "网页发布时间范围查询")
    private BdSearchPageTime pageTime;

}
