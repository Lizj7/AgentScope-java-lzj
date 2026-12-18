package com.hzbank.risk.newsagent.service.common.persistent;

/** 数据清理服务接口，后续可扩展其他类型累积数据的清理。 */
public interface DataCleanupService {

    /**
     * 清理超过 15 天的智能体运行事件（jng_agent_run_event）。
     * 通过 session → run → event 关联保证数据完整性。
     *
     * @return 删除的行数
     */
    int agentRunEventCleanup();

    /**
     * 清理修改时间超过 N 天（platform.data-cleanup-retention-days，默认 15 天）的智能体 NAS 任务目录。
     * 目录结构：{workspaceRoot}/{operNo}/{conversationId}/tasks/{taskId}，
     * 按任务目录最后修改时间判断过期，递归删除整个任务目录及其下全部内容。
     *
     * @return 删除的文件数
     */
    int agentNasTmpCleanup();
}
