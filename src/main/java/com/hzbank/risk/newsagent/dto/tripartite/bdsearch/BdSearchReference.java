package com.hzbank.risk.newsagent.dto.tripartite.bdsearch;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * 百度千帆AI智能搜索 - 模型回答参考引用内容
 *
 * @author cbow
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
@Schema(name = "BdSearchReference", description = "模型回答参考引用内容")
public class BdSearchReference {

    /**
     * 网站内容，2000字以内的原文片段
     */
    @Schema(description = "网站内容，2000字以内的原文片段")
    private String content;

    /**
     * 网页日期
     */
    @Schema(description = "网页日期")
    private String date;

    /**
     * 网站图标地址
     */
    @Schema(description = "网站图标地址")
    private String icon;

    /**
     * 图片详情
     */
    @Schema(description = "图片详情")
    private BdSearchImage image;

    /**
     * 引用编号1、2、3
     */
    @Schema(description = "引用编号")
    private String rId;

    /**
     * 网页标题
     */
    @Schema(description = "网页标题")
    private String title;

    /**
     * 检索资源类型：web:网页 video:视频内容
     */
    @Schema(description = "检索资源类型，web:网页 video:视频内容")
    private String type;

    /**
     * 网页地址
     */
    @Schema(description = "网页地址")
    private String url;

    /**
     * 视频详情
     */
    @Schema(description = "视频详情")
    private BdSearchVideo video;

    /**
     * 网站锚文本或网站标题
     */
    @Schema(description = "网站锚文本或网站标题")
    private String webAnchor;

    /**
     * 站点名称
     */
    @Schema(description = "站点名称")
    private String website;

}
