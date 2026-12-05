package com.hzbank.risk.newsagent.entity.platform;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;

import lombok.Getter;
import lombok.Setter;

import java.time.LocalDateTime;

/** jng_intent_recognition_log 表的持久化实体。 */
@Getter
@Setter
@TableName("jng_intent_recognition_log")
public class IntentRecognitionLogEntity {

    /** 主键 ID（自增）。 */
    @TableId(value = "id", type = IdType.AUTO)
    private Long id;

    /** 会话 ID。 */
    @TableField("conversation_id")
    private String conversationId;

    /** 消息 ID（如果有）。 */
    @TableField("message_id")
    private String messageId;

    /** 请求 ID。 */
    @TableField("request_id")
    private String requestId;

    /** 用户原始消息。 */
    @TableField("user_message")
    private String userMessage;

    /** 上下文信息快照（JSON 格式）。 */
    @TableField("context_info")
    private String contextInfo;

    /** 是否有活动任务：1=有，0=无。 */
    @TableField("has_active_task")
    private Boolean hasActiveTask;

    /** 识别的意图类型。 */
    @TableField("intent_type")
    private String intentType;

    /** 置信度（AI 返回的值）。 */
    @TableField("confidence")
    private Double confidence;

    /** 识别原因（AI 返回的 reason）。 */
    @TableField("reason")
    private String reason;

    /** 使用的 LLM 模型名称。 */
    @TableField("model_name")
    private String modelName;

    /** 路由到的 Agent ID。 */
    @TableField("routed_agent_id")
    private String routedAgentId;

    /** 是否用户指定：1=用户指定，0=意图识别。 */
    @TableField("is_user_specified")
    private Boolean isUserSpecified;

    /** 执行状态：success/failed/timeout。 */
    @TableField("execution_status")
    private String executionStatus;

    /** 错误信息（如果失败）。 */
    @TableField("error_message")
    private String errorMessage;

    /** 识别是否正确：1=正确，0=错误，NULL=未评估。 */
    @TableField("is_correct")
    private Boolean isCorrect;

    /** 反馈备注。 */
    @TableField("feedback_note")
    private String feedbackNote;

    /** 标注人工号。 */
    @TableField("feedback_oper_no")
    private String feedbackOperNo;

    /** 标注时间。 */
    @TableField("feedback_time")
    private LocalDateTime feedbackTime;

    /** 操作员编号。 */
    @TableField("oper_no")
    private String operNo;

    /** 机构编号。 */
    @TableField("node_no")
    private String nodeNo;

    /** 创建时间。 */
    @TableField("created_at")
    private LocalDateTime createdAt;
}
