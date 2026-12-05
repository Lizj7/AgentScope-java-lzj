package com.hzbank.risk.newsagent.mapper.platform;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.hzbank.risk.newsagent.entity.platform.JngSkillBuilderMessageEntity;

import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

/**
 * jng_skill_builder_message 表 Mapper：单表查询/插入使用 MyBatis-Plus Wrapper，
 * 聚合最大序号查询维护在同名 XML 中，禁止 Map 入参。
 */
@Mapper
public interface JngSkillBuilderMessageMapper extends BaseMapper<JngSkillBuilderMessageEntity> {

    /** 查询指定构建会话的最大消息序号（无记录时返回 0）。 */
    Integer findMaxSequenceNo(@Param("sessionId") String sessionId);
}
