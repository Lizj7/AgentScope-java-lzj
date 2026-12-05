package com.hzbank.risk.newsagent.service.common.impl;

import com.hzbank.micro.risk.auth.dto.NodeBaseInfoDTO;
import com.hzbank.micro.risk.auth.dto.OperBaseInfoDTO;
import com.hzbank.micro.risk.auth.dto.SelectDTO;
import com.hzbank.risk.newsagent.client.dto.EncryptedModelDtlResponse;
import com.hzbank.risk.newsagent.service.common.BsgRiskWarnCommonService;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.List;

/**
 * 简化实现 - 用于支持定时任务
 */
@Slf4j
@Service
public class BsgRiskWarnCommonServiceImpl implements BsgRiskWarnCommonService {

    @Override
    public List<SelectDTO> getRiskSort(String topSort) {
        return new ArrayList<>();
    }

    @Override
    public SelectDTO getRiskSort(String topSort, String sortNo) {
        return null;
    }

    @Override
    public String getRiskSortName(String topSort, String sortNo) {
        return null;
    }

    @Override
    public String getRiskSortNames(String topSort, String sortNo, String delimiter) {
        return null;
    }

    @Override
    public List<String> getRiskSortNames(String topSort) {
        return new ArrayList<>();
    }

    @Override
    public List<String> getRiskSortNos(String topSort) {
        return new ArrayList<>();
    }

    @Override
    public String getOperName(String operNo) {
        return null;
    }

    @Override
    public OperBaseInfoDTO getOperInfo(String operNo) {
        return null;
    }

    @Override
    public String getOperNodeName(String operNo) {
        return null;
    }

    @Override
    public NodeBaseInfoDTO getNodeInfo(String nodeNo) {
        return null;
    }

    @Override
    public String getNodeName(String nodeNo) {
        return null;
    }

    @Override
    public String getCustName(String custNo) {
        return null;
    }

    @Override
    public EncryptedModelDtlResponse getEncryptedModelFile(String batchNo) {
        return null;
    }
}
