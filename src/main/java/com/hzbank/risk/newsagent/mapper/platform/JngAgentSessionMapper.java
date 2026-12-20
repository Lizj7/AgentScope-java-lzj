package com.hzbank.risk.newsagent.mapper.platform;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.hzbank.risk.newsagent.entity.platform.JngAgentSessionEntity;
import com.hzbank.risk.newsagent.mapper.platform.projection.AgentSessionSummaryProjection;
import com.hzbank.risk.newsagent.mapper.platform.projection.ExpiredSessionProjection;
import com.hzbank.risk.newsagent.mapper.platform.projection.IncompleteSessionProjection;
import com.hzbank.risk.newsagent.mapper.platform.projection.SessionStartProjection;

import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.time.LocalDateTime;
import java.util.List;

/**
 * jng_agent_session 表 Mapper：单表简单读写使用 MyBatis-Plus Wrapper，
 * 含悲观行锁（FOR UPDATE）、JSON_EXTRACT 与相关子查询的复杂语句维护在同名 XML 中，禁止 Map 入参。
 */
@Mapper
public interface JngAgentSessionMapper extends BaseMapper<JngAgentSessionEntity> {

    /** 扫描所有未终态会话及其检查点与待审交互统计（切流就绪检查）。 */
    List<IncompleteSessionProjection> findIncompleteSessions();

    /** 仅锁定会话行 ID（FOR UPDATE），用于串行化状态变更。 */
    List<String> lockSessionId(@Param("id") String id);

    /** 按会话 ID 加行锁（FOR UPDATE）查询完整恢复上下文。 */
    List<JngAgentSessionEntity> lockSessionById(@Param("id") String id);

    /** 查询租约超时的 Java 运行时 running 会话 ID 与沙箱 ID，用于故障恢复时远程销毁孤儿沙箱。 */
    List<ExpiredSessionProjection> findExpiredRunningSessions(
            @Param("leaseSeconds") int leaseSeconds);

    /** 将租约超时的 Java 运行时 running 会话批量标记为失败并清空 sandbox_id。 */
    int failExpiredSessions(@Param("leaseSeconds") int leaseSeconds);

    /** 原子认领排队会话，恢复或重试时沿用首次启动时间。 */
    int promoteQueuedToRunning(@Param("sessionId") String sessionId, @Param("now") LocalDateTime now);

    /** 原子退回排队，仅首次调度失败时清除启动时间，已认领执行权时一并清除沙箱。 */
    int revertRunningToQueued(
            @Param("sessionId") String sessionId,
            @Param("now") LocalDateTime now,
            @Param("clearSandbox") boolean clearSandbox);

    /** 按看板会话批量查询经历史运行校正的首次启动时间。 */
    List<SessionStartProjection> findSessionStarts(@Param("sessionIds") List<String> sessionIds);

    /** 查询当前操作员最近 100 条会话摘要（含最新一笔 run 的 model_name）。 */
    List<AgentSessionSummaryProjection> findRecentSummaries(@Param("operNo") String operNo);

    /** 按 ID 查询会话摘要（支持按 operNo 防越权过滤，含最新一笔 run 的 model_name）。 */
    List<AgentSessionSummaryProjection> findSummaryById(
            @Param("id") String id, @Param("operNo") String operNo);

    /** 分批查询超过保留天数的过期会话 ID 列表（数据清理任务用）。 */
    List<String> selectExpiredSessionIds(
            @Param("retentionDays") int retentionDays,
            @Param("offset") int offset,
            @Param("batchSize") int batchSize);
}
