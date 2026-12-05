package com.hzbank.risk.newsagent.mapper.platform;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.hzbank.risk.newsagent.entity.platform.JngChatMessageEntity;
import com.hzbank.risk.newsagent.mapper.platform.projection.LatestTaskTitleProjection;
import com.hzbank.risk.newsagent.mapper.platform.projection.PatrolCustomerUidTitleProjection;

import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.util.List;

/**
 * jng_chat_message 表 Mapper：单表简单读写由 MyBatis-Plus Wrapper 完成，
 * 仅跨表 JOIN 查询维护在同名 XML 中，禁止 Map 入参。
 */
@Mapper
public interface JngChatMessageMapper extends BaseMapper<JngChatMessageEntity> {

    /** 查询会话下所有成功智能体任务产出的排查名单 uid 与所属任务 title 的去重组合。 */
    List<PatrolCustomerUidTitleProjection> listPatrolCustomerUids(
            @Param("conversationId") String conversationId);

    /** 查询会话下最新一笔成功智能体任务的标题与完成时间（用于消息推送通知）。 */
    LatestTaskTitleProjection findLatestSucceededTask(
            @Param("conversationId") String conversationId);
}
