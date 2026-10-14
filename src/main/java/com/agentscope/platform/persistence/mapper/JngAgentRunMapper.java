package com.agentscope.platform.persistence.mapper;

import com.agentscope.platform.persistence.entity.JngAgentRunEntity;
import com.baomidou.mybatisplus.core.mapper.BaseMapper;

import org.apache.ibatis.annotations.Mapper;

import java.util.List;
import java.util.Map;

/** JngAgentRun 表的 XML Mapper；SQL 统一维护在同名 XML 中。 */
@Mapper
public interface JngAgentRunMapper extends BaseMapper<JngAgentRunEntity> {

    /** 执行 findRecent，参数通过预编译绑定。 */
    List<JngAgentRunEntity> findRecent(Map<String, ?> parameters);

    /** 执行 findById，参数通过预编译绑定。 */
    List<JngAgentRunEntity> findById(Map<String, ?> parameters);

    /** 执行 claimExecution，参数通过预编译绑定。 */
    int claimExecution(Map<String, ?> parameters);

    /** 执行 renewRunLease，参数通过预编译绑定。 */
    int renewRunLease(Map<String, ?> parameters);

    /** 执行 finishRun，参数通过预编译绑定。 */
    int finishRun(Map<String, ?> parameters);

    /** 执行 failRun，参数通过预编译绑定。 */
    int failRun(Map<String, ?> parameters);

    /** 执行 finishDebugRun，参数通过预编译绑定。 */
    int finishDebugRun(Map<String, ?> parameters);

    /** 执行 countCurrentExecution，参数通过预编译绑定。 */
    Integer countCurrentExecution(Map<String, ?> parameters);

    /** 执行 failExpiredRuns，参数通过预编译绑定。 */
    int failExpiredRuns(Map<String, ?> parameters);

    /** 执行 insertRun，参数通过预编译绑定。 */
    int insertRun(Map<String, ?> parameters);

    /** 执行 loadLatestRunErrors，参数通过预编译绑定。 */
    List<JngAgentRunEntity> loadLatestRunErrors(Map<String, ?> parameters);
}
