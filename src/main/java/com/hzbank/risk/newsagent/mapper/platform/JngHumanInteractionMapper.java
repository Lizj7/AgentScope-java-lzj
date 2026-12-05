package com.hzbank.risk.newsagent.mapper.platform;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.hzbank.risk.newsagent.entity.platform.JngHumanInteractionEntity;

import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.util.List;

/**
 * jng_human_interaction 表 Mapper：单表读写使用 MyBatis-Plus Wrapper，
 * 悲观行锁（FOR UPDATE）维护在同名 XML 中，禁止 Map 入参。
 */
@Mapper
public interface JngHumanInteractionMapper extends BaseMapper<JngHumanInteractionEntity> {

    /** 按人工交互 ID 加行锁（FOR UPDATE）查询。 */
    List<JngHumanInteractionEntity> lockInteractionById(@Param("id") String id);
}
