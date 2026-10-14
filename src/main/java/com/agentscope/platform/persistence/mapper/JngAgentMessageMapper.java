package com.agentscope.platform.persistence.mapper;

import com.agentscope.platform.persistence.entity.JngAgentMessageEntity;
import com.baomidou.mybatisplus.core.mapper.BaseMapper;

import org.apache.ibatis.annotations.Mapper;

import java.util.List;
import java.util.Map;

/** JngAgentMessage 表的 XML Mapper；SQL 统一维护在同名 XML 中。 */
@Mapper
public interface JngAgentMessageMapper extends BaseMapper<JngAgentMessageEntity> {

    /** 执行 nextMessageSequence，参数通过预编译绑定。 */
    Integer nextMessageSequence(Map<String, ?> parameters);

    /** 执行 insertMessage，参数通过预编译绑定。 */
    int insertMessage(Map<String, ?> parameters);

    /** 执行 loadMessages，参数通过预编译绑定。 */
    List<JngAgentMessageEntity> loadMessages(Map<String, ?> parameters);
}
