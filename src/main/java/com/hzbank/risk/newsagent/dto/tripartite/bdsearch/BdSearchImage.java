package com.hzbank.risk.newsagent.dto.tripartite.bdsearch;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * 百度千帆AI智能搜索 - 引用内容图片详情
 *
 * @author cbow
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
@Schema(name = "BdSearchImage", description = "引用内容图片详情")
public class BdSearchImage {

    /**
     * 图片高度
     */
    @Schema(description = "图片高度")
    private String height;

    /**
     * 图片链接
     */
    @Schema(description = "图片链接")
    private String url;

    /**
     * 图片宽度
     */
    @Schema(description = "图片宽度")
    private String width;

}
