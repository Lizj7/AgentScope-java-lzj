package com.agentscope.platform.persistence.repository;

import com.agentscope.platform.mcp.exposure.RiskExposureModels.RiskExposure;
import com.agentscope.platform.persistence.entity.BsgCustomerExposureEntity;
import com.agentscope.platform.persistence.mapper.BsgCustomerExposureMapper;
import com.agentscope.platform.persistence.support.JsonColumnMapper;

import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Map;

/** RiskExposureRepository 持久层聚合适配器，协调 Mapper 结果与业务对象转换。 */
@Repository
@lombok.RequiredArgsConstructor
public class RiskExposureRepository {

    private final BsgCustomerExposureMapper bsgCustomerExposureMapper;

    private final JsonColumnMapper jsonColumnMapper;

    /** 查询并返回匹配的业务数据。 */
    public List<RiskExposure> findAllActive() {
        return bsgCustomerExposureMapper.findAllActive(Map.of()).stream()
                .map(this::mapExposure)
                .toList();
    }

    /** 将类型化持久对象转换为业务视图。 */
    private RiskExposure mapExposure(BsgCustomerExposureEntity data) {
        java.time.LocalDate maturityDate = data.getMaturityDate();
        return new RiskExposure(
                data.getId(),
                data.getOwnerCustomerCode(),
                data.getOwnerCustomerName(),
                data.getCounterpartyCustomerCode(),
                data.getCounterpartyCustomerName(),
                data.getExposureType(),
                data.getInstrumentType(),
                data.getCurrency(),
                data.getExposureAmount(),
                data.getUtilizedAmount(),
                data.getSecuredAmount(),
                data.getOverdueAmount(),
                data.getProvisionAmount(),
                data.getDaysPastDue(),
                maturityDate,
                data.getRiskClassification(),
                data.getCollateralType(),
                data.getConfidence(),
                data.getEvidenceSource(),
                data.getEvidenceRef(),
                data.getAsOfDate(),
                jsonColumnMapper
                        .objectNode(data.getMetadataJson())
                        .path("is_simulated")
                        .asBoolean(false));
    }
}
