package com.agentscope.platform.mcp.customer;

import java.math.BigDecimal;

/** CustomerRelationModels 类型，封装当前模块的数据与行为。 */
public final class CustomerRelationModels {

    /** 创建业务对象并返回处理结果。 */
    private CustomerRelationModels() {}

    /** CustomerRelation 类型，封装当前模块的数据与行为。 */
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
            boolean simulated) {}
}
