package com.hzbank.risk.newsagent.entity.platform;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;

import lombok.Getter;
import lombok.Setter;

import java.time.LocalDateTime;

/** jng_mcp_invoke_record 表的持久化实体：智能体调用 MCP 工具留痕。 */
@Getter
@Setter
@TableName("jng_mcp_invoke_record")
public class JngMcpInvokeRecordEntity {

    /** 主键 ID（自增）。 */
    @TableId(value = "id", type = IdType.AUTO)
    private Long id;

    /** 用户对话会话 ID（jng_chat_conversation），直连 /sessions 接口与 debug run 为空。 */
    @TableField("conversation_id")
    private String conversationId;

    /** 智能体任务会话 ID（jng_agent_session）。 */
    @TableField("session_id")
    private String sessionId;

    /** 任务执行段 ID（jng_agent_run）。 */
    @TableField("run_id")
    private String runId;

    /** 被调用方法（类简名#方法名）。 */
    @TableField("method_name")
    private String methodName;

    /** 请求路径。 */
    @TableField("url_path")
    private String urlPath;

    /** 方法入参（JSON，截断至 60000）。 */
    @TableField("request_body")
    private String requestBody;

    /** 方法出参（JSON，截断至 60000；异常时记 null）。 */
    @TableField("response_body")
    private String responseBody;

    /** 执行状态：success/failed。 */
    @TableField("execution_status")
    private String executionStatus;

    /** 错误信息（失败时，截断至 2000）。 */
    @TableField("error_message")
    private String errorMessage;

    /** 耗时（毫秒）。 */
    @TableField("cost_ms")
    private Long costMs;

    /** 调用时间。 */
    @TableField("created_at")
    private LocalDateTime createdAt;
}
