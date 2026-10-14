package com.agentscope.platform.persistence.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;

import lombok.Getter;
import lombok.Setter;

/** jng_chat_conversation 表的持久化实体。 */
@Getter
@Setter
@TableName("jng_chat_conversation")
public class JngChatConversationEntity {

    /** 聊天会话 UUID。 */
    @TableId(value = "id", type = IdType.INPUT)
    private String id;

    /** 聊天标题。 */
    @TableField("title")
    private String title;

    /** 最近使用的聊天模型。 */
    @TableField("model_name")
    private String modelName;

    /** 摘要覆盖的消息序号。 */
    @TableField("summary_through")
    private Integer summaryThrough;

    /** 当前生成请求 UUID，用于串行化和过期保护。 */
    @TableField("active_request_id")
    private String activeRequestId;

    /** 当前生成开始时间 UTC。 */
    @TableField("active_since")
    private java.time.LocalDateTime activeSince;

    /** 创建时间 UTC。 */
    @TableField("created_at")
    private java.time.LocalDateTime createdAt;

    /** 更新时间 UTC。 */
    @TableField("updated_at")
    private java.time.LocalDateTime updatedAt;

    /** 较早历史的模型摘要。 */
    @TableField("summary_text")
    private String summaryText;
}
