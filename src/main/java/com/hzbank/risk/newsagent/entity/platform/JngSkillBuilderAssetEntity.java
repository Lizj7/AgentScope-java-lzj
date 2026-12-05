package com.hzbank.risk.newsagent.entity.platform;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;

import lombok.Getter;
import lombok.Setter;

/** jng_skill_builder_asset 表的持久化实体。 */
@Getter
@Setter
@TableName("jng_skill_builder_asset")
public class JngSkillBuilderAssetEntity {

    /** 记录主键 UUID。 */
    @TableId(value = "id", type = IdType.INPUT)
    private String id;

    /** 所属会话主键。 */
    @TableField("session_id")
    private String sessionId;

    /** 资源类型，如脚本、参考资料或资产。 */
    @TableField("resource_type")
    private String resourceType;

    /** SKILL 包内资源相对路径。 */
    @TableField("relative_path")
    private String relativePath;

    /** 文本内容或资源正文。 */
    @TableField("content")
    private String content;

    /** 资源 MIME 类型。 */
    @TableField("media_type")
    private String mediaType;

    /** 资源大小，字节。 */
    @TableField("size_bytes")
    private Integer sizeBytes;

    /** 资源内容 SHA-256 校验值。 */
    @TableField("checksum")
    private String checksum;

    /** 记录创建时间，UTC。 */
    @TableField("created_at")
    private java.time.LocalDateTime createdAt;

    /** 对象存储键，历史内联资源可为空。 */
    @TableField("object_key")
    private String objectKey;
}
