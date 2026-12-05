package com.hzbank.risk.newsagent.entity.platform;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;

import lombok.Getter;
import lombok.Setter;

/** pmg_agent_mcp_binding 表的持久化实体。 */
@Getter
@Setter
@TableName("pmg_agent_mcp_binding")
public class PmgAgentMcpBindingEntity {

    /** 记录主键 UUID。 */
    @TableId(value = "id", type = IdType.INPUT)
    private String id;

    /** 智能体主键。 */
    @TableField("agent_id")
    private String agentId;

    /** MCP 服务主键。 */
    @TableField("mcp_server_id")
    private String mcpServerId;

    /** 绑定是否启用。 */
    @TableField("enabled")
    private Boolean enabled;

    /** 允许调用的工具名数组。 */
    @TableField("tool_allowlist_json")
    private String toolAllowlistJson;

    /** 记录创建时间，UTC。 */
    @TableField("created_at")
    private java.time.LocalDateTime createdAt;

    /** 记录更新时间，UTC。 */
    @TableField("updated_at")
    private java.time.LocalDateTime updatedAt;
}
