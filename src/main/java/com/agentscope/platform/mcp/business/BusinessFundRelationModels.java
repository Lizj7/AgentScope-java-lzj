package com.agentscope.platform.mcp.business;

import java.math.BigDecimal;
import java.time.LocalDate;

public final class BusinessFundRelationModels {

    private BusinessFundRelationModels() {
    }

    public record BusinessFundRelation(
            String id,
            String partyACode,
            String partyAName,
            String partyBCode,
            String partyBName,
            String relationType,
            String goodsServiceDirection,
            String fundDirection,
            BigDecimal amount,
            String currency,
            LocalDate periodStart,
            LocalDate periodEnd,
            double relationStrength,
            double riskWeight,
            double confidence,
            boolean relatedParty,
            String reportId,
            Integer evidencePage,
            String evidenceSource,
            String evidenceRef,
            boolean simulated) {
    }
}
