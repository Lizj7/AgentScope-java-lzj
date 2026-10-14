package com.agentscope.platform.mcp.business;

import java.math.BigDecimal;
import java.time.LocalDate;

/** BusinessFundRelationModels 类型，封装当前模块的数据与行为。 */
public final class BusinessFundRelationModels {

    /** 创建业务对象并返回处理结果。 */
    private BusinessFundRelationModels() {}

    /** BusinessFundRelation 类型，封装当前模块的数据与行为。 */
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
            boolean simulated) {}
}
