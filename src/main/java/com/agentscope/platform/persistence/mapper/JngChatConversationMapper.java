package com.agentscope.platform.persistence.mapper;

import com.agentscope.platform.persistence.entity.JngChatConversationEntity;
import com.baomidou.mybatisplus.core.mapper.BaseMapper;

import org.apache.ibatis.annotations.Mapper;

import java.util.List;
import java.util.Map;

/** JngChatConversation 表的 XML Mapper；SQL 统一维护在同名 XML 中。 */
@Mapper
public interface JngChatConversationMapper extends BaseMapper<JngChatConversationEntity> {

    /** 执行 insertConversation，参数通过预编译绑定。 */
    int insertConversation(Map<String, ?> parameters);

    /** 执行 listConversations，参数通过预编译绑定。 */
    List<JngChatConversationEntity> listConversations(Map<String, ?> parameters);

    /** 执行 findConversation，参数通过预编译绑定。 */
    List<JngChatConversationEntity> findConversation(Map<String, ?> parameters);

    /** 执行 reserveConversation，参数通过预编译绑定。 */
    int reserveConversation(Map<String, ?> parameters);

    /** 执行 releaseConversation，参数通过预编译绑定。 */
    int releaseConversation(Map<String, ?> parameters);

    /** 执行 releaseFailedConversation，参数通过预编译绑定。 */
    int releaseFailedConversation(Map<String, ?> parameters);

    /** 执行 invalidateSummary，参数通过预编译绑定。 */
    int invalidateSummary(Map<String, ?> parameters);
}
