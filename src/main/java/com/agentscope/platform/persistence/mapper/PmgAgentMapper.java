package com.agentscope.platform.persistence.mapper;

import com.agentscope.platform.persistence.entity.PmgAgentEntity;
import com.baomidou.mybatisplus.core.mapper.BaseMapper;

import org.apache.ibatis.annotations.Mapper;

import java.util.List;
import java.util.Map;

/** PmgAgent 表的 XML Mapper；SQL 统一维护在同名 XML 中。 */
@Mapper
public interface PmgAgentMapper extends BaseMapper<PmgAgentEntity> {

    /** 执行 lockAgent，参数通过预编译绑定。 */
    List<PmgAgentEntity> lockAgent(Map<String, ?> parameters);

    /** 执行 insertAgent，参数通过预编译绑定。 */
    int insertAgent(Map<String, ?> parameters);

    /** 执行 updateAgent，参数通过预编译绑定。 */
    int updateAgent(Map<String, ?> parameters);

    /** 执行 findAll，参数通过预编译绑定。 */
    List<PmgAgentEntity> findAll(Map<String, ?> parameters);

    /** 执行 findById，参数通过预编译绑定。 */
    List<PmgAgentEntity> findById(Map<String, ?> parameters);

    /** 执行 findCurrentAgent，参数通过预编译绑定。 */
    List<PmgAgentEntity> findCurrentAgent(Map<String, ?> parameters);

    /** 执行 loadLegacyPinnedAgent，参数通过预编译绑定。 */
    List<PmgAgentEntity> loadLegacyPinnedAgent(Map<String, ?> parameters);
}
