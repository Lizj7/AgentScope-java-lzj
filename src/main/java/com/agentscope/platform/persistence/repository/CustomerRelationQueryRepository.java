package com.agentscope.platform.persistence.repository;

import com.agentscope.platform.dto.CustomerRelationView;
import com.agentscope.platform.persistence.mapper.CustomerRelationQueryMapper;
import com.agentscope.platform.persistence.projection.CustomerRelationProjection;
import com.agentscope.platform.persistence.support.JsonColumnMapper;

import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Map;

/** CustomerRelationQueryRepository 持久层聚合适配器，协调 Mapper 结果与业务对象转换。 */
@Repository
@lombok.RequiredArgsConstructor
public class CustomerRelationQueryRepository {

    private final CustomerRelationQueryMapper customerRelationQueryMapper;

    private final JsonColumnMapper jsonColumnMapper;

    /** 查询并返回匹配的业务数据。 */
    public List<CustomerRelationView> findActive(String keyword) {
        if (keyword == null || keyword.isBlank()) {
            return customerRelationQueryMapper.findActive(Map.of()).stream()
                    .map(this::mapRelation)
                    .toList();
        }

        return customerRelationQueryMapper
                .findActiveByKeyword(Map.of("keyword", "%" + keyword + "%"))
                .stream()
                .map(this::mapRelation)
                .toList();
    }

    /** 将类型化持久对象转换为业务视图。 */
    private CustomerRelationView mapRelation(CustomerRelationProjection data) {
        return new CustomerRelationView(
                data.getId(),
                data.getSourceCustomerCode(),
                data.getSourceCustomerName(),
                data.getTargetCustomerCode(),
                data.getTargetCustomerName(),
                data.getRelationType(),
                data.getRelationDirection(),
                data.getOwnershipPct(),
                data.getRelationStrength(),
                data.getRiskWeight(),
                data.getConfidence(),
                data.getEvidenceSource(),
                data.getEvidenceRef(),
                data.getStatus(),
                jsonColumnMapper.objectNode(data.getMetadataJson()));
    }
}
