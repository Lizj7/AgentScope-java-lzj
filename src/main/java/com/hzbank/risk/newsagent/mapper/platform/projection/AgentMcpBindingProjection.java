package com.hzbank.risk.newsagent.mapper.platform.projection;

import lombok.Getter;
import lombok.Setter;

/** 智能体 MCP 绑定与服务名称、传输方式的联表查询结果。 */
@Getter
@Setter
public class AgentMcpBindingProjection {

    /** 查询列 agent_id。 */
    private String agentId;

    /** 查询列 id。 */
    private String id;

    /** 查询列 mcp_server_id。 */
    private String mcpServerId;

    /** 查询列 enabled。 */
    private boolean enabled;

    /** 查询列 tool_allowlist_json。 */
    private String toolAllowlistJson;

    /** 查询列 mcp_server_name。 */
    private String mcpServerName;

    /** 查询列 mcp_server_display_name。 */
    private String mcpServerDisplayName;

    /** 查询列 transport。 */
    private String transport;
}
