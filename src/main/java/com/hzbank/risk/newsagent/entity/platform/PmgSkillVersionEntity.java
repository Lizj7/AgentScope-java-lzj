package com.hzbank.risk.newsagent.entity.platform;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;

import lombok.Getter;
import lombok.Setter;

/** pmg_skill_version 表的持久化实体。 */
@Getter
@Setter
@TableName("pmg_skill_version")
public class PmgSkillVersionEntity {

    /** 记录主键 UUID。 */
    @TableId(value = "id", type = IdType.INPUT)
    private String id;

    /** SKILL 主键。 */
    @TableField("skill_id")
    private String skillId;

    /** SKILL 内递增版本号。 */
    @TableField("version_no")
    private Integer versionNo;

    /** 该版本 SKILL Markdown 正文。 */
    @TableField("markdown")
    private String markdown;

    /** 资源内容 SHA-256 校验值。 */
    @TableField("checksum")
    private String checksum;

    /** 对象状态，取值由相应业务流程定义。 */
    @TableField("status")
    private String status;

    /** 版本变更说明。 */
    @TableField("change_note")
    private String changeNote;

    /** 记录创建时间，UTC。 */
    @TableField("created_at")
    private java.time.LocalDateTime createdAt;

    /** 记录更新时间，UTC。 */
    @TableField("updated_at")
    private java.time.LocalDateTime updatedAt;
}
