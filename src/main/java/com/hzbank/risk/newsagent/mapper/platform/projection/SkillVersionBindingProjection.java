package com.hzbank.risk.newsagent.mapper.platform.projection;

import lombok.Getter;
import lombok.Setter;

/** 待绑定 SKILL 版本与父 SKILL 名称、类型的联表校验结果。 */
@Getter
@Setter
public class SkillVersionBindingProjection {

    /** 查询列 id。 */
    private String id;

    /** 查询列 skill_id。 */
    private String skillId;

    /** 查询列 version_no。 */
    private int versionNo;

    /** 查询列 skill_name。 */
    private String skillName;

    /** 查询列 skill_type。 */
    private String skillType;
}
