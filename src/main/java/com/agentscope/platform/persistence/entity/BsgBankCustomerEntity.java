package com.agentscope.platform.persistence.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;

import lombok.Getter;
import lombok.Setter;

/** bsg_bank_customer 表的持久化实体。 */
@Getter
@Setter
@TableName("bsg_bank_customer")
public class BsgBankCustomerEntity {

    /** 客户身份版本主键。 */
    @TableId(value = "id", type = IdType.INPUT)
    private String id;

    /** 银行机构编码，如 HANGZHOU_BANK。 */
    @TableField("bank_code")
    private String bankCode;

    /** 银行内部客户号，不是图谱企业编码。 */
    @TableField("bank_customer_id")
    private String bankCustomerId;

    /** 关联图谱中的企业精确编码。 */
    @TableField("entity_code")
    private String entityCode;

    /** 统一社会信用代码，模拟企业可为空。 */
    @TableField("unified_social_credit_code")
    private String unifiedSocialCreditCode;

    /** 客户名称，名称不能作为自动匹配依据。 */
    @TableField("customer_name")
    private String customerName;

    /** 身份状态：active 有效，inactive 无效。 */
    @TableField("customer_status")
    private String customerStatus;

    /** 该身份版本生效日期，含当日。 */
    @TableField("valid_from")
    private java.time.LocalDate validFrom;

    /** 该身份版本失效日期，不含当日，空表示无截止。 */
    @TableField("valid_to")
    private java.time.LocalDate validTo;

    /** 客户主数据来源系统。 */
    @TableField("source_system")
    private String sourceSystem;

    /** 来源记录或证据标识。 */
    @TableField("source_ref")
    private String sourceRef;

    /** 是否模拟客户身份，不可用于真实业务结论。 */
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

    /** 行业分类编码，演示使用自定义分类。 */
    @TableField("industry_code")
    private String industryCode;

    /** 行业名称，仅同业不构成风险传导证据。 */
    @TableField("industry_name")
    private String industryName;

    /** 企业主要经营地区。 */
    @TableField("region_name")
    private String regionName;

    /** 企业规模：large、medium 或 small。 */
    @TableField("customer_size")
    private String customerSize;

    /** 客户内部评级，模拟评级不代表真实银行判断。 */
    @TableField("credit_rating")
    private String creditRating;
}
