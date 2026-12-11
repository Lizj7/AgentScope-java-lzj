package com.hzbank.risk.newsagent.entity.platform;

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

    /** 操作员编号。 */
    @TableField("oper_no")
    private String operNo;

    /** 机构编号。 */
    @TableField("node_no")
    private String nodeNo;

    /** 所属对话会话主键（jng_chat_conversation.id）。 */
    @TableField("conversation_id")
    private String conversationId;

    /** 触发派发的助手消息主键（jng_chat_message.id）。 */
    @TableField("chat_message_id")
    private String chatMessageId;

    /** 本轮派发请求主键（与 dispatch_seq 组成单轮多任务幂等键）。 */
    @TableField("dispatch_request_id")
    private String dispatchRequestId;

    /** 同一请求内派发序号（从 1 开始）。 */
    @TableField("dispatch_seq")
    private Integer dispatchSeq;

    /** 调度优先级：普通任务 0，人工审核恢复 10。 */
    @TableField("priority")
    private Integer priority;

    /** 进入 queued 排队队列时间 UTC。 */
    @TableField("queued_at")
    private java.time.LocalDateTime queuedAt;

    /** 工作区存储模式：nas_task_workspace/legacy_run_dir。 */
    @TableField("storage_mode")
    private String storageMode;

    /** 当前关联的 OpenSandbox 容器实例 ID（用于跨副本停止与僵尸清理）。 */
    @TableField("sandbox_id")
    private String sandboxId;
}
