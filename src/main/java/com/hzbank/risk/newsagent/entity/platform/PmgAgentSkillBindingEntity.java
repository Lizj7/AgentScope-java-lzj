package com.hzbank.risk.newsagent.entity.platform;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;

import lombok.Getter;
import lombok.Setter;

/** pmg_agent_skill_binding 表的持久化实体。 */
@Getter
@Setter
@TableName("pmg_agent_skill_binding")
public class PmgAgentSkillBindingEntity {

    /** 记录主键 UUID。 */
    @TableId(value = "id", type = IdType.INPUT)
    private String id;

    /** 智能体主键。 */
    @TableField("agent_id")
    private String agentId;

    /** SKILL 主键。 */
    @TableField("skill_id")
    private String skillId;

    /** 固定 SKILL 版本主键。 */
    @TableField("skill_version_id")
    private String skillVersionId;

    /** 绑定是否启用。 */
    @TableField("enabled")
    private Boolean enabled;

    /** 记录创建时间，UTC。 */
    @TableField("created_at")
    private java.time.LocalDateTime createdAt;

    /** 记录更新时间，UTC。 */
    @TableField("updated_at")
    private java.time.LocalDateTime updatedAt;

    /** 绑定角色：orchestrator 主控或 capability 能力。 */
    @TableField("binding_role")
    private String bindingRole;
}
