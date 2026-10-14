package com.agentscope.platform.persistence.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;

import lombok.Getter;
import lombok.Setter;

/** bsg_customer_exposure 表的持久化实体。 */
@Getter
@Setter
@TableName("bsg_customer_exposure")
public class BsgCustomerExposureEntity {

    /** 记录主键 UUID。 */
    @TableId(value = "id", type = IdType.INPUT)
    private String id;

    /** 敞口持有人编码，不能与交易对手颠倒。 */
    @TableField("owner_customer_code")
    private String ownerCustomerCode;

    /** 敞口持有人名称。 */
    @TableField("owner_customer_name")
    private String ownerCustomerName;

    /** 敞口交易对手企业编码。 */
    @TableField("counterparty_customer_code")
    private String counterpartyCustomerCode;

    /** 敞口交易对手名称。 */
    @TableField("counterparty_customer_name")
    private String counterpartyCustomerName;

    /** 敞口类型，如 CREDIT 或 GUARANTEE。 */
    @TableField("exposure_type")
    private String exposureType;

    /** 金融工具或业务品种。 */
    @TableField("instrument_type")
    private String instrumentType;

    /** 金额币种，不跨币种直接汇总。 */
    @TableField("currency")
    private String currency;

    /** 通用敞口金额，不代表明确的未提款授信。 */
    @TableField("exposure_amount")
    private java.math.BigDecimal exposureAmount;

    /** 通用敞口已用金额。 */
    @TableField("utilized_amount")
    private java.math.BigDecimal utilizedAmount;

    /** 已担保或抵质押覆盖金额。 */
    @TableField("secured_amount")
    private java.math.BigDecimal securedAmount;

    /** 逾期金额。 */
    @TableField("overdue_amount")
    private java.math.BigDecimal overdueAmount;

    /** 拨备金额。 */
    @TableField("provision_amount")
    private java.math.BigDecimal provisionAmount;

    /** 逾期天数。 */
    @TableField("days_past_due")
    private Integer daysPastDue;

    /** 业务到期日。 */
    @TableField("maturity_date")
    private java.time.LocalDate maturityDate;

    /** 台账风险分类。 */
    @TableField("risk_classification")
    private String riskClassification;

    /** 担保或抵质押类型。 */
    @TableField("collateral_type")
    private String collateralType;

    /** 证据可信度评分。 */
    @TableField("confidence")
    private Double confidence;

    /** 证据来源系统或 simulation 模拟标记。 */
    @TableField("evidence_source")
    private String evidenceSource;

    /** 证据引用或来源记录标识。 */
    @TableField("evidence_ref")
    private String evidenceRef;

    /** 业务快照日期。 */
    @TableField("as_of_date")
    private java.time.LocalDate asOfDate;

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
