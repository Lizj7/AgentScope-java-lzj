package com.hzbank.risk.newsagent.entity.platform;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;

import lombok.Getter;
import lombok.Setter;

/** jng_agent_stage_result 表的持久化实体。 */
@Getter
@Setter
@TableName("jng_agent_stage_result")
public class JngAgentStageResultEntity {

    /** 记录主键 UUID。 */
    @TableId(value = "id", type = IdType.INPUT)
    private String id;

    /** 所属会话主键。 */
    @TableField("session_id")
    private String sessionId;

    /** 智能体单次执行主键。 */
    @TableField("run_id")
    private String runId;

    /** 父对象内单调递增顺序号。 */
    @TableField("sequence_no")
    private Integer sequenceNo;

    /** 工作流阶段编码。 */
    @TableField("stage_code")
    private String stageCode;

    /** 阶段显示名称。 */
    @TableField("stage_name")
    private String stageName;

    /** 对象状态，取值由相应业务流程定义。 */
    @TableField("status")
    private String status;

    /** 阶段结论摘要。 */
    @TableField("summary")
    private String summary;

    /** 阶段报告 Markdown 正文。 */
    @TableField("content_markdown")
    private String contentMarkdown;

    /** 阶段结构化数据与证据。 */
    @TableField("data_json")
    private String dataJson;

    /** 记录创建时间，UTC。 */
    @TableField("created_at")
    private java.time.LocalDateTime createdAt;
}
