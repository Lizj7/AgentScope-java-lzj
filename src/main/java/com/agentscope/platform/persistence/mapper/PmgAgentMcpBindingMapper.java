package com.agentscope.platform.persistence.mapper;

import com.agentscope.platform.persistence.entity.PmgAgentMcpBindingEntity;
import com.agentscope.platform.persistence.projection.AgentMcpBindingProjection;
import com.baomidou.mybatisplus.core.mapper.BaseMapper;

import org.apache.ibatis.annotations.Mapper;

import java.util.List;
import java.util.Map;

/** PmgAgentMcpBinding 表的 XML Mapper；SQL 统一维护在同名 XML 中。 */
@Mapper
public interface PmgAgentMcpBindingMapper extends BaseMapper<PmgAgentMcpBindingEntity> {

    /** 执行 deleteMcpBindings，参数通过预编译绑定。 */
    int deleteMcpBindings(Map<String, ?> parameters);

    /** 执行 insertMcpBinding，参数通过预编译绑定。 */
    int insertMcpBinding(Map<String, ?> parameters);

    /** 执行 loadMcpBindings，参数通过预编译绑定。 */
    List<AgentMcpBindingProjection> loadMcpBindings(Map<String, ?> parameters);

    /** 执行 loadCurrentMcps，参数通过预编译绑定。 */
    List<PmgAgentMcpBindingEntity> loadCurrentMcps(Map<String, ?> parameters);
}
