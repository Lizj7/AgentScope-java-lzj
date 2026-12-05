package com.hzbank.risk.newsagent.mapper.platform;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.hzbank.risk.newsagent.entity.platform.JngAgentMessageEntity;

import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

/**
 * jng_agent_message 表 Mapper：单表插入与批量查询使用 MyBatis-Plus Wrapper，
 * 聚合下一序号查询维护在同名 XML 中，禁止 Map 入参。
 */
@Mapper
public interface JngAgentMessageMapper extends BaseMapper<JngAgentMessageEntity> {

    /** 查询指定智能体会话的下一条消息序号（COALESCE(MAX(sequence_no), 0) + 1）。 */
    Integer findNextMessageSequence(@Param("sessionId") String sessionId);
}
