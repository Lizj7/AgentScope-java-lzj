package com.agentscope.platform.persistence.mapper;

import com.agentscope.platform.persistence.entity.BsgBankCreditFacilitySnapshotEntity;
import com.agentscope.platform.persistence.projection.BankCreditFacilityProjection;
import com.baomidou.mybatisplus.core.mapper.BaseMapper;

import org.apache.ibatis.annotations.Mapper;

import java.util.List;
import java.util.Map;

/** BsgBankCreditFacilitySnapshot 表的 XML Mapper；SQL 统一维护在同名 XML 中。 */
@Mapper
public interface BsgBankCreditFacilitySnapshotMapper
        extends BaseMapper<BsgBankCreditFacilitySnapshotEntity> {

    /** 执行 findFacilities，参数通过预编译绑定。 */
    List<BankCreditFacilityProjection> findFacilities(Map<String, ?> parameters);
}
