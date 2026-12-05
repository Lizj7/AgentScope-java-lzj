package com.hzbank.risk.newsagent.dto.tripartite.bdsearch;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * 百度千帆AI智能搜索 - 引用内容视频详情
 *
 * @author cbow
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
@Schema(name = "BdSearchVideo", description = "引用内容视频详情")
public class BdSearchVideo {

    /**
     * 视频长度，单位秒
     */
    @Schema(description = "视频长度，单位秒")
    private String duration;

    /**
     * 视频高度
     */
    @Schema(description = "视频高度")
    private String height;

    /**
     * 视频封面图
     */
    @Schema(description = "视频封面图")
    private String hoverPic;

    /**
     * 视频大小，单位Bytes
     */
    @Schema(description = "视频大小，单位Bytes")
    private String size;

    /**
     * 视频链接
     */
    @Schema(description = "视频链接")
    private String url;

    /**
     * 视频宽度
     */
    @Schema(description = "视频宽度")
    private String width;

}
