package com.agentscope.platform.persistence.mapper;

import com.agentscope.platform.persistence.entity.JngAgentStageResultEntity;
import com.baomidou.mybatisplus.core.mapper.BaseMapper;

import org.apache.ibatis.annotations.Mapper;

import java.util.List;
import java.util.Map;

/** JngAgentStageResult 表的 XML Mapper；SQL 统一维护在同名 XML 中。 */
@Mapper
public interface JngAgentStageResultMapper extends BaseMapper<JngAgentStageResultEntity> {

    /** 执行 insertStageResult，参数通过预编译绑定。 */
    int insertStageResult(Map<String, ?> parameters);

    /** 执行 nextStageSequence，参数通过预编译绑定。 */
    Integer nextStageSequence(Map<String, ?> parameters);

    /** 执行 loadStageResults，参数通过预编译绑定。 */
    List<JngAgentStageResultEntity> loadStageResults(Map<String, ?> parameters);
}
