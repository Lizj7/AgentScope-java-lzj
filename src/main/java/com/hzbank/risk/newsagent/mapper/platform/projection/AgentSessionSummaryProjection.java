package com.hzbank.risk.newsagent.mapper.platform.projection;

import lombok.Getter;
import lombok.Setter;

/** 会话列表和详情的查询结果，包含最近一次运行的模型名称。 */
@Getter
@Setter
public class AgentSessionSummaryProjection {

    /** 查询列 id。 */
    private String id;

    /** 查询列 agent_id。 */
    private String agentId;

    /** 查询列 title。 */
    private String title;

    /** 查询列 status。 */
    private String status;

    /** 查询列 current_stage。 */
    private String currentStage;

    /** 查询列 input_text。 */
    private String inputText;

    /** 查询列 output_text。 */
    private String outputText;

    /** 查询列 started_at。 */
    private java.time.LocalDateTime startedAt;

    /** 查询列 finished_at。 */
    private java.time.LocalDateTime finishedAt;

    /** 查询列 created_at。 */
    private java.time.LocalDateTime createdAt;

    /** 查询列 updated_at。 */
    private java.time.LocalDateTime updatedAt;

    /** 查询列 model_name。 */
    private String modelName;
}
