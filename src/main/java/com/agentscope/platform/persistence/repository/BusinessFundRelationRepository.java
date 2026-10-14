package com.agentscope.platform.persistence.repository;

import com.agentscope.platform.mcp.business.BusinessFundRelationModels.BusinessFundRelation;
import com.agentscope.platform.persistence.entity.BsgBusinessFundRelationEntity;
import com.agentscope.platform.persistence.mapper.BsgBusinessFundRelationMapper;
import com.agentscope.platform.persistence.support.JsonColumnMapper;

import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Map;

/** BusinessFundRelationRepository 持久层聚合适配器，协调 Mapper 结果与业务对象转换。 */
@Repository
@lombok.RequiredArgsConstructor
public class BusinessFundRelationRepository {

    private final BsgBusinessFundRelationMapper bsgBusinessFundRelationMapper;

    private final JsonColumnMapper jsonColumnMapper;

    /** 查询并返回匹配的业务数据。 */
    public List<BusinessFundRelation> findAllActive() {
        return bsgBusinessFundRelationMapper.findAllActive(Map.of()).stream()
                .map(this::mapRelation)
                .toList();
    }

    /** 将类型化持久对象转换为业务视图。 */
    private BusinessFundRelation mapRelation(BsgBusinessFundRelationEntity data) {
        java.time.LocalDate periodStart = data.getPeriodStart();
        java.time.LocalDate periodEnd = data.getPeriodEnd();
        return new BusinessFundRelation(
                data.getId(),
                data.getPartyACode(),
                data.getPartyAName(),
                data.getPartyBCode(),
                data.getPartyBName(),
                data.getBusinessRelationType(),
                data.getGoodsServiceDirection(),
                data.getFundDirection(),
                data.getAmount(),
                data.getCurrency(),
                periodStart,
                periodEnd,
                data.getRelationStrength(),
                data.getRiskWeight(),
                data.getConfidence(),
                data.getRelatedPartyFlag(),
                data.getReportId(),
                data.getEvidencePage(),
                data.getEvidenceSource(),
                data.getEvidenceRef(),
                jsonColumnMapper
                        .objectNode(data.getMetadataJson())
                        .path("is_simulated")
                        .asBoolean(false));
    }
}
