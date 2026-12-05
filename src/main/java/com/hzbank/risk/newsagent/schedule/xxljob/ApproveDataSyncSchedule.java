package com.hzbank.risk.newsagent.schedule.xxljob;

import cn.hutool.core.util.StrUtil;
import com.alibaba.fastjson.JSON;
import com.alibaba.fastjson.JSONObject;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.hzbank.risk.newsagent.aop.annotation.XxlJobTrace;
import com.hzbank.risk.newsagent.entity.po.ApproveCustMainBiz;
import com.hzbank.risk.newsagent.entity.po.ApproveEffectDueFile;
import com.hzbank.risk.newsagent.entity.po.BsgNewsFileDetail;
import com.hzbank.risk.newsagent.mapper.po.ApproveCustMainBizMapper;
import com.hzbank.risk.newsagent.mapper.po.ApproveEffectDueFileMapper;
import com.hzbank.risk.newsagent.service.po.BsgNewsFileDetailService;
import com.xxl.job.core.context.XxlJobHelper;
import com.xxl.job.core.handler.annotation.XxlJob;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

/**
 * 舆情数据同步定时任务 - 从 APPROVE 表同步数据到 bsg_news_file_detail
 */
@Slf4j
@Component
@RequiredArgsConstructor(onConstructor = @__(@Autowired))
public class ApproveDataSyncSchedule {

    private final ApproveCustMainBizMapper approveCustMainBizMapper;
    private final ApproveEffectDueFileMapper approveEffectDueFileMapper;
    private final BsgNewsFileDetailService bsgNewsFileDetailService;

    private static final String DATA_SOURCE_STRUCTURE = "structure_data";
    private static final String DATA_SOURCE_FILE = "file";

    /**
     * 从 APPROVE 表同步数据到 bsg_news_file_detail
     */
    @XxlJob("approveDataSync")
    @XxlJobTrace("APPROVE 数据同步")
    public void approveDataSync() {
        String jobName = "approveDataSync";
        
        try {
            XxlJobHelper.log("<br>----------- 开始执行 APPROVE 数据同步任务 -----------");
            
            // 1. 同步结构化数据（客户主营业务报表）- 全表处理
            XxlJobHelper.log("<br>----------- 步骤 1: 同步结构化数据 -----------");
            syncStructureData();
            
            // 2. 同步文件数据（生效协议尽调报告附件表）- 全表处理
            XxlJobHelper.log("<br>----------- 步骤 2: 同步文件数据 -----------");
            syncFileData();
            
            XxlJobHelper.log("<br>----------- APPROVE 数据同步任务执行完成 -----------");
            XxlJobHelper.handleSuccess("APPROVE 数据同步完成");
            
        } catch (Exception e) {
            log.error("{}任务执行失败", jobName, e);
            XxlJobHelper.handleFail("任务执行失败：" + e.getMessage());
        }
    }
    
    /**
     * 同步结构化数据（客户主营业务报表）- 全表处理
     * 根据客户号 + 协议号分组，将 INDEX_KEY 和 INDEX_VALUES 转换为 JSON 存储到 relation_info
     */
    private void syncStructureData() {
        log.info("开始同步结构化数据（客户主营业务报表）");
        XxlJobHelper.log("<br>--- 开始同步结构化数据（客户主营业务报表） ---");
        
        List<ApproveCustMainBiz> bizList = approveCustMainBizMapper.selectByDateRange(null, null);
        
        if (bizList == null || bizList.isEmpty()) {
            log.info("结构化数据源表中没有数据");
            XxlJobHelper.log("<br>--- 结构化数据源表中没有数据，跳过 ---");
            return;
        }
        
        log.info("查询到{}条结构化数据", bizList.size());
        XxlJobHelper.log("<br>--- 查询到 " + bizList.size() + " 条结构化数据 ---");
        
        // 按 客户号 + 协议号 分组
        Map<String, List<ApproveCustMainBiz>> groupedMap = bizList.stream()
                .collect(Collectors.groupingBy(b -> b.getObjNo() + "_" + b.getAgreementNo()));
        
        log.info("按客户号 + 协议号分组后，共{}组", groupedMap.size());
        XxlJobHelper.log("<br>--- 按客户号 + 协议号分组后，共 " + groupedMap.size() + " 组 ---");
        
        int insertCount = 0;
        int skipCount = 0;
        int errorCount = 0;
        
        for (Map.Entry<String, List<ApproveCustMainBiz>> entry : groupedMap.entrySet()) {
            String key = entry.getKey();
            List<ApproveCustMainBiz> groupList = entry.getValue();
            
            if (groupList.isEmpty()) {
                continue;
            }
            
            ApproveCustMainBiz first = groupList.get(0);
            String objNo = first.getObjNo();
            String agreementNo = first.getAgreementNo();
            
            // 检查是否已存在
            BsgNewsFileDetail existing = bsgNewsFileDetailService.selectByAgreementAndCust(
                    agreementNo, objNo, DATA_SOURCE_STRUCTURE);
            
            if (existing != null) {
                skipCount++;
                log.debug("结构化数据已存在，跳过：agreementNo={}, objNo={}", agreementNo, objNo);
                XxlJobHelper.log("<br>--- [跳过] 结构化数据已存在：agreementNo=" + agreementNo + ", objNo=" + objNo + " ---");
                continue;
            }
            
            // 将 INDEX_KEY 和 INDEX_VALUES 转换为 JSON
            Map<String, String> relationMap = new HashMap<>();
            for (ApproveCustMainBiz biz : groupList) {
                if (StrUtil.isNotBlank(biz.getIndexKey()) && StrUtil.isNotBlank(biz.getIndexValues())) {
                    relationMap.put(biz.getIndexKey(), biz.getIndexValues());
                }
            }
            
            String relationInfoJson = JSON.toJSONString(relationMap);
            
            // 构建 BsgNewsFileDetail 对象
            BsgNewsFileDetail fileDetail = new BsgNewsFileDetail();
            fileDetail.setAgreementNo(agreementNo);
            fileDetail.setBatNo(""); // 结构化数据 batNo 为空字符串
            fileDetail.setCustNo(objNo);
            fileDetail.setCustName(""); // 源表没有客户名称，留空
            fileDetail.setFileName(""); // 源表没有文件名，置空
            fileDetail.setCustType(2); // 默认为企业
            fileDetail.setDataSource(DATA_SOURCE_STRUCTURE);
            fileDetail.setRelationInfo(relationInfoJson);
            fileDetail.setStatus(0); // 未处理
            fileDetail.setPriority(1);
            
            try {
                bsgNewsFileDetailService.save(fileDetail);
                insertCount++;
                log.info("插入结构化数据成功：agreementNo={}, objNo={}", agreementNo, objNo);
                XxlJobHelper.log("<br>--- [成功] 插入结构化数据：agreementNo=" + agreementNo + ", objNo=" + objNo + " ---");
            } catch (Exception e) {
                errorCount++;
                log.error("插入结构化数据失败：agreementNo={}, objNo={}", agreementNo, objNo, e);
                XxlJobHelper.log("<br>--- [失败] 插入结构化数据失败：agreementNo=" + agreementNo + ", objNo=" + objNo + " | 错误：" + e.getMessage() + " ---");
            }
        }
        
        log.info("结构化数据同步完成，插入{}条，跳过{}条，失败{}条", insertCount, skipCount, errorCount);
        XxlJobHelper.log("<br>--- 结构化数据同步完成：插入=" + insertCount + ", 跳过=" + skipCount + ", 失败=" + errorCount + " ---");
    }
    
    /**
     * 同步文件数据（生效协议尽调报告附件表）- 全表处理
     */
    private void syncFileData() {
        log.info("开始同步文件数据（生效协议尽调报告附件表）");
        XxlJobHelper.log("<br>--- 开始同步文件数据（生效协议尽调报告附件表） ---");
        
        List<ApproveEffectDueFile> fileList = approveEffectDueFileMapper.selectByDateRange(null, null);
        
        if (fileList == null || fileList.isEmpty()) {
            log.info("文件数据源表中没有数据");
            XxlJobHelper.log("<br>--- 文件数据源表中没有数据，跳过 ---");
            return;
        }
        
        log.info("查询到{}条文件数据", fileList.size());
        XxlJobHelper.log("<br>--- 查询到 " + fileList.size() + " 条文件数据 ---");
        
        int insertCount = 0;
        int skipCount = 0;
        int errorCount = 0;
        
        for (ApproveEffectDueFile effectFile : fileList) {
            String objNo = effectFile.getObjNo();
            String agreementNo = effectFile.getAgreementNo();
            String batNo = effectFile.getBatNo();
            
            // 检查是否已存在（按协议号 + 客户号 + 数据来源）
            BsgNewsFileDetail existing = bsgNewsFileDetailService.selectByAgreementAndCust(
                    agreementNo, objNo, DATA_SOURCE_FILE);
            
            if (existing != null) {
                skipCount++;
                log.debug("文件数据已存在，跳过：agreementNo={}, objNo={}", agreementNo, objNo);
                XxlJobHelper.log("<br>--- [跳过] 文件数据已存在：agreementNo=" + agreementNo + ", objNo=" + objNo + ", batNo=" + batNo + " ---");
                continue;
            }
            
            // 构建 BsgNewsFileDetail 对象
            BsgNewsFileDetail fileDetail = new BsgNewsFileDetail();
            fileDetail.setAgreementNo(agreementNo);
            fileDetail.setBatNo(batNo);
            fileDetail.setCustNo(objNo);
            fileDetail.setCustName(""); // 源表没有客户名称，留空
            fileDetail.setFileName(""); // 源表没有文件名，先置空
            fileDetail.setCustType(2); // 默认为企业
            fileDetail.setDataSource(DATA_SOURCE_FILE);
            fileDetail.setStatus(0); // 未处理
            fileDetail.setPriority(1);
            
            try {
                bsgNewsFileDetailService.save(fileDetail);
                insertCount++;
                log.info("插入文件数据成功：agreementNo={}, objNo={}, batNo={}", agreementNo, objNo, batNo);
                XxlJobHelper.log("<br>--- [成功] 插入文件数据：agreementNo=" + agreementNo + ", objNo=" + objNo + ", batNo=" + batNo + " ---");
            } catch (Exception e) {
                errorCount++;
                log.error("插入文件数据失败：agreementNo={}, objNo={}, batNo={}", agreementNo, objNo, batNo, e);
                XxlJobHelper.log("<br>--- [失败] 插入文件数据失败：agreementNo=" + agreementNo + ", objNo=" + objNo + ", batNo=" + batNo + " | 错误：" + e.getMessage() + " ---");
            }
        }
        
        log.info("文件数据同步完成，插入{}条，跳过{}条，失败{}条", insertCount, skipCount, errorCount);
        XxlJobHelper.log("<br>--- 文件数据同步完成：插入=" + insertCount + ", 跳过=" + skipCount + ", 失败=" + errorCount + " ---");
    }
    
    /**
     * 获取 XXL-JOB 传入的参数
     */
    private String getJobParam(String paramName) {
        String jobParams = XxlJobHelper.getJobParam();
        if (StrUtil.isBlank(jobParams)) {
            return null;
        }
        
        try {
            JSONObject params = JSON.parseObject(jobParams);
            return params.getString(paramName);
        } catch (Exception e) {
            log.warn("解析 JOB 参数失败：{}", jobParams, e);
            return null;
        }
    }
}
