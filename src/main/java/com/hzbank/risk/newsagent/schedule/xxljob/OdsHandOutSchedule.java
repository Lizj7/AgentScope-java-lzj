package com.hzbank.risk.newsagent.schedule.xxljob;


import com.hzbank.risk.newsagent.aop.annotation.XxlJobTrace;
import com.hzbank.risk.newsagent.dto.common.PmgOdsHandOutDTO;
import com.hzbank.risk.newsagent.service.common.persistent.PmgOdsHandOutService;
import com.xxl.job.core.context.XxlJobHelper;
import com.xxl.job.core.handler.annotation.XxlJob;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;

import java.util.List;

/**
 * ODS 自动抽数定时任务
 * 
 * @author kf0511
 * @date 2026/09/30
 */
@Slf4j
@Component
@RequiredArgsConstructor(onConstructor = @__(@Autowired))
public class OdsHandOutSchedule {

    private final PmgOdsHandOutService pmgOdsHandOutService;

    /**
     * ODS 自动抽数任务入口
     * 每天凌晨执行，从 PMG_ODS_HAND_OUT 表查询所有配置，自动抽取昨天的数据
     */
    @XxlJob("odsHandOutJob")
    @XxlJobTrace("ODS 自动抽数")
    public void odsHandOutJob() {
        String jobName = "odsHandOutJob";
        
        try {
            log.info("开始执行 ODS 自动抽数任务");
            XxlJobHelper.log("<br>----------- 开始执行 ODS 自动抽数任务 -----------");
            
            // 1. 从配置表查询所有抽数任务
            log.info("步骤 1: 查询抽数配置列表");
            XxlJobHelper.log("<br>----------- 步骤 1: 查询抽数配置列表 -----------");
            List<PmgOdsHandOutDTO> taskList = pmgOdsHandOutService.selectList();
            
            if (taskList == null || taskList.isEmpty()) {
                log.info("没有配置抽数任务，任务结束");
                XxlJobHelper.log("<br>----------- 没有配置抽数任务，任务结束 -----------");
                XxlJobHelper.handleSuccess("没有配置抽数任务");
                return;
            }
            
            log.info("查询到{}个抽数任务", taskList.size());
            XxlJobHelper.log("<br>----------- 查询到 " + taskList.size() + " 个抽数任务 -----------");
            
            for (PmgOdsHandOutDTO task : taskList) {
                log.info("任务 ID: {}, 源表：{}.{}, 目标表：{}.{}", 
                        task.getDispatcherId(), 
                        task.getSourceOwner(), task.getStableName(),
                        task.getTargetOwner(), task.getTtableName());
                XxlJobHelper.log("<br>&nbsp;&nbsp;任务 ID: " + task.getDispatcherId() + 
                                ", 源表：" + task.getSourceOwner() + "." + task.getStableName() +
                                ", 目标表：" + task.getTargetOwner() + "." + task.getTtableName());
            }
            
            // 2. 执行抽数（type=null 表示定时任务，会自动使用昨天日期）
            log.info("步骤 2: 执行抽数，业务日期：昨天（自动计算）");
            XxlJobHelper.log("<br>----------- 步骤 2: 执行抽数 -----------");
            XxlJobHelper.log("<br>----------- 业务日期：昨天（自动计算） -----------");
            
            pmgOdsHandOutService.handOut(null, taskList);
            
            log.info("ODS 自动抽数任务执行完成，共执行{}个任务", taskList.size());
            XxlJobHelper.log("<br>----------- ODS 自动抽数任务执行完成 -----------");
            XxlJobHelper.handleSuccess("ODS 自动抽数完成，共执行 " + taskList.size() + " 个任务");
            
        } catch (Exception e) {
            log.error("{}任务执行失败", jobName, e);
            XxlJobHelper.handleFail("任务执行失败：" + e.getMessage());
        }
    }
}
