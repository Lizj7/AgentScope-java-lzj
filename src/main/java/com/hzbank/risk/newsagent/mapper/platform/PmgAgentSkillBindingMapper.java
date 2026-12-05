package com.hzbank.risk.newsagent.mapper.platform;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.hzbank.risk.newsagent.entity.platform.PmgAgentSkillBindingEntity;
import com.hzbank.risk.newsagent.mapper.platform.projection.AgentSkillBindingProjection;

import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.util.List;

/**
 * pmg_agent_skill_binding 表 Mapper：单表读写使用 MyBatis-Plus Wrapper，
 * 跨表 JOIN 及 CASE 排序查询维护在同名 XML 中，禁止 Map 入参。
 */
@Mapper
public interface PmgAgentSkillBindingMapper extends BaseMapper<PmgAgentSkillBindingEntity> {

    /** 批量关联查询智能体绑定的 SKILL 与版本详情。 */
    List<AgentSkillBindingProjection> loadSkillBindingsByAgentIds(
            @Param("agentIds") List<String> agentIds);

    /** 查询智能体当前启用的 SKILL 版本 ID 列表（总控 orchestrator 排最前）。 */
    List<String> loadBoundSkillVersionIds(@Param("agentId") String agentId);

    /** 查询引用了指定 SKILL（及可选版本）的智能体名称列表。 */
    List<String> findBoundAgentNames(
            @Param("skillId") String skillId, @Param("versionId") String versionId);
}
