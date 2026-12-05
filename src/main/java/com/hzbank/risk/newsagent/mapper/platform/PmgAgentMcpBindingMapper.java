package com.hzbank.risk.newsagent.mapper.platform;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.hzbank.risk.newsagent.entity.platform.PmgAgentMcpBindingEntity;
import com.hzbank.risk.newsagent.mapper.platform.projection.AgentMcpBindingProjection;

import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.util.List;

/**
 * pmg_agent_mcp_binding 表 Mapper：单表读写使用 MyBatis-Plus Wrapper，
 * 跨表 JOIN 查询维护在同名 XML 中，禁止 Map 入参。
 */
@Mapper
public interface PmgAgentMcpBindingMapper extends BaseMapper<PmgAgentMcpBindingEntity> {

    /** 批量关联查询智能体绑定的 MCP 服务详情。 */
    List<AgentMcpBindingProjection> loadMcpBindingsByAgentIds(
            @Param("agentIds") List<String> agentIds);
}
