package com.hzbank.risk.newsagent.schedule.xxljob;

import com.hzbank.risk.newsagent.aop.annotation.XxlJobTrace;
import com.hzbank.risk.newsagent.service.common.persistent.DataCleanupService;
import com.xxl.job.core.context.XxlJobHelper;
import com.xxl.job.core.handler.annotation.XxlJob;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;

/** 数据清理定时任务（后续可扩展其他类型累积数据的清理方法）。 */
@Slf4j
@Component
@RequiredArgsConstructor(onConstructor = @__(@Autowired))
public class DataCleanupSchedule {

    private final DataCleanupService dataCleanupService;

    /**
     * 清理超过 15 天的智能体运行事件（jng_agent_run_event）
     */
    @XxlJob("agentRunEventCleanup")
    @XxlJobTrace("智能体运行事件清理")
    public void agentRunEventCleanup() {
        String jobName = "agentRunEventCleanup";

        try {
            log.info("开始执行智能体运行事件清理任务");
            XxlJobHelper.log("<br>----------- 开始执行智能体运行事件清理任务 -----------");

            int deletedCount = dataCleanupService.agentRunEventCleanup();

            log.info("智能体运行事件清理完成，删除 {} 条记录", deletedCount);
            XxlJobHelper.log("<br>----------- 清理完成，删除 " + deletedCount + " 条记录 -----------");
            XxlJobHelper.handleSuccess("智能体运行事件清理完成，删除 " + deletedCount + " 条记录");

        } catch (Exception e) {
            log.error("{}任务执行失败", jobName, e);
            XxlJobHelper.handleFail("任务执行失败：" + e.getMessage());
        }
    }

    @XxlJob("agentNasTmpCleanup")
    @XxlJobTrace("智能体NAS临时文件清理")
    public void agentNasTmpCleanup() {
        String jobName = "agentNasTmpCleanup";

        try {
            log.info("开始执行 NAS 临时文件清理任务");
            XxlJobHelper.log("<br>----------- 开始执行 NAS 临时文件清理任务 -----------");

            int deletedCount = dataCleanupService.agentNasTmpCleanup();

            log.info("NAS 临时文件清理完成，删除 {} 个文件", deletedCount);
            XxlJobHelper.log("<br>----------- 清理完成，删除 " + deletedCount + " 个文件 -----------");
            XxlJobHelper.handleSuccess("NAS 临时文件清理完成，删除 " + deletedCount + " 个文件");

        } catch (Exception e) {
            log.error("{}任务执行失败", jobName, e);
            XxlJobHelper.handleFail("任务执行失败：" + e.getMessage());
        }
    }

}
