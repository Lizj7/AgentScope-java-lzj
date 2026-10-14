package com.agentscope.platform.persistence.repository;

import com.agentscope.platform.mcp.customer.CustomerRelationModels.CustomerRelation;
import com.agentscope.platform.persistence.entity.BsgCorporateRelationEntity;
import com.agentscope.platform.persistence.mapper.BsgCorporateRelationMapper;
import com.agentscope.platform.persistence.support.JsonColumnMapper;

import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Map;

/** CustomerRelationRepository 持久层聚合适配器，协调 Mapper 结果与业务对象转换。 */
@Repository
@lombok.RequiredArgsConstructor
public class CustomerRelationRepository {

    private final BsgCorporateRelationMapper bsgCorporateRelationMapper;

    private final JsonColumnMapper jsonColumnMapper;

    /** 查询并返回匹配的业务数据。 */
    public List<CustomerRelation> findAllActive() {
        return bsgCorporateRelationMapper.findAllActive(Map.of()).stream()
                .map(this::mapRelation)
                .toList();
    }

    /** 将类型化持久对象转换为业务视图。 */
    private CustomerRelation mapRelation(BsgCorporateRelationEntity data) {
        return new CustomerRelation(
                data.getId(),
                data.getSourceEntityCode(),
                data.getSourceEntityName(),
                data.getTargetEntityCode(),
                data.getTargetEntityName(),
                data.getRelationType(),
                data.getRelationDirection(),
                data.getOwnershipPct(),
                data.getRelationStrength(),
                data.getRiskWeight(),
                data.getConfidence(),
                data.getEvidenceSource(),
                data.getEvidenceRef(),
                jsonColumnMapper
                        .objectNode(data.getMetadataJson())
                        .path("is_simulated")
                        .asBoolean(false));
    }
}
