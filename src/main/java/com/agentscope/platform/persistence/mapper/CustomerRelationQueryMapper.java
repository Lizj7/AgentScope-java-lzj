package com.agentscope.platform.persistence.mapper;

import com.agentscope.platform.persistence.projection.CustomerRelationProjection;

import org.apache.ibatis.annotations.Mapper;

import java.util.List;
import java.util.Map;

/** 跨表查询或连接检查的 XML Mapper；SQL 统一维护在同名 XML 中。 */
@Mapper
public interface CustomerRelationQueryMapper {

    /** 执行 findActive，参数通过预编译绑定。 */
    List<CustomerRelationProjection> findActive(Map<String, ?> parameters);

    /** 执行 findActiveByKeyword，参数通过预编译绑定。 */
    List<CustomerRelationProjection> findActiveByKeyword(Map<String, ?> parameters);
}
