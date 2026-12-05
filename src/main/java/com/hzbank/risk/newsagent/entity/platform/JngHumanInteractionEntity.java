package com.hzbank.risk.newsagent.entity.platform;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;

import lombok.Getter;
import lombok.Setter;

/** jng_human_interaction 表的持久化实体。 */
@Getter
@Setter
@TableName("jng_human_interaction")
public class JngHumanInteractionEntity {

    /** 记录主键 UUID。 */
    @TableId(value = "id", type = IdType.INPUT)
    private String id;

    /** 所属会话主键。 */
    @TableField("session_id")
    private String sessionId;

    /** 智能体单次执行主键。 */
    @TableField("run_id")
    private String runId;

    /** 外部交互回复标识。 */
    @TableField("reply_id")
    private String replyId;

    /** SDK 工具调用标识。 */
    @TableField("tool_call_id")
    private String toolCallId;

    /** 工具名称。 */
    @TableField("tool_name")
    private String toolName;

    /** 对象状态，取值由相应业务流程定义。 */
    @TableField("status")
    private String status;

    /** 人工审核请求及候选证据。 */
    @TableField("request_json")
    private String requestJson;

    /** 人工审核响应与确认数据。 */
    @TableField("response_json")
    private String responseJson;

    /** 人工响应时间，UTC。 */
    @TableField("responded_at")
    private java.time.LocalDateTime respondedAt;

    /** 记录创建时间，UTC。 */
    @TableField("created_at")
    private java.time.LocalDateTime createdAt;
}
