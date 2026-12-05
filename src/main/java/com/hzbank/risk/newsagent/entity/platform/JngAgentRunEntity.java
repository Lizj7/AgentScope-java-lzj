package com.hzbank.risk.newsagent.entity.platform;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;

import lombok.Getter;
import lombok.Setter;

/** jng_agent_run 表的持久化实体。 */
@Getter
@Setter
@TableName("jng_agent_run")
public class JngAgentRunEntity {

    /** 记录主键 UUID。 */
    @TableId(value = "id", type = IdType.INPUT)
    private String id;

    /** 智能体主键。 */
    @TableField("agent_id")
    private String agentId;

    /** 执行类型，如初始执行或恢复。 */
    @TableField("run_type")
    private String runType;

    /** 对象状态，取值由相应业务流程定义。 */
    @TableField("status")
    private String status;

    /** 用户输入内容。 */
    @TableField("input_text")
    private String inputText;

    /** 执行输出正文。 */
    @TableField("output_text")
    private String outputText;

    /** 本次执行错误信息。 */
    @TableField("error_message")
    private String errorMessage;

    /** 模型名称。 */
    @TableField("model_name")
    private String modelName;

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

    /** 所属会话主键。 */
    @TableField("session_id")
    private String sessionId;
}
