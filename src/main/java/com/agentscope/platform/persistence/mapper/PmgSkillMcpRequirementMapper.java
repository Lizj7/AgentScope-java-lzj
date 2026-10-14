package com.agentscope.platform.persistence.mapper;

import com.agentscope.platform.persistence.entity.PmgSkillMcpRequirementEntity;
import com.agentscope.platform.persistence.projection.SkillMcpDependencyProjection;
import com.agentscope.platform.persistence.projection.SkillMcpRequirementProjection;
import com.baomidou.mybatisplus.core.mapper.BaseMapper;

import org.apache.ibatis.annotations.Mapper;

import java.util.List;
import java.util.Map;

/** PmgSkillMcpRequirement 表的 XML Mapper；SQL 统一维护在同名 XML 中。 */
@Mapper
public interface PmgSkillMcpRequirementMapper extends BaseMapper<PmgSkillMcpRequirementEntity> {

    /** 执行 findRequiredMcpDependencies，参数通过预编译绑定。 */
    List<SkillMcpDependencyProjection> findRequiredMcpDependencies(Map<String, ?> parameters);

    /** 执行 deleteRequirements，参数通过预编译绑定。 */
    int deleteRequirements(Map<String, ?> parameters);

    /** 执行 insertRequirement，参数通过预编译绑定。 */
    int insertRequirement(Map<String, ?> parameters);

    /** 执行 loadRequirements，参数通过预编译绑定。 */
    List<SkillMcpRequirementProjection> loadRequirements(Map<String, ?> parameters);
}
