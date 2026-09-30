package com.agentscope.platform.api.dto;

import com.fasterxml.jackson.databind.JsonNode;
import java.math.BigDecimal;

public record CustomerRelationView(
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
        String status,
        JsonNode metadataJson) {
}
