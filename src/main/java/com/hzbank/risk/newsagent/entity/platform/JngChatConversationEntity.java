package com.hzbank.risk.newsagent.entity.platform;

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

    /** 操作员编号。 */
    @TableField("oper_no")
    private String operNo;

    /** 机构编号。 */
    @TableField("node_no")
    private String nodeNo;

    /** 阅读状态：0-已读，1-有未读任务结果提醒。 */
    @TableField("read_status")
    private Integer readStatus;

    /** 是否已归档：0-正常，1-已归档。 */
    @TableField("is_archived")
    private Integer isArchived;

    /** 归档时间。 */
    @TableField("archived_at")
    private java.time.LocalDateTime archivedAt;

    /** 用户最后查看该会话详情时间。 */
    @TableField("last_viewed_at")
    private java.time.LocalDateTime lastViewedAt;

    /** 对话工作区状态：active/cleaning/cleaned。 */
    @TableField("workspace_status")
    private String workspaceStatus;

    /** 对话工作区最近变更时间 UTC。 */
    @TableField("workspace_updated_at")
    private java.time.LocalDateTime workspaceUpdatedAt;
}
