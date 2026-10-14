package com.agentscope.platform.persistence.projection;

import lombok.Getter;
import lombok.Setter;

/** 授信业务快照与银行客户企业编码的联表查询结果。 */
@Getter
@Setter
public class BankCreditFacilityProjection {

    /** 查询列 id。 */
    private String id;

    /** 查询列 customer_id。 */
    private String customerId;

    /** 查询列 facility_id。 */
    private String facilityId;

    /** 查询列 facility_status。 */
    private String facilityStatus;

    /** 查询列 product_type。 */
    private String productType;

    /** 查询列 currency。 */
    private String currency;

    /** 查询列 granted_limit。 */
    private java.math.BigDecimal grantedLimit;

    /** 查询列 drawn_balance。 */
    private java.math.BigDecimal drawnBalance;

    /** 查询列 undrawn_amount。 */
    private java.math.BigDecimal undrawnAmount;

    /** 查询列 off_balance_amount。 */
    private java.math.BigDecimal offBalanceAmount;

    /** 查询列 maturity_date。 */
    private java.time.LocalDate maturityDate;

    /** 查询列 source_system。 */
    private String sourceSystem;

    /** 查询列 source_ref。 */
    private String sourceRef;

    /** 查询列 simulated。 */
    private boolean simulated;

    /** 查询列 synced_at。 */
    private java.time.LocalDateTime syncedAt;

    /** 查询列 metadata_json。 */
    private String metadataJson;

    /** 查询列 entity_code。 */
    private String entityCode;
}
