package com.hzbank.risk.newsagent.mapper.platform;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.hzbank.risk.newsagent.entity.platform.PmgAgentEntity;

import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.util.List;

/**
 * pmg_agent 表 Mapper：单表简单读写由 MyBatis-Plus Wrapper 完成，
 * 仅悲观行锁（FOR UPDATE）维护在同名 XML 中，禁止 Map 入参。
 */
@Mapper
public interface PmgAgentMapper extends BaseMapper<PmgAgentEntity> {

    /** 按智能体 ID 加行锁（FOR UPDATE）校验存在性。 */
    List<PmgAgentEntity> lockAgentById(@Param("id") String id);
}
