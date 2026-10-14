package com.agentscope.platform.persistence.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;

import lombok.Getter;
import lombok.Setter;

/** bsg_bank_credit_facility_snapshot 表的持久化实体。 */
@Getter
@Setter
@TableName("bsg_bank_credit_facility_snapshot")
public class BsgBankCreditFacilitySnapshotEntity {

    /** 授信业务快照主键。 */
    @TableId(value = "id", type = IdType.INPUT)
    private String id;

    /** 同步批次主键，机构和日期由批次确定。 */
    @TableField("batch_id")
    private String batchId;

    /** 客户身份历史版本主键，必须在快照日期有效。 */
    @TableField("customer_id")
    private String customerId;

    /** 授信合同或业务编号，同一批次不能重复。 */
    @TableField("facility_id")
    private String facilityId;

    /** 业务状态：active，suspended，expired，closed 或 cancelled；正余额仍需排查。 */
    @TableField("facility_status")
    private String facilityStatus;

    /** 业务类型，如贷款、授信额度、保函。 */
    @TableField("product_type")
    private String productType;

    /** 金额币种，禁止跨币种直接汇总。 */
    @TableField("currency")
    private String currency;

    /** 批准授信额度，空表示未知，不能与已用信重复相加。 */
    @TableField("granted_limit")
    private java.math.BigDecimal grantedLimit;

    /** 已用信余额，空表示来源缺失。 */
    @TableField("drawn_balance")
    private java.math.BigDecimal drawnBalance;

    /** 可用未提款授信，源系统明确提供，禁止以额度减余额推算。 */
    @TableField("undrawn_amount")
    private java.math.BigDecimal undrawnAmount;

    /** 表外业务金额，如保函，空表示来源缺失。 */
    @TableField("off_balance_amount")
    private java.math.BigDecimal offBalanceAmount;

    /** 业务到期日期，到期但有余额仍纳入排查。 */
    @TableField("maturity_date")
    private java.time.LocalDate maturityDate;

    /** 授信数据来源系统。 */
    @TableField("source_system")
    private String sourceSystem;

    /** 授信记录或证据标识。 */
    @TableField("source_ref")
    private String sourceRef;

    /** 是否模拟授信业务。 */
    @TableField("simulated")
    private Boolean simulated;

    /** 源数据同步时间，UTC。 */
    @TableField("synced_at")
    private java.time.LocalDateTime syncedAt;

    /** 创建时间，UTC。 */
    @TableField("created_at")
    private java.time.LocalDateTime createdAt;

    /** 更新时间，UTC。 */
    @TableField("updated_at")
    private java.time.LocalDateTime updatedAt;

    /** 业务风险扩展资料、敞口记录引用、财务样本及模拟数据集标记。 */
    @TableField("metadata_json")
    private String metadataJson;
}
