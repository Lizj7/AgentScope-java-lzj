package com.hzbank.risk.newsagent.entity.platform;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;

import lombok.Getter;
import lombok.Setter;

/** pmg_agent 表的持久化实体。 */
@Getter
@Setter
@TableName("pmg_agent")
public class PmgAgentEntity {

    /** 记录主键 UUID。 */
    @TableId(value = "id", type = IdType.INPUT)
    private String id;

    /** 唯一内部名称。 */
    @TableField("name")
    private String name;

    /** 说明或描述。 */
    @TableField("description")
    private String description;

    /** 智能体系统提示词。 */
    @TableField("system_prompt")
    private String systemPrompt;

    /** 模型服务提供方。 */
    @TableField("model_provider")
    private String modelProvider;

    /** 模型名称。 */
    @TableField("model_name")
    private String modelName;

    /** 模型采样温度，空使用模型默认。 */
    @TableField("temperature")
    private Double temperature;

    /** 模型工具循环最大迭代次数。 */
    @TableField("max_iterations")
    private Integer maxIterations;

    /** 对象状态，取值由相应业务流程定义。 */
    @TableField("status")
    private String status;

    /** 记录创建时间，UTC。 */
    @TableField("created_at")
    private java.time.LocalDateTime createdAt;

    /** 记录更新时间，UTC。 */
    @TableField("updated_at")
    private java.time.LocalDateTime updatedAt;

    /** 创建该 AGENT 的登录操作员编号，写入时从登录上下文获取。 */
    @TableField("oper_no")
    private String operNo;

    /** 创建该 AGENT 的角色编号，由前端传入。 */
    @TableField("role_no")
    private String roleNo;
}
