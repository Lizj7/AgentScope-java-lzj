package com.hzbank.risk.newsagent.dto.tripartite.bdsearch;

import com.fasterxml.jackson.annotation.JsonInclude;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * 百度千帆AI智能搜索 - 条件查询
 *
 * @author cbow
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
@JsonInclude(JsonInclude.Include.ALWAYS)
@Schema(name = "BdSearchMatch", description = "条件查询")
public class BdSearchMatch {

    /**
     * 指定站点的搜索条件，即仅在设置的站点中进行内容搜索。
     * 目前支持设置100个站点，多个站点请用","分隔，示例：tieba.baidu.com,baike.baidu.com
     */
    @Schema(description = "指定站点搜索条件，多个站点用逗号分隔")
    private String site;

}
