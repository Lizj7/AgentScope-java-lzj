package com.hzbank.risk.newsagent.mapper.platform.projection;

import lombok.Getter;
import lombok.Setter;

/** 排查名单 uid 与所属智能体任务标题的查询结果投影。 */
@Getter
@Setter
public class PatrolCustomerUidTitleProjection {

    /** 查询列 uid（报表级记录唯一标识）。 */
    private String uid;

    /** 查询列 title（所属智能体任务会话标题）。 */
    private String title;
}
