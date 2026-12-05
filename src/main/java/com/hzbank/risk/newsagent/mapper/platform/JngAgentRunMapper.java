package com.hzbank.risk.newsagent.mapper.platform;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.hzbank.risk.newsagent.entity.platform.JngAgentRunEntity;

import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

/**
 * jng_agent_run 表 Mapper：单表简单读写使用 MyBatis-Plus Wrapper，
 * 含跨表 EXISTS / JOIN / JSON_EXTRACT 的复杂操作维护在同名 XML 中，禁止 Map 入参。
 */
@Mapper
public interface JngAgentRunMapper extends BaseMapper<JngAgentRunEntity> {

    /** 原子认领 queued 状态的 run 执行权（要求关联 session 仍为 running）。 */
    int claimExecution(@Param("runId") String runId, @Param("sessionId") String sessionId);

    /** 校验指定 run 与所属 session 是否均仍处于当前活跃 running 状态。 */
    Integer countCurrentExecution(
            @Param("runId") String runId, @Param("sessionId") String sessionId);

    /** 将租约超时的 Java 运行时 run 批量标记为失败。 */
    int failExpiredRuns(@Param("leaseSeconds") int leaseSeconds, @Param("error") String error);

    /** 查询指定会话下最新一笔 run 的 ID（消息推送留痕用）。 */
    String findLatestRunIdBySessionId(@Param("sessionId") String sessionId);
}
