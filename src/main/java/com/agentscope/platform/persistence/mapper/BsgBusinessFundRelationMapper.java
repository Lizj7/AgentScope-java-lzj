package com.agentscope.platform.persistence.mapper;

import com.agentscope.platform.persistence.entity.BsgBusinessFundRelationEntity;
import com.baomidou.mybatisplus.core.mapper.BaseMapper;

import org.apache.ibatis.annotations.Mapper;

import java.util.List;
import java.util.Map;

/** BsgBusinessFundRelation 表的 XML Mapper；SQL 统一维护在同名 XML 中。 */
@Mapper
public interface BsgBusinessFundRelationMapper extends BaseMapper<BsgBusinessFundRelationEntity> {

    /** 执行 findAllActive，参数通过预编译绑定。 */
    List<BsgBusinessFundRelationEntity> findAllActive(Map<String, ?> parameters);
}
