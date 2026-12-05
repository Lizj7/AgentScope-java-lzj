package com.hzbank.risk.newsagent.service.impl;

import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.hzbank.risk.newsagent.entity.po.BsgNewsFileDetail;
import com.hzbank.risk.newsagent.mapper.po.BsgNewsFileDetailMapper;
import com.hzbank.risk.newsagent.service.po.BsgNewsFileDetailService;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

/**
 * 舆情文件详情表 Service 实现
 */
@Slf4j
@Service
public class BsgNewsFileDetailServiceImpl extends ServiceImpl<BsgNewsFileDetailMapper, BsgNewsFileDetail> implements BsgNewsFileDetailService {
    
    @Override
    public BsgNewsFileDetail selectOneToProcess() {
        return baseMapper.selectOneToProcess();
    }
    
    @Override
    public BsgNewsFileDetail selectByAgreementAndCust(String agreementNo, String custNo, String dataSource) {
        return baseMapper.selectByAgreementAndCust(agreementNo, custNo, dataSource);
    }
    
    @Override
    public void updateFileAndStatus(BsgNewsFileDetail fileDetail) {
        baseMapper.updateFileAndStatus(fileDetail);
    }
    
    @Override
    public void updateStatusToProcessed(String agreementNo, String custNo, String dataSource, String errMsg) {
        baseMapper.updateStatusToProcessed(agreementNo, custNo, dataSource, errMsg);
    }
    
    @Override
    public void updateStatusToError(String batNo, String errMsg) {
        baseMapper.updateStatusToError(batNo, errMsg);
    }
    
    @Override
    public void updateStatusToErrorByAgreementAndCust(String agreementNo, String custNo, String dataSource, String errMsg) {
        baseMapper.updateStatusToErrorByAgreementAndCust(agreementNo, custNo, dataSource, errMsg);
    }
}
