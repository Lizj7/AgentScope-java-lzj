package com.hzbank.risk.newsagent.dto.tripartite.huiyan;

import com.fasterxml.jackson.annotation.JsonProperty;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * 慧眼 - 数据条目（data[].list[] 元素）
 * <p>
 * 示例中各板块 list 内字段一致，统一以本结构承载；未知/缺失字段允许为 null。
 *
 * @author cbow
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
@Schema(name = "HuiYanItem", description = "慧眼数据条目")
public class HuiYanItem {

    /**
     * 日期
     */
    @Schema(description = "日期")
    private String date;

    /**
     * 编码
     */
    @Schema(description = "编码")
    private String code;

    /**
     * 来源
     */
    @Schema(description = "来源")
    private String source;

    /**
     * 标题
     */
    @Schema(description = "标题")
    private String title;

    /**
     * 类型，如 company / hot / recent
     */
    @Schema(description = "类型")
    private String type;

    /**
     * 主题扩展列表
     */
    @Schema(description = "主题扩展列表")
    private Object themesExtraList;

    /**
     * 新闻链接
     */
    @Schema(description = "新闻链接")
    private String newsLink;

    /**
     * 背后图片
     */
    @Schema(description = "背后图片")
    private String behindImg;

    /**
     * 关联
     */
    @Schema(description = "关联")
    private Object related;

    /**
     * 摘要
     */
    @Schema(description = "摘要")
    private String digest;

    /**
     * 主题 bean
     */
    @Schema(description = "主题 bean")
    private Object themeBean;

    /**
     * 主题新闻列表
     */
    @Schema(description = "主题新闻列表")
    private Object themesNewsList;

    /**
     * 文件地址
     */
    @Schema(description = "文件地址")
    private String fileUrl;

    /**
     * id
     */
    @Schema(description = "id")
    private String id;

    /**
     * 背后图片枚举，如 NEW / HOT / FEI
     */
    @Schema(description = "背后图片枚举")
    private String behindImgEnum;

    /**
     * 编码类型，如 companyOverview / bondPreview（JSON 字段为下划线风格 code_type）
     */
    @JsonProperty("code_type")
    @Schema(description = "编码类型")
    private String codeType;

    /**
     * 新闻路径
     */
    @Schema(description = "新闻路径")
    private String news;

    /**
     * 全称
     */
    @Schema(description = "全称")
    private String fullName;

    /**
     * 标签
     */
    @Schema(description = "标签")
    private String label;

    /**
     * 原始链接
     */
    @Schema(description = "原始链接")
    private String originalUrl;

    /**
     * url
     */
    @Schema(description = "url")
    private String url;

    /**
     * web 新闻
     */
    @Schema(description = "web 新闻")
    private String webNews;

    /**
     * 股票代码
     */
    @Schema(description = "股票代码")
    private String stockCode;

    /**
     * 是否侵权，0/1（JSON 字段为下划线风格 is_tort）
     */
    @JsonProperty("is_tort")
    @Schema(description = "是否侵权")
    private Integer isTort;

    /**
     * 图片
     */
    @Schema(description = "图片")
    private String picture;

    /**
     * 文件大小
     */
    @Schema(description = "文件大小")
    private Long fileSize;

    /**
     * 前面图片
     */
    @Schema(description = "前面图片")
    private String frontImg;

    /**
     * 跳转编码
     */
    @Schema(description = "跳转编码")
    private String jumpCode;

    /**
     * 文件类型
     */
    @Schema(description = "文件类型")
    private String fileType;

    /**
     * 描述
     */
    @Schema(description = "描述")
    private String desc;

}
