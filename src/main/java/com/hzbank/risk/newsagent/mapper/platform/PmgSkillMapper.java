package com.hzbank.risk.newsagent.mapper.platform;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.hzbank.risk.newsagent.entity.platform.PmgSkillEntity;

import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.util.List;

/**
 * pmg_skill 表 Mapper：单表读写使用 MyBatis-Plus Wrapper，
 * 悲观行锁（FOR UPDATE）查询维护在同名 XML 中，禁止 Map 入参。
 */
@Mapper
public interface PmgSkillMapper extends BaseMapper<PmgSkillEntity> {

    /** 按版本 ID 集合锁定其所属父级 SKILL（防止绑定与删除并发竞争）。 */
    List<String> lockSkillParentsByVersionIds(@Param("versionIds") List<String> versionIds);

    /** 按 SKILL ID 加行锁查询未删除记录。 */
    List<PmgSkillEntity> lockActiveSkillById(@Param("id") String id);
}
