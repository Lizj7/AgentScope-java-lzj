package com.hzbank.risk.newsagent.mapper.platform.projection;

import lombok.Getter;
import lombok.Setter;

import java.time.LocalDateTime;

/** 会话下最新一笔成功智能体任务的标题与完成时间查询结果投影。 */
@Getter
@Setter
public class LatestTaskTitleProjection {

    /** 查询列 title（智能体任务会话标题，作为推送消息内容）。 */
    private String title;

    /** 查询列 finished_at（智能体任务完成时间，作为模板 dealTime 占位值）。 */
    private LocalDateTime finishedAt;

    /** 查询列 session_id（最新成功任务的 task_session_id，留痕用）。 */
    private String sessionId;
}
