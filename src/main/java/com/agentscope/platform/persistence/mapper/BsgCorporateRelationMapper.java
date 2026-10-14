package com.agentscope.platform.persistence.mapper;

import com.agentscope.platform.persistence.entity.BsgCorporateRelationEntity;
import com.baomidou.mybatisplus.core.mapper.BaseMapper;

import org.apache.ibatis.annotations.Mapper;

import java.util.List;
import java.util.Map;

/** BsgCorporateRelation 表的 XML Mapper；SQL 统一维护在同名 XML 中。 */
@Mapper
public interface BsgCorporateRelationMapper extends BaseMapper<BsgCorporateRelationEntity> {

    /** 执行 findAllActive，参数通过预编译绑定。 */
    List<BsgCorporateRelationEntity> findAllActive(Map<String, ?> parameters);
}
