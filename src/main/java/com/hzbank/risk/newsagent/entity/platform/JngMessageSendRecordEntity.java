package com.hzbank.risk.newsagent.entity.platform;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;

import lombok.Getter;
import lombok.Setter;

import java.time.LocalDateTime;

/** jng_message_send_record 表的持久化实体：智能体任务完成后推送消息留痕。 */
@Getter
@Setter
@TableName("jng_message_send_record")
public class JngMessageSendRecordEntity {

    /** 主键 ID（自增）。 */
    @TableId(value = "id", type = IdType.AUTO)
    private Long id;

    /** 用户对话会话 ID（jng_chat_conversation）。 */
    @TableField("conversation_id")
    private String conversationId;

    /** 智能体任务会话 ID（jng_agent_session）。 */
    @TableField("session_id")
    private String sessionId;

    /** 任务执行段 ID（jng_agent_run）。 */
    @TableField("run_id")
    private String runId;

    /** pushMessage 入参（JSON，截断至 60000）。 */
    @TableField("request_body")
    private String requestBody;

    /** pushMessage 出参（JSON，截断至 60000；异常时记 null）。 */
    @TableField("response_body")
    private String responseBody;

    /** 发送人操作员编号（固定 system）。 */
    @TableField("send_person_no")
    private String sendPersonNo;

    /** 接收人操作员编号列表（逗号分隔，预留多人）。 */
    @TableField("recv_person_no_list")
    private String recvPersonNoList;

    /** 发送时间。 */
    @TableField("send_time")
    private LocalDateTime sendTime;

    /** 发送状态：success/failed。 */
    @TableField("send_status")
    private String sendStatus;

    /** 错误信息（失败时，截断至 2000）。 */
    @TableField("error_message")
    private String errorMessage;

    /** 创建时间。 */
    @TableField("created_at")
    private LocalDateTime createdAt;
}
