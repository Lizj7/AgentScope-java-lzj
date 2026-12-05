package com.hzbank.risk.newsagent.mapper.platform;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.hzbank.risk.newsagent.entity.platform.JngAgentStageResultEntity;

import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

/**
 * jng_agent_stage_result 表 Mapper：单表插入与批量查询使用 MyBatis-Plus Wrapper，
 * 聚合下一序号查询维护在同名 XML 中，禁止 Map 入参。
 */
@Mapper
public interface JngAgentStageResultMapper extends BaseMapper<JngAgentStageResultEntity> {

    /** 查询指定智能体会话的下一个阶段产物序号。 */
    Integer findNextStageSequence(@Param("sessionId") String sessionId);
}
