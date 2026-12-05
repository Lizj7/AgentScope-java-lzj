package com.hzbank.risk.newsagent.mapper.platform;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.hzbank.risk.newsagent.entity.platform.JngChatConversationEntity;

import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.time.LocalDateTime;
import java.util.List;

/**
 * jng_chat_conversation 表 Mapper：简单单表操作使用 MyBatis-Plus Wrapper，
 * 仅含行锁（FOR UPDATE）与条件 CASE 的复杂语句维护在同名 XML 中，禁止 Map 入参。
 */
@Mapper
public interface JngChatConversationMapper extends BaseMapper<JngChatConversationEntity> {

    /** 查询单条会话（支持按操作员过滤及悲观行锁 FOR UPDATE）。 */
    List<JngChatConversationEntity> findConversation(
            @Param("id") String id,
            @Param("operNo") String operNo,
            @Param("lock") boolean lock);

    /** 预占会话活跃请求（仅当标题仍为默认值“新对话”时更新标题）。 */
    int reserveConversation(
            @Param("id") String id,
            @Param("requestId") String requestId,
            @Param("modelName") String modelName,
            @Param("activeSince") LocalDateTime activeSince,
            @Param("title") String title);

    /** 当任务结果更新涉及已摘要的历史序号时，使旧摘要失效。 */
    int invalidateSummary(
            @Param("id") String id,
            @Param("sequenceNo") int sequenceNo);

    /** 按会话 ID 查询发起人操作员编号（消息推送接收人）。 */
    String findOperNoById(@Param("id") String id);
}
