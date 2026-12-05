package com.hzbank.risk.newsagent.entity.platform;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Getter;
import lombok.Setter;

import java.time.LocalDateTime;

/** jng_chat_message_task 表持久化实体：支持单条主智能体回复挂载 1~N 个并发子任务。 */
@Getter
@Setter
@TableName("jng_chat_message_task")
public class JngChatMessageTaskEntity {

    @TableId(value = "id", type = IdType.INPUT)
    private String id;

    @TableField("conversation_id")
    private String conversationId;

    @TableField("chat_message_id")
    private String chatMessageId;

    @TableField("task_session_id")
    private String taskSessionId;

    @TableField("agent_id")
    private String agentId;

    @TableField("dispatch_seq")
    private Integer dispatchSeq;

    @TableField("created_at")
    private LocalDateTime createdAt;
}
