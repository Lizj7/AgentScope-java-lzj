package com.hzbank.risk.newsagent.mapper.platform;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.hzbank.risk.newsagent.entity.platform.JngAgentRunEventEntity;

import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.util.List;

/**
 * jng_agent_run_event 表 Mapper：单表插入使用 MyBatis-Plus BaseMapper，
 * 聚合序号、子查询最新 run 事件与按会话级联清理维护在同名 XML 中，禁止 Map 入参。
 */
@Mapper
public interface JngAgentRunEventMapper extends BaseMapper<JngAgentRunEventEntity> {

    /** 查询指定 run 的下一条事件序号。 */
    Integer findNextEventSequence(@Param("runId") String runId);

    /** 查询指定会话最新一笔 run 的完整过程事件流。 */
    List<JngAgentRunEventEntity> loadLatestRunEventsBySessionId(
            @Param("sessionId") String sessionId);

    /** 按运行时间与事件顺序读取有效会话时间线，过滤工具大载荷并限制返回行数。 */
    List<JngAgentRunEventEntity> loadSessionTimelineEvents(
            @Param("sessionId") String sessionId,
            @Param("eventTypes") List<String> eventTypes,
            @Param("maxEvents") int maxEvents);

    /** 分批查询超过保留天数的过期会话 ID 列表。 */
    List<String> selectExpiredSessionIds(
            @Param("retentionDays") int retentionDays,
            @Param("offset") int offset,
            @Param("batchSize") int batchSize);

    /** 按会话 ID 集合批量删除关联运行事件。 */
    int deleteBySessionIds(@Param("sessionIds") List<String> sessionIds);
}
