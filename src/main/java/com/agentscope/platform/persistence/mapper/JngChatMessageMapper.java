package com.agentscope.platform.persistence.mapper;

import com.agentscope.platform.persistence.entity.JngChatMessageEntity;
import com.baomidou.mybatisplus.core.mapper.BaseMapper;

import org.apache.ibatis.annotations.Mapper;

import java.util.List;
import java.util.Map;

/** JngChatMessage 表的 XML Mapper；SQL 统一维护在同名 XML 中。 */
@Mapper
public interface JngChatMessageMapper extends BaseMapper<JngChatMessageEntity> {

    /** 执行 listMessages，参数通过预编译绑定。 */
    List<JngChatMessageEntity> listMessages(Map<String, ?> parameters);

    /** 执行 retryUserMessage，参数通过预编译绑定。 */
    int retryUserMessage(Map<String, ?> parameters);

    /** 执行 retryAssistantMessage，参数通过预编译绑定。 */
    int retryAssistantMessage(Map<String, ?> parameters);

    /** 执行 finishAssistantMessage，参数通过预编译绑定。 */
    int finishAssistantMessage(Map<String, ?> parameters);

    /** 执行 finishUserMessage，参数通过预编译绑定。 */
    int finishUserMessage(Map<String, ?> parameters);

    /** 执行 failMessages，参数通过预编译绑定。 */
    int failMessages(Map<String, ?> parameters);

    /** 执行 savePartialMessage，参数通过预编译绑定。 */
    int savePartialMessage(Map<String, ?> parameters);

    /** 执行 updateTaskMessage，参数通过预编译绑定。 */
    int updateTaskMessage(Map<String, ?> parameters);

    /** 执行 insertMessage，参数通过预编译绑定。 */
    int insertMessage(Map<String, ?> parameters);
}
