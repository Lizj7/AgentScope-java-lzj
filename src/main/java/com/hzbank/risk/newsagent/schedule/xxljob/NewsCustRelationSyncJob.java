package com.hzbank.risk.newsagent.schedule.xxljob;

import cn.hutool.core.collection.CollUtil;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.hzbank.micro.risk.auth.check.dto.outerface.CustSearchDTO;
import com.hzbank.risk.newsagent.aop.annotation.XxlJobTrace;
import com.hzbank.risk.newsagent.entity.po.BsgNewsCustRelation;
import com.hzbank.risk.newsagent.service.common.AuthProxyService;
import com.hzbank.risk.newsagent.service.po.BsgNewsCustRelationService;
import com.hzbank.risk.newsagent.util.ResultObject;
import com.xxl.job.core.context.XxlJobHelper;
import com.xxl.job.core.handler.annotation.XxlJob;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;

import java.util.List;

/**
 * 新闻舆情客户关系客户号同步定时任务
 * 调用 micro-risk-auth-check 的 lucene 接口，查询关联公司名称对应的客户号
 * 
 * @author kf0511
 * @date 2026/10/09
 */
@Slf4j
@Component
@RequiredArgsConstructor(onConstructor = @__(@Autowired))
public class NewsCustRelationSyncJob {

    private final BsgNewsCustRelationService newsCustRelationService;
    private final AuthProxyService authProxyService;

    /**
     * 同步关联公司客户号任务入口
     * 定期执行，查询未处理的记录，调用 lucene 接口匹配客户号并落库
     */
    @XxlJob("newsCustRelationSyncJob")
    @XxlJobTrace("舆情客户关系同步")
    public void newsCustRelationSyncJob() {
        String jobName = "newsCustRelationSyncJob";
        
        try {
            log.info("开始执行舆情客户关系同步任务");
            XxlJobHelper.log("<br>----------- 开始执行舆情客户关系同步任务 -----------");
            
            // 1. 查询待处理的记录（process_status = 'PENDING' 或 IS NULL）
            log.info("步骤 1: 查询待处理记录");
            XxlJobHelper.log("<br>----------- 步骤 1: 查询待处理记录 -----------");
            
            LambdaQueryWrapper<BsgNewsCustRelation> queryWrapper = new LambdaQueryWrapper<>();
            queryWrapper.and(wrapper -> 
                wrapper.eq(BsgNewsCustRelation::getProcessStatus, "PENDING")
                       .or().isNull(BsgNewsCustRelation::getProcessStatus)
                       .or().eq(BsgNewsCustRelation::getProcessStatus, "")
            );
            queryWrapper.orderByAsc(BsgNewsCustRelation::getId);
            queryWrapper.last("LIMIT 2000");
            List<BsgNewsCustRelation> pendingList = newsCustRelationService.list(queryWrapper);
            
            if (CollUtil.isEmpty(pendingList)) {
                log.info("没有待处理的记录，任务结束");
                XxlJobHelper.log("<br>----------- 没有待处理的记录，任务结束 -----------");
                XxlJobHelper.handleSuccess("没有待处理的记录");
                return;
            }
            
            log.info("查询到{}条待处理记录", pendingList.size());
            XxlJobHelper.log("<br>----------- 查询到 " + pendingList.size() + " 条待处理记录 -----------");
            
            // 2. 逐条处理
            int successCount = 0;
            int failCount = 0;
            
            for (BsgNewsCustRelation relation : pendingList) {
                try {
                    log.info("处理记录 ID: {}, 关联公司名称：{}", relation.getId(), relation.getRelatedCompanyName());
                    XxlJobHelper.log("<br>&nbsp;&nbsp;处理记录 ID: " + relation.getId() + 
                                    ", 关联公司名称：" + relation.getRelatedCompanyName());
                    
                    // 调用 lucene 接口查询客户信息
                    String companyName = relation.getRelatedCompanyName();
                    if (companyName == null || companyName.trim().isEmpty()) {
                        log.warn("关联公司名称为空，跳过处理，记录 ID: {}", relation.getId());
                        XxlJobHelper.log("<br>&nbsp;&nbsp;&nbsp;&nbsp;⚠️ 关联公司名称为空，跳过");
                        updateProcessStatus(relation, "FAIL", "关联公司名称为空");
                        failCount++;
                        continue;
                    }
                    
                    // 调用 AuthProxyService.searchCustList 查询客户
                    ResultObject<List<CustSearchDTO>> result = authProxyService.searchCustList(companyName);
                    
                    if (result == null || result.isFail() || CollUtil.isEmpty(result.getResult())) {
                        log.warn("未查询到客户信息，公司名称：{}, 记录 ID: {}", companyName, relation.getId());
                        XxlJobHelper.log("<br>&nbsp;&nbsp;&nbsp;&nbsp;⚠️ 未查询到客户信息");
                        updateProcessStatus(relation, "FAIL", "未查询到匹配的客户信息");
                        failCount++;
                        continue;
                    }
                    
                    List<CustSearchDTO> custList = result.getResult();
                    
                    // 取第一个匹配结果（最匹配的）
                    CustSearchDTO firstMatch = custList.get(0);
                    String customerNo = firstMatch.getCustomerNo();
                    
                    log.info("匹配成功，公司名称：{}, 客户号：{}", companyName, customerNo);
                    XxlJobHelper.log("<br>&nbsp;&nbsp;&nbsp;&nbsp;✅ 匹配成功，客户号：" + customerNo);
                    
                    // 更新记录
                    relation.setRelatedCompanyCustNo(customerNo);
                    relation.setProcessStatus("SUCCESS");
                    relation.setProcessErrorMsg(null);
                    newsCustRelationService.updateById(relation);
                    
                    successCount++;
                    
                } catch (Exception e) {
                    log.error("处理记录失败，记录 ID: {}", relation.getId(), e);
                    XxlJobHelper.log("<br>&nbsp;&nbsp;&nbsp;&nbsp;❌ 处理失败：" + e.getMessage());
                    updateProcessStatus(relation, "FAIL", "处理异常：" + e.getMessage());
                    failCount++;
                }
            }
            
            log.info("任务执行完成，成功：{}, 失败：{}", successCount, failCount);
            XxlJobHelper.log("<br>----------- 任务执行完成 -----------");
            XxlJobHelper.log("<br>----------- 成功：" + successCount + ", 失败：" + failCount + " -----------");
            
            XxlJobHelper.handleSuccess("同步完成，成功：" + successCount + ", 失败：" + failCount);
            
        } catch (Exception e) {
            log.error("{}任务执行失败", jobName, e);
            XxlJobHelper.handleFail("任务执行失败：" + e.getMessage());
        }
    }
    
    /**
     * 更新处理状态
     */
    private void updateProcessStatus(BsgNewsCustRelation relation, String status, String errorMsg) {
        relation.setProcessStatus(status);
        relation.setProcessErrorMsg(errorMsg != null && errorMsg.length() > 512 
                ? errorMsg.substring(0, 512) : errorMsg);
        newsCustRelationService.updateById(relation);
    }
}
