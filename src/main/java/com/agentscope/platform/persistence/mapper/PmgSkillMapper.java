package com.agentscope.platform.persistence.mapper;

import com.agentscope.platform.persistence.entity.PmgSkillEntity;
import com.baomidou.mybatisplus.core.mapper.BaseMapper;

import org.apache.ibatis.annotations.Mapper;

import java.util.List;
import java.util.Map;

/** PmgSkill 表的 XML Mapper；SQL 统一维护在同名 XML 中。 */
@Mapper
public interface PmgSkillMapper extends BaseMapper<PmgSkillEntity> {

    /** 执行 lockSkillParents，参数通过预编译绑定。 */
    List<String> lockSkillParents(Map<String, ?> parameters);

    /** 执行 insertSkill，参数通过预编译绑定。 */
    int insertSkill(Map<String, ?> parameters);

    /** 执行 lockSkill，参数通过预编译绑定。 */
    List<PmgSkillEntity> lockSkill(Map<String, ?> parameters);

    /** 执行 publishVersion，参数通过预编译绑定。 */
    int publishVersion(Map<String, ?> parameters);

    /** 执行 softDeleteSkill，参数通过预编译绑定。 */
    int softDeleteSkill(Map<String, ?> parameters);

    /** 执行 updateLatestVersion，参数通过预编译绑定。 */
    int updateLatestVersion(Map<String, ?> parameters);

    /** 执行 findAll，参数通过预编译绑定。 */
    List<PmgSkillEntity> findAll(Map<String, ?> parameters);

    /** 执行 findById，参数通过预编译绑定。 */
    List<PmgSkillEntity> findById(Map<String, ?> parameters);
}
