package com.agentscope.platform.persistence.mapper;

import com.agentscope.platform.persistence.entity.PmgSkillVersionEntity;
import com.agentscope.platform.persistence.projection.PinnedSkillProjection;
import com.agentscope.platform.persistence.projection.SkillVersionBindingProjection;
import com.baomidou.mybatisplus.core.mapper.BaseMapper;

import org.apache.ibatis.annotations.Mapper;

import java.util.List;
import java.util.Map;

/** PmgSkillVersion 表的 XML Mapper；SQL 统一维护在同名 XML 中。 */
@Mapper
public interface PmgSkillVersionMapper extends BaseMapper<PmgSkillVersionEntity> {

    /** 执行 findSkillVersions，参数通过预编译绑定。 */
    List<SkillVersionBindingProjection> findSkillVersions(Map<String, ?> parameters);

    /** 执行 loadSkills，参数通过预编译绑定。 */
    List<PinnedSkillProjection> loadSkills(Map<String, ?> parameters);

    /** 执行 latestVersionNumber，参数通过预编译绑定。 */
    Integer latestVersionNumber(Map<String, ?> parameters);

    /** 执行 countVersion，参数通过预编译绑定。 */
    Integer countVersion(Map<String, ?> parameters);

    /** 执行 softDeleteVersions，参数通过预编译绑定。 */
    int softDeleteVersions(Map<String, ?> parameters);

    /** 执行 softDeleteVersion，参数通过预编译绑定。 */
    int softDeleteVersion(Map<String, ?> parameters);

    /** 执行 latestPublishedVersion，参数通过预编译绑定。 */
    List<String> latestPublishedVersion(Map<String, ?> parameters);

    /** 执行 insertVersionRow，参数通过预编译绑定。 */
    int insertVersionRow(Map<String, ?> parameters);

    /** 执行 loadVersions，参数通过预编译绑定。 */
    List<PmgSkillVersionEntity> loadVersions(Map<String, ?> parameters);
}
