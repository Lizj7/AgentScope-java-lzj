package com.hzbank.risk.newsagent.dto.tripartite.bdsearch;

import com.fasterxml.jackson.annotation.JsonInclude;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * 百度千帆AI智能搜索 - 网页发布时间范围查询
 * <p>
 * 时间查询参数，值为 "now-1d/d" 形式的表达式。
 *
 * @author cbow
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
@JsonInclude(JsonInclude.Include.ALWAYS)
@Schema(name = "BdSearchPageTime", description = "网页发布时间范围查询")
public class BdSearchPageTime {

    /**
     * 大于该时间点（不包含当天的完整天）
     */
    @Schema(description = "大于该时间点，如 now-1d/d")
    private String gt;

    /**
     * 大于等于该时间点（包含当天的完整天）
     */
    @Schema(description = "大于等于该时间点，如 now-1d/d")
    private String gte;

    /**
     * 小于该时间点（不包含当天的完整天）
     */
    @Schema(description = "小于该时间点，如 now-1d/d")
    private String lt;

    /**
     * 小于等于该时间点（包含当天的完整天）
     */
    @Schema(description = "小于等于该时间点，如 now-1d/d")
    private String lte;

}
