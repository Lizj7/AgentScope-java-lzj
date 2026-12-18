package com.hzbank.risk.newsagent.entity.platform;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;

import lombok.Getter;
import lombok.Setter;

import java.time.LocalDateTime;

/** jng_file_preview_record 表的持久化实体：文档中台预览流水（杭易联移动端文件预览留痕）。 */
@Getter
@Setter
@TableName("jng_file_preview_record")
public class JngFilePreviewRecordEntity {

    /** 主键 ID（自增）。 */
    @TableId(value = "id", type = IdType.AUTO)
    private Long id;

    /** 会话 ID（对应 jng_chat_conversation）。 */
    @TableField("conversation_id")
    private String conversationId;

    /** 任务 ID（对应 jng_agent_session，从 target 中 tasks/ 后第一段截取）。 */
    @TableField("session_id")
    private String sessionId;

    /** 文件在 NAS 上存储的相对路径（如 {operNo}/{conversationId}/tasks/{sessionId}/output/{fileName}）。 */
    @TableField("target")
    private String target;

    /** 文件名（含扩展名）。 */
    @TableField("file_name")
    private String fileName;

    /** 文件唯一编号（RIAG_ + UUID 去横线）。 */
    @TableField("file_id")
    private String fileId;

    /** 操作员编号。 */
    @TableField("oper_no")
    private String operNo;

    /** 创建时间。 */
    @TableField("created_at")
    private LocalDateTime createdAt;

    /** 更新时间。 */
    @TableField("updated_at")
    private LocalDateTime updatedAt;
}
