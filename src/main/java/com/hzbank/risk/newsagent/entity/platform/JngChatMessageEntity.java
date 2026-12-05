package com.hzbank.risk.newsagent.entity.platform;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;

import lombok.Getter;
import lombok.Setter;

/** jng_chat_message 表的持久化实体。 */
@Getter
@Setter
@TableName("jng_chat_message")
public class JngChatMessageEntity {

    /** 消息 UUID。 */
    @TableId(value = "id", type = IdType.INPUT)
    private String id;

    /** 所属聊天会话 UUID。 */
    @TableField("conversation_id")
    private String conversationId;

    /** 会话内递增序号。 */
    @TableField("sequence_no")
    private Integer sequenceNo;

    /** user 或 assistant。 */
    @TableField("role")
    private String role;

    /** 客户端请求 UUID，重复提交幂等。 */
    @TableField("request_id")
    private String requestId;

    /** 本轮显式指定的智能体 UUID。 */
    @TableField("agent_id")
    private String agentId;

    /** 关联的分析任务 UUID。 */
    @TableField("task_session_id")
    private String taskSessionId;

    /** 本轮选择的模型。 */
    @TableField("model_name")
    private String modelName;

    /** pending、succeeded 或 failed。 */
    @TableField("status")
    private String status;

    /** 失败提示。 */
    @TableField("error_message")
    private String errorMessage;

    /** 创建时间 UTC。 */
    @TableField("created_at")
    private java.time.LocalDateTime createdAt;

    /** 消息正文或智能体结果。 */
    @TableField("content")
    private String content;
}
