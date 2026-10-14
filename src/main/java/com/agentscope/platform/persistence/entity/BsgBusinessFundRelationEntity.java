package com.agentscope.platform.persistence.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;

import lombok.Getter;
import lombok.Setter;

/** bsg_business_fund_relation 表的持久化实体。 */
@Getter
@Setter
@TableName("bsg_business_fund_relation")
public class BsgBusinessFundRelationEntity {

    /** 记录主键 UUID。 */
    @TableId(value = "id", type = IdType.INPUT)
    private String id;

    /** 业务关系 A 方企业编码。 */
    @TableField("party_a_code")
    private String partyACode;

    /** 业务关系 A 方名称。 */
    @TableField("party_a_name")
    private String partyAName;

    /** 业务关系 B 方企业编码。 */
    @TableField("party_b_code")
    private String partyBCode;

    /** 业务关系 B 方名称。 */
    @TableField("party_b_name")
    private String partyBName;

    /** 业务关系类型，如供应商、服务或融资。 */
    @TableField("business_relation_type")
    private String businessRelationType;

    /** 商品或服务流向：a_to_b、b_to_a 或 unknown。 */
    @TableField("goods_service_direction")
    private String goodsServiceDirection;

    /** 资金流向：a_to_b、b_to_a 或 unknown。 */
    @TableField("fund_direction")
    private String fundDirection;

    /** 业务或资金金额，按本行币种计价。 */
    @TableField("amount")
    private java.math.BigDecimal amount;

    /** 金额币种，不跨币种直接汇总。 */
    @TableField("currency")
    private String currency;

    /** 业务关系统计区间开始日期。 */
    @TableField("period_start")
    private java.time.LocalDate periodStart;

    /** 业务关系统计区间结束日期。 */
    @TableField("period_end")
    private java.time.LocalDate periodEnd;

    /** 关系强度评分。 */
    @TableField("relation_strength")
    private Double relationStrength;

    /** 关系风险传导权重。 */
    @TableField("risk_weight")
    private Double riskWeight;

    /** 证据可信度评分。 */
    @TableField("confidence")
    private Double confidence;

    /** 是否关联交易。 */
    @TableField("related_party_flag")
    private Boolean relatedPartyFlag;

    /** 尽调报告编号。 */
    @TableField("report_id")
    private String reportId;

    /** 尽调报告证据页码。 */
    @TableField("evidence_page")
    private Integer evidencePage;

    /** 证据来源系统或 simulation 模拟标记。 */
    @TableField("evidence_source")
    private String evidenceSource;

    /** 证据引用或来源记录标识。 */
    @TableField("evidence_ref")
    private String evidenceRef;

    /** 对象状态，取值由相应业务流程定义。 */
    @TableField("status")
    private String status;

    /** 扩展元数据，保留模拟标记与未知字段。 */
    @TableField("metadata_json")
    private String metadataJson;

    /** 记录创建时间，UTC。 */
    @TableField("created_at")
    private java.time.LocalDateTime createdAt;

    /** 记录更新时间，UTC。 */
    @TableField("updated_at")
    private java.time.LocalDateTime updatedAt;
}
