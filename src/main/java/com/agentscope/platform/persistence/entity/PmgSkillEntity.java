package com.agentscope.platform.persistence.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;

import lombok.Getter;
import lombok.Setter;

/** pmg_skill 表的持久化实体。 */
@Getter
@Setter
@TableName("pmg_skill")
public class PmgSkillEntity {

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

    /** 对象状态，取值由相应业务流程定义。 */
    @TableField("status")
    private String status;

    /** 最新 SKILL 版本主键。 */
    @TableField("latest_version_id")
    private String latestVersionId;

    /** 记录创建时间，UTC。 */
    @TableField("created_at")
    private java.time.LocalDateTime createdAt;

    /** 记录更新时间，UTC。 */
    @TableField("updated_at")
    private java.time.LocalDateTime updatedAt;

    /** SKILL 类型：orchestrator 或 capability。 */
    @TableField("skill_type")
    private String skillType;
}
