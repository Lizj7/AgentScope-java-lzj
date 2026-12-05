package com.hzbank.risk.newsagent.entity.platform;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;

import lombok.Getter;
import lombok.Setter;

/** jng_agent_run_event 表的持久化实体。 */
@Getter
@Setter
@TableName("jng_agent_run_event")
public class JngAgentRunEventEntity {

    /** 记录主键 UUID。 */
    @TableId(value = "id", type = IdType.INPUT)
    private String id;

    /** 智能体单次执行主键。 */
    @TableField("run_id")
    private String runId;

    /** 父对象内单调递增顺序号。 */
    @TableField("sequence_no")
    private Integer sequenceNo;

    /** 运行事件类型。 */
    @TableField("event_type")
    private String eventType;

    /** 执行事件结构化载荷。 */
    @TableField("payload_json")
    private String payloadJson;

    /** 记录创建时间，UTC。 */
    @TableField("created_at")
    private java.time.LocalDateTime createdAt;
}
