package com.hzbank.risk.newsagent.dto.tripartite.huiyan;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.List;

/**
 * 慧眼 - 数据板块（响应 data[] 元素）
 * <p>
 * 一个板块代表一组同类型条目，如“热门企业”“专题推荐”“最新上线”。
 *
 * @author cbow
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
@Schema(name = "HuiYanData", description = "慧眼数据板块")
public class HuiYanData {

    /**
     * 热门消息类型编码，如 securities / function
     */
    @Schema(description = "热门消息类型编码")
    private String hotMsgTypeCode;

    /**
     * 顶部描述，如 “12小时热度”
     */
    @Schema(description = "顶部描述")
    private String topDesc;

    /**
     * 前面图片
     */
    @Schema(description = "前面图片")
    private String frontImg;

    /**
     * 样式
     */
    @Schema(description = "样式")
    private HuiYanStyle style;

    /**
     * 板块标题，如 “热门企业”
     */
    @Schema(description = "板块标题")
    private String title;

    /**
     * 板块内条目列表
     */
    @Schema(description = "板块内条目列表")
    private List<HuiYanItem> list;

    /**
     * 慧眼 - 板块样式
     *
     * @author cbow
     */
    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    @Schema(name = "HuiYanStyle", description = "慧眼板块样式")
    public static class HuiYanStyle {

        /**
         * 列数
         */
        @Schema(description = "列数")
        private Integer column;

        /**
         * 主题色，如 yellow
         */
        @Schema(description = "主题色")
        private String theme;

    }

}
