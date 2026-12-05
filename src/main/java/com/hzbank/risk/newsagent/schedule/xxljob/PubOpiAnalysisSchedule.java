package com.hzbank.risk.newsagent.schedule.xxljob;

import cn.hutool.core.util.StrUtil;
import com.alibaba.fastjson.JSON;
import com.alibaba.fastjson.JSONArray;
import com.alibaba.fastjson.JSONObject;
import com.hzbank.ecm.client.bm.dto.BatchBeanDto;
import com.hzbank.ecm.client.bm.dto.BatchContentDto;
import com.hzbank.ecm.client.bm.dto.FileBeanDto;
import com.hzbank.ecm.client.bm.entity.BmEcmObject;
import com.hzbank.risk.newsagent.aop.annotation.XxlJobTrace;
import com.hzbank.risk.newsagent.constant.FileConstant;
import com.hzbank.risk.newsagent.entity.po.BsgNewsCustRelation;
import com.hzbank.risk.newsagent.entity.po.BsgNewsFileDetail;
import com.hzbank.risk.newsagent.service.po.BsgNewsCustRelationService;
import com.hzbank.risk.newsagent.service.po.BsgNewsFileDetailService;
import com.hzbank.risk.newsagent.util.EcmForAntiFraudUtils;
import com.hzbank.risk.newsagent.util.FileAnalyzeUtils;
import com.hzbank.risk.newsagent.util.StructureAnalyzeUtils;
import com.xxl.job.core.context.XxlJobHelper;
import com.xxl.job.core.handler.annotation.XxlJob;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import java.io.File;
import java.io.InputStream;
import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/**
 * 舆情分析定时任务 - 支持文件来源和结构化数据来源
 */
@Slf4j
@Component
@RequiredArgsConstructor(onConstructor = @__(@Autowired))
public class PubOpiAnalysisSchedule {

    private final BsgNewsFileDetailService bsgNewsFileDetailService;
    private final BsgNewsCustRelationService bsgNewsCustRelationService;

    @Value("${opi-ecm.model-id:001403}")
    private String ecmModelId;

    /**
     * 舆情分析定时任务入口
     */
    @XxlJob("downloadOpiWordFile")
    @XxlJobTrace("舆情分析文件")
    public void downloadOpiWordFile() {
        String jobName = "downloadOpiWordFile";
        
        try {
            log.info("<br>----------- 开始执行舆情分析文件处理任务 -----------");
            XxlJobHelper.log("<br>----------- 开始执行舆情分析文件处理任务 -----------");
            
            BsgNewsFileDetail fileDetail = bsgNewsFileDetailService.selectOneToProcess();
            
            if (fileDetail == null) {
                log.info("<br>----------- 没有待处理的记录，任务结束 -----------");
                XxlJobHelper.log("<br>----------- 没有待处理的记录，任务结束 -----------");
                XxlJobHelper.handleSuccess("没有待处理的记录");
                return;
            }
            
            String agreementNo = fileDetail.getAgreementNo();
            String custNo = fileDetail.getCustNo();
            String dataSource = fileDetail.getDataSource();
            String batNo = fileDetail.getBatNo();
            
            XxlJobHelper.log("<br>----------- 查询到待处理记录 -----------");
            XxlJobHelper.log("<br>&nbsp;&nbsp;协议号：" + agreementNo);
            XxlJobHelper.log("<br>&nbsp;&nbsp;客户号：" + custNo);
            XxlJobHelper.log("<br>&nbsp;&nbsp;数据来源：" + dataSource);
            XxlJobHelper.log("<br>&nbsp;&nbsp;批次号：" + batNo);
            XxlJobHelper.log("<br>----------------------------------------------");
            
            if ("structure_data".equals(dataSource)) {
                XxlJobHelper.log("<br>----------- 数据来源类型：结构化数据，开始处理 -----------");
                log.info("<br>----------- 数据来源类型：结构化数据，开始处理 -----------");
                processStructureData(fileDetail);
            } else if ("file".equals(dataSource)) {
                XxlJobHelper.log("<br>----------- 数据来源类型：文件数据，开始处理 -----------");
                log.info("<br>----------- 数据来源类型：文件数据，开始处理 -----------");
                processFileData(fileDetail);
            } else {
                log.error("未知的数据来源类型：{}", dataSource);
                bsgNewsFileDetailService.updateStatusToErrorByAgreementAndCust(
                    agreementNo, custNo, dataSource, "未知的数据来源类型：" + dataSource);
                XxlJobHelper.handleFail("未知的数据来源类型：" + dataSource);
            }
            
        } catch (Exception e) {
            log.error("{}任务执行失败", jobName, e);
            XxlJobHelper.handleFail("任务执行失败：" + e.getMessage());
        }
    }
    
    /**
     * 处理结构化数据（先调用接口，成功后再保存上下游关系）
     */
    private void processStructureData(BsgNewsFileDetail fileDetail) {
        String agreementNo = fileDetail.getAgreementNo();
        String custNo = fileDetail.getCustNo();
        String custName = fileDetail.getCustName();
        String relationInfoJson = fileDetail.getRelationInfo();
        
        log.info("处理结构化数据：agreementNo={}, custNo={}", agreementNo, custNo);
        XxlJobHelper.log("<br>--- 开始处理结构化数据 ---");
        XxlJobHelper.log("<br>&nbsp;&nbsp;协议号：" + agreementNo);
        XxlJobHelper.log("<br>&nbsp;&nbsp;客户号：" + custNo);
        
        try {
            JSONObject relationInfo = JSON.parseObject(relationInfoJson);
            
            String industry = relationInfo.getString("industry");
            String mainBiz = relationInfo.getString("mainBiz");
            
            // 字段为空时传空字符串，由接口层处理
            industry = StrUtil.isNotBlank(industry) ? industry : "";
            mainBiz = StrUtil.isNotBlank(mainBiz) ? mainBiz : "";
            
            log.info("行业：{}, 主营业务：{}", industry, mainBiz);
            XxlJobHelper.log("<br>&nbsp;&nbsp;行业：" + (StrUtil.isNotBlank(industry) ? industry : "空"));
            XxlJobHelper.log("<br>&nbsp;&nbsp;主营业务：" + (StrUtil.isNotBlank(mainBiz) ? mainBiz : "空"));
            XxlJobHelper.log("<br>--- 调用结构化数据分析接口 ---");
            
            String result = StructureAnalyzeUtils.analyze(agreementNo, custName, mainBiz, industry);
            JSONObject resultJson = StrUtil.isNotBlank(result) ? JSON.parseObject(result) : null;
            
            if (resultJson == null || !resultJson.getBooleanValue("success")) {
                log.error("结构化数据分析接口返回失败：{}", result);
                XxlJobHelper.log("<br>--- [失败] 结构化数据分析接口返回失败 ---");
                bsgNewsFileDetailService.updateStatusToErrorByAgreementAndCust(
                    agreementNo, custNo, "structure_data", "接口返回失败：" + result);
                XxlJobHelper.handleFail("结构化数据分析失败：" + result);
                return;
            }
            
            log.info("结构化数据分析成功，task_id={}", resultJson.getString("task_id"));
            XxlJobHelper.log("<br>--- [成功] 结构化数据分析接口返回成功，task_id=" + resultJson.getString("task_id") + " ---");
            XxlJobHelper.log("<br>--- 保存客户关系 ---");
            
            List<BsgNewsCustRelation> relations = saveRelations(fileDetail, relationInfo);
            
            log.info("保存客户关系{}条", relations != null ? relations.size() : 0);
            XxlJobHelper.log("<br>--- [成功] 保存 " + (relations != null ? relations.size() : 0) + " 条客户关系 ---");
            
            bsgNewsFileDetailService.updateStatusToProcessed(
                agreementNo, custNo, "structure_data", "处理成功，task_id=" + resultJson.getString("task_id"));
            XxlJobHelper.handleSuccess("结构化数据分析成功，task_id=" + resultJson.getString("task_id"));
            log.info("结构化数据分析成功，task_id=" + resultJson.getString("task_id"));
            
        } catch (Exception e) {
            log.error("处理结构化数据失败", e);
            XxlJobHelper.log("<br>--- [失败] 处理结构化数据异常：" + e.getMessage() + " ---");
            bsgNewsFileDetailService.updateStatusToErrorByAgreementAndCust(
                agreementNo, custNo, "structure_data", "处理失败：" + e.getMessage());
            XxlJobHelper.handleFail("处理失败：" + e.getMessage());
        }
    }
    
    /**
     * 处理文件数据（仅处理 PDF 和 DOCX 格式，不下载文件到本地）
     */
    private void processFileData(BsgNewsFileDetail fileDetail) {
        String agreementNo = fileDetail.getAgreementNo();
        String custNo = fileDetail.getCustNo();
        String batNo = fileDetail.getBatNo();
        String dataSource = fileDetail.getDataSource();
        String custName = fileDetail.getCustName();
        
        log.info("处理文件数据：agreementNo={}, custNo={}, batNo={}", agreementNo, custNo, batNo);
        XxlJobHelper.log("<br>--- 开始处理文件数据 ---");
        XxlJobHelper.log("<br>&nbsp;&nbsp;协议号：" + agreementNo);
        XxlJobHelper.log("<br>&nbsp;&nbsp;客户号：" + custNo);
        XxlJobHelper.log("<br>&nbsp;&nbsp;批次号：" + batNo);
        
        if (StrUtil.isBlank(batNo)) {
            log.error("文件数据来源缺少批次号");
            XxlJobHelper.log("<br>--- [失败] 文件数据来源缺少批次号 ---");
            bsgNewsFileDetailService.updateStatusToErrorByAgreementAndCust(
                agreementNo, custNo, dataSource, "缺少批次号");
            XxlJobHelper.handleFail("缺少批次号");
            return;
        }
        
        try {
            log.info("查询 ECM 批次信息，batNo={}", batNo);
            XxlJobHelper.log("<br>--- 查询 ECM 批次信息 ---");
            BatchBeanDto batchBeanDto = EcmForAntiFraudUtils.queryOpi(batNo);
            if (batchBeanDto == null || batchBeanDto.getContents() == null || batchBeanDto.getContents().isEmpty()) {
                log.warn("未找到批次信息，batNo={}", batNo);
                XxlJobHelper.log("<br>--- [失败] 未找到批次信息 ---");
                bsgNewsFileDetailService.updateStatusToErrorByAgreementAndCust(
                    agreementNo, custNo, dataSource, "未找到批次信息");
                XxlJobHelper.handleFail("未找到批次信息");
                return;
            }
            
            log.info("查询到 ECM 批次信息");
            XxlJobHelper.log("<br>--- [成功] 查询到 ECM 批次信息 ---");
            
            List<FileBeanDto> allFiles = new ArrayList<>();
            for (BatchContentDto content : batchBeanDto.getContents()) {
                if (content.getFileBeans() != null) {
                    allFiles.addAll(content.getFileBeans());
                }
            }
            
            if (allFiles.isEmpty()) {
                log.warn("批次中没有文件，batNo={}", batNo);
                XxlJobHelper.log("<br>--- [失败] 批次中没有文件 ---");
                bsgNewsFileDetailService.updateStatusToErrorByAgreementAndCust(
                    agreementNo, custNo, dataSource, "批次中没有文件");
                XxlJobHelper.handleFail("批次中没有文件");
                return;
            }
            
            if (allFiles.size() > 1) {
                log.warn("批次中存在多个文件（{}个），跳过处理，batNo={}", allFiles.size(), batNo);
                XxlJobHelper.log("<br>--- [跳过] 批次中存在多个文件（" + allFiles.size() + "个），无法处理 ---");
                bsgNewsFileDetailService.updateStatusToErrorByAgreementAndCust(
                    agreementNo, custNo, dataSource, "批次中存在多个文件（" + allFiles.size() + "个），无法处理");
                XxlJobHelper.handleSuccess("批次中存在多个文件，已跳过：" + batNo);
                return;
            }
            
            FileBeanDto fileBean = allFiles.get(0);
            String currentFileNo = fileBean.getFileNo();
            String format = fileBean.getFormat();
            String fileName = fileBean.getFileName();
            
            log.info("从 ECM 获取到文件信息：fileNo={}, fileName={}, format={}", currentFileNo, fileName, format);
            XxlJobHelper.log("<br>--- 获取到文件信息 ---");
            XxlJobHelper.log("<br>&nbsp;&nbsp;文件编号：" + currentFileNo);
            XxlJobHelper.log("<br>&nbsp;&nbsp;文件名称：" + fileName);
            XxlJobHelper.log("<br>&nbsp;&nbsp;文件格式：" + format);
            
            if (!FileConstant.SUPPORTED_FORMATS.contains(format.toLowerCase())) {
                log.info("文件格式不支持，跳过处理：format={}", format);
                XxlJobHelper.log("<br>--- [跳过] 文件格式不支持：" + format + " ---");
                bsgNewsFileDetailService.updateStatusToErrorByAgreementAndCust(
                    agreementNo, custNo, dataSource, "文件格式不支持：" + format);
                XxlJobHelper.handleSuccess("文件格式不支持，已跳过：" + format);
                return;
            }
            
            log.info("调用文件分析接口，batNo={}, fileNo={}, fileName={}, format={}", batNo, currentFileNo, fileName, format);
            XxlJobHelper.log("<br>--- 下载文件并调用分析接口 ---");
            
            BmEcmObject bmEcmObject = EcmForAntiFraudUtils.downloadOpi(ecmModelId, batNo, currentFileNo);
            
            if (bmEcmObject == null || bmEcmObject.getInputStream() == null) {
                log.error("获取文件流失败，fileNo={}", currentFileNo);
                XxlJobHelper.log("<br>--- [失败] 获取文件流失败 ---");
                bsgNewsFileDetailService.updateStatusToErrorByAgreementAndCust(
                    agreementNo, custNo, dataSource, "未获取到文件流");
                XxlJobHelper.handleFail("未获取到文件流");
                return;
            }
            
            InputStream inputStream = null;
            String result = null;
            try {
                inputStream = bmEcmObject.getInputStream();
                log.info("文件分析中，format={}...", format);
                XxlJobHelper.log("<br>--- 文件分析中 (format: " + format + ")... ---");
                result = FileAnalyzeUtils.analyzeWithStream(batNo, format, inputStream, fileName, custNo, agreementNo);
            } catch (Exception e) {
                log.error("文件处理过程中发生异常", e);
                XxlJobHelper.log("<br>--- [失败] 文件处理异常：" + e.getMessage() + " ---");
                bsgNewsFileDetailService.updateStatusToErrorByAgreementAndCust(
                    agreementNo, custNo, dataSource, "文件处理异常：" + e.getMessage());
                XxlJobHelper.handleFail("文件处理异常：" + e.getMessage());
                return;
            } finally {
                if (inputStream != null) {
                    try {
                        inputStream.close();
                    } catch (Exception e) {
                        log.warn("关闭文件流时发生异常", e);
                    }
                }
            }
            
            JSONObject resultJson = StrUtil.isNotBlank(result) ? JSON.parseObject(result) : null;
            
            if (resultJson == null || !resultJson.getBooleanValue("success")) {
                log.error("文件分析接口返回失败：{}", result);
                XxlJobHelper.log("<br>--- [失败] 文件分析接口返回失败 ---");
                bsgNewsFileDetailService.updateStatusToErrorByAgreementAndCust(
                    agreementNo, custNo, dataSource, "接口返回失败：" + result);
                XxlJobHelper.handleFail("文件分析失败：" + result);
                return;
            }
            
            log.info("文件分析成功，task_id={}", resultJson.getString("task_id"));
            XxlJobHelper.log("<br>--- [成功] 文件分析成功，task_id=" + resultJson.getString("task_id") + " ---");
            XxlJobHelper.log("<br>--- 更新文件信息和状态 ---");
            
            BsgNewsFileDetail updateDetail = new BsgNewsFileDetail();
            updateDetail.setAgreementNo(agreementNo);
            updateDetail.setCustNo(custNo);
            updateDetail.setDataSource(dataSource);
            updateDetail.setBatNo(batNo);
            updateDetail.setFileName(fileName);
            updateDetail.setFileNo(currentFileNo);
            updateDetail.setFormat(format);
            updateDetail.setFileSize(bmEcmObject.getFileSize());
            updateDetail.setErrMsg(result);
            bsgNewsFileDetailService.updateFileAndStatus(updateDetail);
            
            log.info("文件信息和状态更新完成");
            XxlJobHelper.log("<br>--- [成功] 文件信息和状态更新完成 ---");
            XxlJobHelper.handleSuccess("文件分析成功，task_id=" + resultJson.getString("task_id"));
            
        } catch (Exception e) {
            log.error("处理文件数据失败", e);
            XxlJobHelper.log("<br>--- [失败] 处理文件数据异常：" + e.getMessage() + " ---");
            bsgNewsFileDetailService.updateStatusToErrorByAgreementAndCust(
                agreementNo, custNo, dataSource, "处理失败：" + e.getMessage());
            XxlJobHelper.handleFail("处理失败：" + e.getMessage());
        }
    }
    
    /**
     * 保存客户关系信息（动态解析所有上下游企业）
     */
    private List<BsgNewsCustRelation> saveRelations(BsgNewsFileDetail fileDetail, JSONObject relationInfo) {
        List<BsgNewsCustRelation> relations = new ArrayList<>();
        String agreementNo = fileDetail.getAgreementNo();
        String batNo = fileDetail.getBatNo();
        String custName = fileDetail.getCustName();
        String custNo = fileDetail.getCustNo();
        Integer custType = fileDetail.getCustType();
        
        for (String key : relationInfo.keySet()) {
            if (!key.endsWith("name")) {
                continue;
            }
            
            String nameValue = relationInfo.getString(key);
            if (StrUtil.isBlank(nameValue)) {
                continue;
            }
            
            if (key.startsWith("up") && key.endsWith("name")) {
                String index = key.substring(2, key.length() - 4);
                String rateKey = "up" + index + "rate";
                BigDecimal ratioValue = relationInfo.getBigDecimal(rateKey);
                
                BsgNewsCustRelation relation = new BsgNewsCustRelation();
                relation.setAgreementNo(agreementNo);
                relation.setBatNo(batNo);
                relation.setCustName(custName);
                relation.setCustNo(custNo);
                relation.setCustType(custType);
                relation.setRelatedCompanyName(nameValue);
                relation.setRelationType(0);
                relation.setRatioType(0);
                relation.setRatioValue(ratioValue != null ? ratioValue.doubleValue() : 0.0);
                relation.setResultSource("structure_data");
                
                relations.add(relation);
                
            } else if (key.startsWith("down") && key.endsWith("name")) {
                String index = key.substring(4, key.length() - 4);
                String rateKey = "down" + index + "rate";
                BigDecimal ratioValue = relationInfo.getBigDecimal(rateKey);
                
                BsgNewsCustRelation relation = new BsgNewsCustRelation();
                relation.setAgreementNo(agreementNo);
                relation.setBatNo(batNo);
                relation.setCustName(custName);
                relation.setCustNo(custNo);
                relation.setCustType(custType);
                relation.setRelatedCompanyName(nameValue);
                relation.setRelationType(1);
                relation.setRatioType(1);
                relation.setRatioValue(ratioValue != null ? ratioValue.doubleValue() : 0.0);
                relation.setResultSource("structure_data");
                
                relations.add(relation);
            }
        }
        
        if (!relations.isEmpty()) {
            bsgNewsCustRelationService.batchSaveRelations(relations);
            log.info("保存客户关系成功，数量：{}", relations.size());
        }
        
        return relations;
    }
}
