package com.hzbank.risk.newsagent.entity.platform;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;

import lombok.Getter;
import lombok.Setter;

import java.time.LocalDateTime;

/** jng_aigc_image_parse_log 表的持久化实体：AIGC 图像识别留痕。 */
@Getter
@Setter
@TableName("jng_aigc_image_parse_log")
public class JngAigcImageParseLogEntity {

    /** 主键 ID（自增）。 */
    @TableId(value = "id", type = IdType.AUTO)
    private Long id;

    /** 会话 ID。 */
    @TableField("conversation_id")
    private String conversationId;

    /** 文件名（含扩展名）。 */
    @TableField("file_name")
    private String fileName;

    /** 文件大小（字节）。 */
    @TableField("file_size")
    private Long fileSize;

    /** AIGC 内网浏览地址（上传步骤产物）。 */
    @TableField("inside_url")
    private String insideUrl;

    /** AIGC 会话 ID（获取会话步骤产物）。 */
    @TableField("session_id")
    private String sessionId;

    /** 模型名称。 */
    @TableField("model_name")
    private String modelName;

    /** 识别提示词。 */
    @TableField("prompt")
    private String prompt;

    /** 识别结果文本。 */
    @TableField("result_text")
    private String resultText;

    /** 执行状态：success/failed。 */
    @TableField("execution_status")
    private String executionStatus;

    /** 错误信息（失败时，截断至 2000）。 */
    @TableField("error_message")
    private String errorMessage;

    /** 耗时（毫秒）。 */
    @TableField("cost_ms")
    private Long costMs;

    /** 操作员编号。 */
    @TableField("oper_no")
    private String operNo;

    /** 机构编号。 */
    @TableField("node_no")
    private String nodeNo;

    /** 创建时间。 */
    @TableField("created_at")
    private LocalDateTime createdAt;

    /** Agent 侧 taskSessionId（createSession 产物，区别于 AIGC 中间站 sessionId）。 */
    @TableField("agent_session_id")
    private String agentSessionId;

    /** 前端传入的原始文件路径。 */
    @TableField("file_path")
    private String filePath;

    /** 请求 ID（前端传入的 requestId）。 */
    @TableField("request_id")
    private String requestId;
}
