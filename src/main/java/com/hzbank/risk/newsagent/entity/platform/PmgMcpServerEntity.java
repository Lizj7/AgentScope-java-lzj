package com.hzbank.risk.newsagent.entity.platform;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;

import lombok.Getter;
import lombok.Setter;

/** pmg_mcp_server 表的持久化实体。 */
@Getter
@Setter
@TableName("pmg_mcp_server")
public class PmgMcpServerEntity {

    /** 记录主键 UUID。 */
    @TableId(value = "id", type = IdType.INPUT)
    private String id;

    /** 唯一内部名称。 */
    @TableField("name")
    private String name;

    /** 界面显示名称。 */
    @TableField("display_name")
    private String displayName;

    /** 说明或描述。 */
    @TableField("description")
    private String description;

    /** MCP 传输方式：stdio 或 HTTP。 */
    @TableField("transport")
    private String transport;

    /** stdio 服务启动命令。 */
    @TableField("command")
    private String command;

    /** MCP 进程启动参数数组。 */
    @TableField("args_json")
    private String argsJson;

    /** MCP 远程服务地址。 */
    @TableField("url")
    private String url;

    /** MCP 进程工作目录。 */
    @TableField("cwd")
    private String cwd;

    /** 环境变量引用映射，仅存引用不存密钥。 */
    @TableField("env_refs_json")
    private String envRefsJson;

    /** HTTP 请求头环境变量引用，不存密钥。 */
    @TableField("header_env_refs_json")
    private String headerEnvRefsJson;

    /** 允许调用的工具名数组。 */
    @TableField("tool_allowlist_json")
    private String toolAllowlistJson;

    /** 工具执行超时秒数。 */
    @TableField("execution_timeout")
    private Double executionTimeout;

    /** 对象状态，取值由相应业务流程定义。 */
    @TableField("status")
    private String status;

    /** 记录创建时间，UTC。 */
    @TableField("created_at")
    private java.time.LocalDateTime createdAt;

    /** 记录更新时间，UTC。 */
    @TableField("updated_at")
    private java.time.LocalDateTime updatedAt;
}
