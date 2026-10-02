package com.agentscope.platform.mcp.exposure;

import java.math.BigDecimal;
import java.time.LocalDate;

public final class RiskExposureModels {

    private RiskExposureModels() {
    }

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
            boolean simulated) {
    }
}
