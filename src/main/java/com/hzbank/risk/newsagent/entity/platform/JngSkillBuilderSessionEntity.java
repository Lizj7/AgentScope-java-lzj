package com.hzbank.risk.newsagent.entity.platform;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;

import lombok.Getter;
import lombok.Setter;

/** jng_skill_builder_session 表的持久化实体。 */
@Getter
@Setter
@TableName("jng_skill_builder_session")
public class JngSkillBuilderSessionEntity {

    /** 记录主键 UUID。 */
    @TableId(value = "id", type = IdType.INPUT)
    private String id;

    /** 会话标题。 */
    @TableField("title")
    private String title;

    /** 对象状态，取值由相应业务流程定义。 */
    @TableField("status")
    private String status;

    /** 构建器建议的内部名称。 */
    @TableField("suggested_name")
    private String suggestedName;

    /** 构建器建议的显示名称。 */
    @TableField("suggested_display_name")
    private String suggestedDisplayName;

    /** 构建器建议的 SKILL 描述。 */
    @TableField("suggested_description")
    private String suggestedDescription;

    /** SKILL 构建草稿 Markdown。 */
    @TableField("draft_markdown")
    private String draftMarkdown;

    /** SKILL 草稿就绪评分，0 到 100。 */
    @TableField("readiness")
    private Integer readiness;

    /** 构建 SKILL 尚缺信息数组。 */
    @TableField("missing_information_json")
    private String missingInformationJson;

    /** 草稿资源结构。 */
    @TableField("resource_structure_json")
    private String resourceStructureJson;

    /** 构建结果发布的 SKILL 主键。 */
    @TableField("published_skill_id")
    private String publishedSkillId;

    /** 记录创建时间，UTC。 */
    @TableField("created_at")
    private java.time.LocalDateTime createdAt;

    /** 记录更新时间，UTC。 */
    @TableField("updated_at")
    private java.time.LocalDateTime updatedAt;

    /** 构建器建议的 SKILL 类型。 */
    @TableField("suggested_skill_type")
    private String suggestedSkillType;
}
