package com.agentscope.platform.persistence.mapper;

import com.agentscope.platform.persistence.entity.JngSkillBuilderMessageEntity;
import com.baomidou.mybatisplus.core.mapper.BaseMapper;

import org.apache.ibatis.annotations.Mapper;

import java.util.List;
import java.util.Map;

/** JngSkillBuilderMessage 表的 XML Mapper；SQL 统一维护在同名 XML 中。 */
@Mapper
public interface JngSkillBuilderMessageMapper extends BaseMapper<JngSkillBuilderMessageEntity> {

    /** 执行 nextSequence，参数通过预编译绑定。 */
    Integer nextSequence(Map<String, ?> parameters);

    /** 执行 insertMessage，参数通过预编译绑定。 */
    int insertMessage(Map<String, ?> parameters);

    /** 执行 loadContextMessages，参数通过预编译绑定。 */
    List<JngSkillBuilderMessageEntity> loadContextMessages(Map<String, ?> parameters);

    /** 执行 loadMessages，参数通过预编译绑定。 */
    List<JngSkillBuilderMessageEntity> loadMessages(Map<String, ?> parameters);
}
