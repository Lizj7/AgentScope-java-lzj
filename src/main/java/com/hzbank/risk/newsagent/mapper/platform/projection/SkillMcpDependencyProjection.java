package com.hzbank.risk.newsagent.mapper.platform.projection;

import lombok.Getter;
import lombok.Setter;

/** SKILL 所需 MCP 依赖与服务名称的联表校验结果。 */
@Getter
@Setter
public class SkillMcpDependencyProjection {

    /** 查询列 skill_id。 */
    private String skillId;

    /** 查询列 mcp_server_id。 */
    private String mcpServerId;

    /** 查询列 required_tools_json。 */
    private String requiredToolsJson;

    /** 查询列 mcp_server_name。 */
    private String mcpServerName;
}
