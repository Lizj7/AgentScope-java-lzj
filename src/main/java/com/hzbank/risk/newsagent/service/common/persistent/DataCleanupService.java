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
     * 清理超过 15 天的智能体 NAS 临时文件（runtime-run-root 下各 session 的 tmp 目录）。
     *
     * @return 删除的文件数
     */
    int agentNasTmpCleanup();
}
