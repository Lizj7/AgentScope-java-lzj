package com.hzbank.risk.newsagent.mapper.platform.projection;

import lombok.Getter;
import lombok.Setter;

/** 智能体 SKILL 绑定与 SKILL 名称、类型、版本号的联表查询结果。 */
@Getter
@Setter
public class AgentSkillBindingProjection {

    /** 查询列 agent_id。 */
    private String agentId;

    /** 查询列 id。 */
    private String id;

    /** 查询列 skill_id。 */
    private String skillId;

    /** 查询列 skill_version_id。 */
    private String skillVersionId;

    /** 查询列 enabled。 */
    private boolean enabled;

    /** 查询列 binding_role。 */
    private String bindingRole;

    /** 查询列 skill_type。 */
    private String skillType;

    /** 查询列 skill_name。 */
    private String skillName;

    /** 查询列 skill_display_name。 */
    private String skillDisplayName;

    /** 查询列 version_no。 */
    private int versionNo;
}
