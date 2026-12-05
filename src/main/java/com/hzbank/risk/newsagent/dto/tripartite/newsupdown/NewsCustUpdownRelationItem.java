package com.hzbank.risk.newsagent.dto.tripartite.newsupdown;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * 客户上下游关系 - 按客户号批量查询返回的条目
 * <p>
 * 包含 bsg_news_cust_updown_relation 表全部业务字段，并对 cust_type / relation_type /
 * ratio_type 三个枚举字段附带中文描述（xxxName）。未知值统一返回 "未知"。
 *
 * @author cbow
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
@Schema(name = "NewsCustUpdownRelationItem", description = "客户上下游关系查询返回条目")
public class NewsCustUpdownRelationItem {

    /**
     * 自增主键
     */
    @Schema(description = "自增主键")
    private Long id;

    /**
     * 客户名称
     */
    @Schema(description = "客户名称")
    private String custName;

    /**
     * 客户编号（行内客户号）
     */
    @Schema(description = "客户编号（行内客户号）")
    private String custNo;

    /**
     * 客户类型原始值：1 个人，2 企业
     */
    @Schema(description = "客户类型原始值：1 个人，2 企业")
    private Integer custType;

    /**
     * 客户类型中文描述
     */
    @Schema(description = "客户类型中文描述：个人 / 企业 / 未知")
    private String custTypeName;

    /**
     * 关联公司名称
     */
    @Schema(description = "关联公司名称")
    private String relatedCompanyName;

    /**
     * 关联公司客户号
     */
    @Schema(description = "关联公司客户号")
    private String relatedCompanyCustNo;

    /**
     * 上下游类型原始值：0 上游供应商，1 下游客户
     */
    @Schema(description = "上下游类型原始值：0 上游供应商，1 下游客户")
    private Integer relationType;

    /**
     * 上下游类型中文描述
     */
    @Schema(description = "上下游类型中文描述：上游供应商 / 下游客户 / 未知")
    private String relationTypeName;

    /**
     * 占比类型原始值：0 供应占比，1 销售占比
     */
    @Schema(description = "占比类型原始值：0 供应占比，1 销售占比")
    private Integer ratioType;

    /**
     * 占比类型中文描述
     */
    @Schema(description = "占比类型中文描述：供应占比 / 销售占比 / 未知")
    private String ratioTypeName;

    /**
     * 占比值（百分比，如 25.50 表示 25.5%）
     */
    @Schema(description = "占比值（百分比，如 25.50 表示 25.5%）")
    private BigDecimal ratioValue;

    /**
     * 记录创建时间
     */
    @Schema(description = "记录创建时间")
    private LocalDateTime createTime;

    /**
     * 记录更新时间
     */
    @Schema(description = "记录更新时间")
    private LocalDateTime updateTime;
}
