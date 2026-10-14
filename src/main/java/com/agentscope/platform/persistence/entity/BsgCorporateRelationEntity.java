package com.agentscope.platform.persistence.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;

import lombok.Getter;
import lombok.Setter;

/** bsg_corporate_relation 表的持久化实体。 */
@Getter
@Setter
@TableName("bsg_corporate_relation")
public class BsgCorporateRelationEntity {

    /** 记录主键 UUID。 */
    @TableId(value = "id", type = IdType.INPUT)
    private String id;

    /** 工商关系来源企业编码。 */
    @TableField("source_entity_code")
    private String sourceEntityCode;

    /** 工商关系来源企业名称。 */
    @TableField("source_entity_name")
    private String sourceEntityName;

    /** 工商关系目标企业编码。 */
    @TableField("target_entity_code")
    private String targetEntityCode;

    /** 工商关系目标企业名称。 */
    @TableField("target_entity_name")
    private String targetEntityName;

    /** 工商、股权或控制关系类型。 */
    @TableField("relation_type")
    private String relationType;

    /** 关系方向：directed 或 undirected。 */
    @TableField("relation_direction")
    private String relationDirection;

    /** 持股比例百分数。 */
    @TableField("ownership_pct")
    private java.math.BigDecimal ownershipPct;

    /** 关系强度评分。 */
    @TableField("relation_strength")
    private Double relationStrength;

    /** 关系风险传导权重。 */
    @TableField("risk_weight")
    private Double riskWeight;

    /** 证据可信度评分。 */
    @TableField("confidence")
    private Double confidence;

    /** 证据来源系统或 simulation 模拟标记。 */
    @TableField("evidence_source")
    private String evidenceSource;

    /** 证据引用或来源记录标识。 */
    @TableField("evidence_ref")
    private String evidenceRef;

    /** 关系生效时间，UTC。 */
    @TableField("valid_from")
    private java.time.LocalDateTime validFrom;

    /** 关系截止时间，UTC。 */
    @TableField("valid_to")
    private java.time.LocalDateTime validTo;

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
