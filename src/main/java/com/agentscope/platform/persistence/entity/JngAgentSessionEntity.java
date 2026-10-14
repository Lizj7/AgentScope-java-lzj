package com.agentscope.platform.persistence.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;

import lombok.Getter;
import lombok.Setter;

/** jng_agent_session 表的持久化实体。 */
@Getter
@Setter
@TableName("jng_agent_session")
public class JngAgentSessionEntity {

    /** 记录主键 UUID。 */
    @TableId(value = "id", type = IdType.INPUT)
    private String id;

    /** 智能体主键。 */
    @TableField("agent_id")
    private String agentId;

    /** 会话标题。 */
    @TableField("title")
    private String title;

    /** 对象状态，取值由相应业务流程定义。 */
    @TableField("status")
    private String status;

    /** 会话当前工作流阶段编码。 */
    @TableField("current_stage")
    private String currentStage;

    /** 用户输入内容。 */
    @TableField("input_text")
    private String inputText;

    /** 执行输出正文。 */
    @TableField("output_text")
    private String outputText;

    /** AgentScope 可恢复运行状态与检查点。 */
    @TableField("state_json")
    private String stateJson;

    /** 创建会话时固定的模型、SKILL 和 MCP 配置快照。 */
    @TableField("binding_snapshot_json")
    private String bindingSnapshotJson;

    /** 执行开始时间，UTC。 */
    @TableField("started_at")
    private java.time.LocalDateTime startedAt;

    /** 执行完成时间，UTC。 */
    @TableField("finished_at")
    private java.time.LocalDateTime finishedAt;

    /** 记录创建时间，UTC。 */
    @TableField("created_at")
    private java.time.LocalDateTime createdAt;

    /** 记录更新时间，UTC。 */
    @TableField("updated_at")
    private java.time.LocalDateTime updatedAt;

    /** 创建会话时固定的工作流定义。 */
    @TableField("workflow_spec_json")
    private String workflowSpecJson;

    /** 工作流当前阶段和推进状态。 */
    @TableField("workflow_state_json")
    private String workflowStateJson;
}
