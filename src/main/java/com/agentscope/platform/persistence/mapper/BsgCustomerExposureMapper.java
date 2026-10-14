package com.agentscope.platform.persistence.mapper;

import com.agentscope.platform.persistence.entity.BsgCustomerExposureEntity;
import com.baomidou.mybatisplus.core.mapper.BaseMapper;

import org.apache.ibatis.annotations.Mapper;

import java.util.List;
import java.util.Map;

/** BsgCustomerExposure 表的 XML Mapper；SQL 统一维护在同名 XML 中。 */
@Mapper
public interface BsgCustomerExposureMapper extends BaseMapper<BsgCustomerExposureEntity> {

    /** 执行 findAllActive，参数通过预编译绑定。 */
    List<BsgCustomerExposureEntity> findAllActive(Map<String, ?> parameters);
}
