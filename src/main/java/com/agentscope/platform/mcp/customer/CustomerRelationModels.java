package com.agentscope.platform.mcp.customer;

import java.math.BigDecimal;

public final class CustomerRelationModels {

    private CustomerRelationModels() {
    }

    public record CustomerRelation(
            String id,
            String sourceCustomerCode,
            String sourceCustomerName,
            String targetCustomerCode,
            String targetCustomerName,
            String relationType,
            String relationDirection,
            BigDecimal ownershipPct,
            double relationStrength,
            double riskWeight,
            double confidence,
            String evidenceSource,
            String evidenceRef,
            boolean simulated) {
    }
}
