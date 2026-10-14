package com.agentscope.platform.persistence.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;

import lombok.Getter;
import lombok.Setter;

/** bsg_bank_credit_snapshot_batch 表的持久化实体。 */
@Getter
@Setter
@TableName("bsg_bank_credit_snapshot_batch")
public class BsgBankCreditSnapshotBatchEntity {

    /** 授信快照同步批次主键。 */
    @TableId(value = "id", type = IdType.INPUT)
    private String id;

    /** 快照所属银行机构编码。 */
    @TableField("bank_code")
    private String bankCode;

    /** 业务快照日期，不使用当前日期替代。 */
    @TableField("as_of_date")
    private java.time.LocalDate asOfDate;

    /** 批次状态：loading 加载中，completed 已完成，failed 失败。 */
    @TableField("batch_status")
    private String batchStatus;

    /** 该日期客户身份数据是否覆盖完整。 */
    @TableField("customer_data_complete")
    private Boolean customerDataComplete;

    /** 该日期授信数据是否覆盖已用信、未提款和表外全部范围。 */
    @TableField("credit_data_complete")
    private Boolean creditDataComplete;

    /** 同步数据来源系统。 */
    @TableField("source_system")
    private String sourceSystem;

    /** 同步批次来源及核验依据。 */
    @TableField("source_ref")
    private String sourceRef;

    /** 是否模拟批次。 */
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
}
