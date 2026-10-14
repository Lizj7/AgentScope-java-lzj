package com.agentscope.platform.persistence.projection;

import lombok.Getter;
import lombok.Setter;

/** 企业关系与业务资金关系合并后的统一查询结果。 */
@Getter
@Setter
public class CustomerRelationProjection {

    /** 查询列 id。 */
    private String id;

    /** 查询列 source_customer_code。 */
    private String sourceCustomerCode;

    /** 查询列 source_customer_name。 */
    private String sourceCustomerName;

    /** 查询列 target_customer_code。 */
    private String targetCustomerCode;

    /** 查询列 target_customer_name。 */
    private String targetCustomerName;

    /** 查询列 relation_type。 */
    private String relationType;

    /** 查询列 relation_direction。 */
    private String relationDirection;

    /** 查询列 ownership_pct。 */
    private java.math.BigDecimal ownershipPct;

    /** 查询列 relation_strength。 */
    private double relationStrength;

    /** 查询列 risk_weight。 */
    private double riskWeight;

    /** 查询列 confidence。 */
    private double confidence;

    /** 查询列 evidence_source。 */
    private String evidenceSource;

    /** 查询列 evidence_ref。 */
    private String evidenceRef;

    /** 查询列 status。 */
    private String status;

    /** 查询列 metadata_json。 */
    private String metadataJson;
}
