package com.agentscope.platform.persistence.mapper;

import com.agentscope.platform.persistence.entity.JngAgentRunEventEntity;
import com.baomidou.mybatisplus.core.mapper.BaseMapper;

import org.apache.ibatis.annotations.Mapper;

import java.util.List;
import java.util.Map;

/** JngAgentRunEvent 表的 XML Mapper；SQL 统一维护在同名 XML 中。 */
@Mapper
public interface JngAgentRunEventMapper extends BaseMapper<JngAgentRunEventEntity> {

    /** 执行 insertEvent，参数通过预编译绑定。 */
    int insertEvent(Map<String, ?> parameters);

    /** 执行 nextEventSequence，参数通过预编译绑定。 */
    Integer nextEventSequence(Map<String, ?> parameters);

    /** 执行 loadEvents，参数通过预编译绑定。 */
    List<JngAgentRunEventEntity> loadEvents(Map<String, ?> parameters);
}
