package com.hzbank.risk.newsagent.entity.platform;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Getter;
import lombok.Setter;

import java.time.LocalDateTime;

/** jng_task_artifact 表持久化实体：记录受控归档产物元数据与归属权，供主智能体检索与读取。 */
@Getter
@Setter
@TableName("jng_task_artifact")
public class JngTaskArtifactEntity {

    @TableId(value = "id", type = IdType.INPUT)
    private String id;

    @TableField("oper_no")
    private String operNo;

    @TableField("conversation_id")
    private String conversationId;

    @TableField("task_session_id")
    private String taskSessionId;

    @TableField("run_id")
    private String runId;

    @TableField("stage_code")
    private String stageCode;

    @TableField("artifact_type")
    private String artifactType;

    @TableField("file_name")
    private String fileName;

    @TableField("media_type")
    private String mediaType;

    @TableField("archive_rel_path")
    private String archiveRelPath;

    @TableField("sha256")
    private String sha256;

    @TableField("size_bytes")
    private Long sizeBytes;

    @TableField("summary_text")
    private String summaryText;

    @TableField("created_at")
    private LocalDateTime createdAt;
}
