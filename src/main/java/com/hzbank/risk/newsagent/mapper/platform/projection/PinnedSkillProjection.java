package com.hzbank.risk.newsagent.mapper.platform.projection;

import lombok.Getter;
import lombok.Setter;

/** 固定版本 SKILL 内容与父 SKILL 名称、说明和类型的联表查询结果。 */
@Getter
@Setter
public class PinnedSkillProjection {

    /** 查询列 id。 */
    private String id;

    /** 查询列 skill_id。 */
    private String skillId;

    /** 查询列 version_no。 */
    private int versionNo;

    /** 查询列 markdown。 */
    private String markdown;

    /** 查询列 checksum。 */
    private String checksum;

    /** 查询列 status。 */
    private String status;

    /** 查询列 name。 */
    private String name;

    /** 查询列 description。 */
    private String description;

    /** 查询列 skill_type。 */
    private String skillType;
}
