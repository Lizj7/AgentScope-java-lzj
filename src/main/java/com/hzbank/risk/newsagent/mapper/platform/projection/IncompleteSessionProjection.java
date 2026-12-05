package com.hzbank.risk.newsagent.mapper.platform.projection;

import lombok.Getter;
import lombok.Setter;

/** 切换准备检查结果，包含检查点完整性与待处理人工交互数量。 */
@Getter
@Setter
public class IncompleteSessionProjection {

    /** 查询列 id。 */
    private String id;

    /** 查询列 status。 */
    private String status;

    /** 查询列 current_stage。 */
    private String currentStage;

    /** 查询列 updated_at。 */
    private java.time.LocalDateTime updatedAt;

    /** 查询列 runtime_name。 */
    private String runtimeName;

    /** 查询列 checkpoint_available。 */
    private int checkpointAvailable;

    /** 查询列 pending_interactions。 */
    private int pendingInteractions;
}
