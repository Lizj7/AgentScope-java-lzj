package com.hzbank.risk.newsagent.mapper.platform;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.hzbank.risk.newsagent.entity.platform.PmgSkillMcpRequirementEntity;
import com.hzbank.risk.newsagent.mapper.platform.projection.SkillMcpDependencyProjection;
import com.hzbank.risk.newsagent.mapper.platform.projection.SkillMcpRequirementProjection;

import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.util.List;

/**
 * pmg_skill_mcp_requirement 表 Mapper：单表读写使用 MyBatis-Plus Wrapper，
 * 跨表 JOIN pmg_mcp_server 的依赖查询维护在同名 XML 中，禁止 Map 入参。
 */
@Mapper
public interface PmgSkillMcpRequirementMapper extends BaseMapper<PmgSkillMcpRequirementEntity> {

    /** 批量查询 SKILL 必需的 MCP 服务依赖（JOIN pmg_mcp_server）。 */
    List<SkillMcpDependencyProjection> findRequiredMcpDependenciesBySkillIds(
            @Param("skillIds") List<String> skillIds);

    /** 批量查询 SKILL 的全部 MCP 依赖视图（JOIN pmg_mcp_server）。 */
    List<SkillMcpRequirementProjection> loadRequirementsBySkillIds(
            @Param("skillIds") List<String> skillIds);
}
