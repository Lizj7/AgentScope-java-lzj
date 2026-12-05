package com.hzbank.risk.newsagent.mapper.platform.projection;

import lombok.Getter;
import lombok.Setter;

/** SKILL MCP 依赖详情与服务名称、显示名称的联表查询结果。 */
@Getter
@Setter
public class SkillMcpRequirementProjection {

    /** 查询列 id。 */
    private String id;

    /** 查询列 skill_id。 */
    private String skillId;

    /** 查询列 mcp_server_id。 */
    private String mcpServerId;

    /** 查询列 required_tools_json。 */
    private String requiredToolsJson;

    /** 查询列 required。 */
    private boolean required;

    /** 查询列 mcp_server_name。 */
    private String mcpServerName;

    /** 查询列 mcp_server_display_name。 */
    private String mcpServerDisplayName;
}
