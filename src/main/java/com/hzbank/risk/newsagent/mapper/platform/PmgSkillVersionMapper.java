package com.hzbank.risk.newsagent.mapper.platform;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.hzbank.risk.newsagent.entity.platform.PmgSkillVersionEntity;
import com.hzbank.risk.newsagent.mapper.platform.projection.PinnedSkillProjection;
import com.hzbank.risk.newsagent.mapper.platform.projection.SkillVersionBindingProjection;

import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.util.List;

/**
 * pmg_skill_version 表 Mapper：单表读写使用 MyBatis-Plus Wrapper，
 * 跨表 JOIN、聚合与子查询维护在同名 XML 中，禁止 Map 入参。
 */
@Mapper
public interface PmgSkillVersionMapper extends BaseMapper<PmgSkillVersionEntity> {

    /** 批量关联查询未删除的 SKILL 版本绑定信息（JOIN pmg_skill）。 */
    List<SkillVersionBindingProjection> findSkillVersionsByIds(
            @Param("versionIds") List<String> versionIds);

    /** 批量关联查询运行时固定的 SKILL 版本详情（JOIN pmg_skill）。 */
    List<PinnedSkillProjection> loadPinnedSkillsByVersionIds(@Param("ids") List<String> ids);

    /** 查询指定 SKILL 当前最大版本号（无版本时返回 0）。 */
    Integer findLatestVersionNumber(@Param("skillId") String skillId);

    /** 按 SKILL 类型查询意图识别 Prompt 正文（子查询）。 */
    String findPromptMarkdownBySkillType(@Param("skillType") String skillType);

    /** 按 SKILL 名称查询最新已发布版本的 Markdown 正文（供主智能体系统提示词热加载）。 */
    String findLatestPublishedMarkdownBySkillName(@Param("skillName") String skillName);
}
