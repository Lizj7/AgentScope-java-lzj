package com.hzbank.risk.newsagent.entity.platform;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;

import lombok.Getter;
import lombok.Setter;

/** pmg_skill_mcp_requirement 表的持久化实体。 */
@Getter
@Setter
@TableName("pmg_skill_mcp_requirement")
public class PmgSkillMcpRequirementEntity {

    /** 记录主键 UUID。 */
    @TableId(value = "id", type = IdType.INPUT)
    private String id;

    /** SKILL 主键。 */
    @TableField("skill_id")
    private String skillId;

    /** MCP 服务主键。 */
    @TableField("mcp_server_id")
    private String mcpServerId;

    /** 依赖服务中必需的工具名数组。 */
    @TableField("required_tools_json")
    private String requiredToolsJson;

    /** 是否必须满足此 MCP 依赖。 */
    @TableField("required")
    private Boolean required;

    /** 记录创建时间，UTC。 */
    @TableField("created_at")
    private java.time.LocalDateTime createdAt;

    /** 记录更新时间，UTC。 */
    @TableField("updated_at")
    private java.time.LocalDateTime updatedAt;
}
