package com.hzbank.risk.newsagent.entity.platform;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;

import lombok.Getter;
import lombok.Setter;

/** jng_skill_builder_message 表的持久化实体。 */
@Getter
@Setter
@TableName("jng_skill_builder_message")
public class JngSkillBuilderMessageEntity {

    /** 记录主键 UUID。 */
    @TableId(value = "id", type = IdType.INPUT)
    private String id;

    /** 所属会话主键。 */
    @TableField("session_id")
    private String sessionId;

    /** 父对象内单调递增顺序号。 */
    @TableField("sequence_no")
    private Integer sequenceNo;

    /** 消息角色，如 user、assistant 或 tool。 */
    @TableField("role")
    private String role;

    /** 文本内容或资源正文。 */
    @TableField("content")
    private String content;

    /** 扩展元数据，保留模拟标记与未知字段。 */
    @TableField("metadata_json")
    private String metadataJson;

    /** 记录创建时间，UTC。 */
    @TableField("created_at")
    private java.time.LocalDateTime createdAt;
}
