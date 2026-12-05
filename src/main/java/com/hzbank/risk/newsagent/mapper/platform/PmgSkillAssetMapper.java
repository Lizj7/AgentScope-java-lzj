package com.hzbank.risk.newsagent.mapper.platform;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.hzbank.risk.newsagent.entity.platform.PmgSkillAssetEntity;

import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.util.List;

/**
 * pmg_skill_asset 表 Mapper：单表读写使用 MyBatis-Plus Wrapper，
 * 带子查询的最新版本资产查询维护在同名 XML 中，禁止 Map 入参。
 */
@Mapper
public interface PmgSkillAssetMapper extends BaseMapper<PmgSkillAssetEntity> {

    /** 查询指定 SKILL 最新非删除版本的全部附件资产。 */
    List<PmgSkillAssetEntity> loadLatestVersionAssets(@Param("skillId") String skillId);
}
