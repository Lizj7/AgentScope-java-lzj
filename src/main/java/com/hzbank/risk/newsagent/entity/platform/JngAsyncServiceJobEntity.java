package com.hzbank.risk.newsagent.entity.platform;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Getter;
import lombok.Setter;

import java.time.LocalDateTime;

/** 外部作业流水。检查点只在首次挂起时写入，重试不得覆盖。 */
@Getter
@Setter
@TableName("jng_async_service_job")
public class JngAsyncServiceJobEntity {
    @TableId(type = IdType.INPUT)
    private String id;
    private String sessionId;
    private String runId;
    private String resumeRunId;
    private String replyId;
    private String toolCallId;
    private String toolName;
    private String status;
    private String requestJson;
    private String progressJson;
    private String resultSummaryJson;
    private String resultFileRef;
    private String resultSha256;
    private String errorMessage;
    private String checkpointStateJson;
    private String checkpointWorkflowStateJson;
    private String checkpointCurrentStage;
    private String ownerInstance;
    private LocalDateTime leaseUntil;
    private LocalDateTime startedAt;
    private LocalDateTime finishedAt;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
}
