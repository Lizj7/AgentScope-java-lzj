package com.agentscope.platform.persistence.mapper;

import com.agentscope.platform.persistence.entity.JngAgentSessionEntity;
import com.agentscope.platform.persistence.projection.AgentSessionSummaryProjection;
import com.agentscope.platform.persistence.projection.IncompleteSessionProjection;
import com.baomidou.mybatisplus.core.mapper.BaseMapper;

import org.apache.ibatis.annotations.Mapper;

import java.util.List;
import java.util.Map;

/** JngAgentSession 表的 XML Mapper；SQL 统一维护在同名 XML 中。 */
@Mapper
public interface JngAgentSessionMapper extends BaseMapper<JngAgentSessionEntity> {

    /** 执行 findIncompleteSessions，参数通过预编译绑定。 */
    List<IncompleteSessionProjection> findIncompleteSessions(Map<String, ?> parameters);

    /** 执行 findPinnedSkills，参数通过预编译绑定。 */
    List<JngAgentSessionEntity> findPinnedSkills(Map<String, ?> parameters);

    /** 执行 renewSessionLease，参数通过预编译绑定。 */
    int renewSessionLease(Map<String, ?> parameters);

    /** 执行 updateStage，参数通过预编译绑定。 */
    int updateStage(Map<String, ?> parameters);

    /** 执行 markInteractionApplied，参数通过预编译绑定。 */
    int markInteractionApplied(Map<String, ?> parameters);

    /** 执行 finishSession，参数通过预编译绑定。 */
    int finishSession(Map<String, ?> parameters);

    /** 执行 failSession，参数通过预编译绑定。 */
    int failSession(Map<String, ?> parameters);

    /** 执行 saveHumanState，参数通过预编译绑定。 */
    int saveHumanState(Map<String, ?> parameters);

    /** 执行 saveHumanSession，参数通过预编译绑定。 */
    int saveHumanSession(Map<String, ?> parameters);

    /** 执行 lockSessionId，参数通过预编译绑定。 */
    List<String> lockSessionId(Map<String, ?> parameters);

    /** 执行 failExpiredSessions，参数通过预编译绑定。 */
    int failExpiredSessions(Map<String, ?> parameters);

    /** 执行 insertSession，参数通过预编译绑定。 */
    int insertSession(Map<String, ?> parameters);

    /** 执行 lockSession，参数通过预编译绑定。 */
    List<JngAgentSessionEntity> lockSession(Map<String, ?> parameters);

    /** 执行 markSessionRunning，参数通过预编译绑定。 */
    int markSessionRunning(Map<String, ?> parameters);

    /** 执行 resumeRun，参数通过预编译绑定。 */
    int resumeRun(Map<String, ?> parameters);

    /** 执行 findRecent，参数通过预编译绑定。 */
    List<AgentSessionSummaryProjection> findRecent(Map<String, ?> parameters);

    /** 执行 findById，参数通过预编译绑定。 */
    List<AgentSessionSummaryProjection> findById(Map<String, ?> parameters);
}
