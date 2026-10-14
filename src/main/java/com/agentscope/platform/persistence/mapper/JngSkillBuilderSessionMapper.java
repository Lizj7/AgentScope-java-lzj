package com.agentscope.platform.persistence.mapper;

import com.agentscope.platform.persistence.entity.JngSkillBuilderSessionEntity;
import com.baomidou.mybatisplus.core.mapper.BaseMapper;

import org.apache.ibatis.annotations.Mapper;

import java.util.List;
import java.util.Map;

/** JngSkillBuilderSession 表的 XML Mapper；SQL 统一维护在同名 XML 中。 */
@Mapper
public interface JngSkillBuilderSessionMapper extends BaseMapper<JngSkillBuilderSessionEntity> {

    /** 执行 insertSession，参数通过预编译绑定。 */
    int insertSession(Map<String, ?> parameters);

    /** 执行 lockContext，参数通过预编译绑定。 */
    List<JngSkillBuilderSessionEntity> lockContext(Map<String, ?> parameters);

    /** 执行 applyTurn，参数通过预编译绑定。 */
    int applyTurn(Map<String, ?> parameters);

    /** 执行 updateDraft，参数通过预编译绑定。 */
    int updateDraft(Map<String, ?> parameters);

    /** 执行 markPublished，参数通过预编译绑定。 */
    int markPublished(Map<String, ?> parameters);

    /** 执行 findRecent，参数通过预编译绑定。 */
    List<JngSkillBuilderSessionEntity> findRecent(Map<String, ?> parameters);

    /** 执行 findById，参数通过预编译绑定。 */
    List<JngSkillBuilderSessionEntity> findById(Map<String, ?> parameters);
}
