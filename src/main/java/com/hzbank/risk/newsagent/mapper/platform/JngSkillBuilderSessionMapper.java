package com.hzbank.risk.newsagent.mapper.platform;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.hzbank.risk.newsagent.entity.platform.JngSkillBuilderSessionEntity;

import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.util.List;

/**
 * jng_skill_builder_session 表 Mapper：单表读写使用 MyBatis-Plus Wrapper，
 * 仅悲观行锁查询维护在同名 XML 中，禁止 Map 入参。
 */
@Mapper
public interface JngSkillBuilderSessionMapper extends BaseMapper<JngSkillBuilderSessionEntity> {

    /** 按会话 ID 加行锁（FOR UPDATE）查询构建上下文。 */
    List<JngSkillBuilderSessionEntity> lockContextById(@Param("id") String id);
}
