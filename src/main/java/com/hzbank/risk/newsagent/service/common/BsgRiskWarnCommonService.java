package com.hzbank.risk.newsagent.service.common;

import com.hzbank.micro.risk.auth.dto.NodeBaseInfoDTO;
import com.hzbank.micro.risk.auth.dto.OperBaseInfoDTO;
import com.hzbank.micro.risk.auth.dto.SelectDTO;
import com.hzbank.risk.newsagent.client.dto.EncryptedModelDtlResponse;

import java.util.List;

public interface BsgRiskWarnCommonService {

    List<SelectDTO> getRiskSort(String topSort);

    SelectDTO getRiskSort(String topSort, String sortNo);

    String getRiskSortName(String topSort, String sortNo);

    String getRiskSortNames(String topSort, String sortNo, String delimiter);

    List<String> getRiskSortNames(String topSort);

    List<String> getRiskSortNos(String topSort);

    String getOperName(String operNo);

    OperBaseInfoDTO getOperInfo(String operNo);

    String getOperNodeName(String operNo);

    NodeBaseInfoDTO getNodeInfo(String nodeNo);
    String getNodeName(String nodeNo);

    String getCustName(String custNo);

    EncryptedModelDtlResponse getEncryptedModelFile(String batchNo);

}
