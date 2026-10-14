package com.agentscope.platform.persistence.mapper;

import com.agentscope.platform.persistence.entity.PmgAgentSkillBindingEntity;
import com.agentscope.platform.persistence.projection.AgentSkillBindingProjection;
import com.baomidou.mybatisplus.core.mapper.BaseMapper;

import org.apache.ibatis.annotations.Mapper;

import java.util.List;
import java.util.Map;

/** PmgAgentSkillBinding 表的 XML Mapper；SQL 统一维护在同名 XML 中。 */
@Mapper
public interface PmgAgentSkillBindingMapper extends BaseMapper<PmgAgentSkillBindingEntity> {

    /** 执行 deleteSkillBindings，参数通过预编译绑定。 */
    int deleteSkillBindings(Map<String, ?> parameters);

    /** 执行 insertSkillBinding，参数通过预编译绑定。 */
    int insertSkillBinding(Map<String, ?> parameters);

    /** 执行 loadSkillBindings，参数通过预编译绑定。 */
    List<AgentSkillBindingProjection> loadSkillBindings(Map<String, ?> parameters);

    /** 执行 loadBoundSkillVersionIds，参数通过预编译绑定。 */
    List<String> loadBoundSkillVersionIds(Map<String, ?> parameters);

    /** 执行 loadSkillBindingRoles，参数通过预编译绑定。 */
    List<PmgAgentSkillBindingEntity> loadSkillBindingRoles(Map<String, ?> parameters);

    /** 执行 boundAgentNames，参数通过预编译绑定。 */
    List<String> boundAgentNames(Map<String, ?> parameters);
}
