package com.hzbank.risk.newsagent.service.po;

import com.baomidou.mybatisplus.extension.service.IService;
import com.hzbank.risk.newsagent.entity.po.BsgNewsFileDetail;

/**
 * 舆情文件详情表 Service
 */
public interface BsgNewsFileDetailService extends IService<BsgNewsFileDetail> {
    
    /**
     * 查询待处理的记录（按协议号 + 客户编号 + 数据来源分组，取优先级最高的）
     */
    BsgNewsFileDetail selectOneToProcess();
    
    /**
     * 根据协议号、客户编号、数据来源查询待处理的记录
     */
    BsgNewsFileDetail selectByAgreementAndCust(String agreementNo, String custNo, String dataSource);
    
    /**
     * 更新文件信息和状态
     */
    void updateFileAndStatus(BsgNewsFileDetail fileDetail);
    
    /**
     * 更新状态为已处理
     */
    void updateStatusToProcessed(String agreementNo, String custNo, String dataSource, String errMsg);
    
    /**
     * 更新状态为异常（根据批次号）
     */
    void updateStatusToError(String batNo, String errMsg);
    
    /**
     * 更新状态为异常（根据协议号、客户编号、数据来源）
     */
    void updateStatusToErrorByAgreementAndCust(String agreementNo, String custNo, String dataSource, String errMsg);
}
