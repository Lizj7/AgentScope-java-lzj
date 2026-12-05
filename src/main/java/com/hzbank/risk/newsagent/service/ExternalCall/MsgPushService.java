package com.hzbank.risk.newsagent.service.ExternalCall;

import java.util.List;

/**
 * 消息推送工具服务接口：智能体任务完成后向会话发起人推送完成通知并留痕。
 * <p>
 * 本功能与 MCP 调用无关，属 utility 域；SQL 全部走 XML（不使用 BaseMapper 内置方法）。
 *
 * @author cbow
 */
public interface MsgPushService {

    /**
     * 智能体任务完成后向会话发起人推送完成通知并落库留痕。
     * <p>
     * sessionId/runId 由本方法内部从数据库查询（最新成功任务的 task_session_id、该 session 最新 run），不再外部传入。
     *
     * @param conversationId 会话ID（必填）
     */
    void notifyTaskCompleted(String conversationId);

    /**
     * 将舆情排查任务知会消息推送给指定接收人集合并落库留痕。
     * <p>
     * 消息模板「有舆情排查任务知会您：{title}。」由下游按 msgTitle 编号路由；title 由调用方直接传入。
     * sessionId 通过 uid 关联 bsg_news_patrol_customers 表查询获得。
     *
     * @param uid     报表唯一标识（必填），用于关联查询 sessionId
     * @param title   消息标题（必填），作为模板占位值
     * @param operNos 接收人操作员编号集合（必填，至少一个非空白元素；trim、去重保序）
     */
    void notifyTaskToUsers(String uid, String title, List<String> operNos);
}
