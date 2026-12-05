package com.hzbank.risk.newsagent.entity.platform;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;

import lombok.Getter;
import lombok.Setter;

import java.time.LocalDateTime;

/** pmg_agent_routing_config 表的持久化实体。 */
@Getter
@Setter
@TableName("pmg_agent_routing_config")
public class AgentRoutingConfigEntity {

    /** 主键 ID（UUID）。 */
    @TableId(value = "id", type = IdType.INPUT)
    private String id;

    /** 意图类型：RISK_ANALYSIS/WORK_ASSISTANT/FOLLOWUP_QUERY。 */
    @TableField("intent_type")
    private String intentType;

    /** 默认 Agent ID。 */
    @TableField("agent_id")
    private String agentId;

    /** 优先级，数字越大优先级越高。 */
    @TableField("priority")
    private Integer priority;

    /** 是否启用：1=启用，0=禁用。 */
    @TableField("enabled")
    private Boolean enabled;

    /** 备注说明。 */
    @TableField("remark")
    private String remark;

    /** 操作员编号。 */
    @TableField("oper_no")
    private String operNo;

    /** 创建时间。 */
    @TableField("created_at")
    private LocalDateTime createdAt;

    /** 更新时间。 */
    @TableField("updated_at")
    private LocalDateTime updatedAt;
}
