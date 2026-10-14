package com.agentscope.platform.mcp.exposure;

import java.math.BigDecimal;
import java.time.LocalDate;

/** RiskExposureModels 类型，封装当前模块的数据与行为。 */
public final class RiskExposureModels {

    /** 创建业务对象并返回处理结果。 */
    private RiskExposureModels() {}

    /** RiskExposure 类型，封装当前模块的数据与行为。 */
    public record RiskExposure(
            String id,
            String ownerCustomerCode,
            String ownerCustomerName,
            String counterpartyCustomerCode,
            String counterpartyCustomerName,
            String exposureType,
            String instrumentType,
            String currency,
            BigDecimal exposureAmount,
            BigDecimal utilizedAmount,
            BigDecimal securedAmount,
            BigDecimal overdueAmount,
            BigDecimal provisionAmount,
            int daysPastDue,
            LocalDate maturityDate,
            String riskClassification,
            String collateralType,
            double confidence,
            String evidenceSource,
            String evidenceRef,
            LocalDate asOfDate,
            boolean simulated) {}
}
