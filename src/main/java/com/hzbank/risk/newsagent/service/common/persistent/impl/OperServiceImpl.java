package com.hzbank.risk.newsagent.service.common.persistent.impl;

import cn.hutool.core.collection.CollUtil;
import cn.hutool.core.util.StrUtil;
import com.hzbank.risk.newsagent.client.feign.common.OperFeignService;
import com.hzbank.risk.newsagent.service.common.persistent.OperService;
import com.hzbank.risk.newsagent.util.ResultObject;
import com.hzbank.micro.risk.auth.check.dto.outerface.BsgSsoOperatorDTO;
import com.hzbank.micro.risk.auth.check.dto.outerface.NodePostDTO;
import com.hzbank.micro.risk.auth.check.dto.outerface.OperBaseInfoDTO;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.cache.annotation.Cacheable;
import org.springframework.stereotype.Service;

import java.util.List;

/**
 * @author yf014
 */
@Slf4j
@Service(value = "operService")
@RequiredArgsConstructor(onConstructor = @__(@Autowired))
public class OperServiceImpl implements OperService {

    private final OperFeignService operFeignService;

    @Value(value = "${app-name}")
    private String appName;

    private <T> T getResult(ResultObject<T> resultObject) {
        if (resultObject.isFail()) {
            return null;
        }
        return resultObject.getResult();
    }

    @Override
    @Cacheable(cacheManager = "operBaseInfoCache", value = "operBaseInfo", key = "#operNo", condition = "#operNo!=null", sync = true)
    public OperBaseInfoDTO findOperByOperNo(String operNo) {
        if (StrUtil.isBlank(operNo)) {
            return null;
        }
        return getResult(operFeignService.findOperByOperNo(operNo));
    }

    @Override
    public OperBaseInfoDTO findOperByOperNoNonCache(String operNo) {
        if (StrUtil.isBlank(operNo)) {
            return null;
        }
        return getResult(operFeignService.findOperByOperNo(operNo));
    }

    @Override
    public List<OperBaseInfoDTO> findOperByOperNos(List<String> operNos) {
        if (CollUtil.isEmpty(operNos)) {
            return CollUtil.newArrayList();
        }
        List<OperBaseInfoDTO> result = getResult(operFeignService.findOperByOperNos(operNos));
        return CollUtil.isEmpty(result) ? CollUtil.newArrayList() : result;
    }

    @Override
    @Cacheable(cacheManager = "objectNameCache", value = "operName", key = "#operNo", condition = "#operNo!=null", sync = true)
    public String findOperNameByOperNo(String operNo) {
        if (StrUtil.isBlank(operNo)) {
            return null;
        }
        return getResult(operFeignService.findOperNameByOperNo(operNo));
    }

    @Override
    public List<String> findAppPosCodeByOperNo(String operNo) {
        if (StrUtil.isBlank(operNo)) {
            return CollUtil.newArrayList();
        }
        List<String> result = getResult(operFeignService.findAppPosCodeByOperNo(operNo));
        return CollUtil.isEmpty(result) ? CollUtil.newArrayList() : result;
    }

    @Override
    public List<String> findOperatorNoByAppPosCode(String appPosCode, String nodeNo) {
        if (StrUtil.isBlank(appPosCode) && StrUtil.isBlank(nodeNo)) {
            return CollUtil.newArrayList();
        }
        List<String> result = getResult(operFeignService.findOperatorNoByAppPosCode(appPosCode, nodeNo));
        return CollUtil.isEmpty(result) ? CollUtil.newArrayList() : result;
    }

    @Override
    public List<OperBaseInfoDTO> findOperByNodeNo(String nodeNo) {
        if (StrUtil.isBlank(nodeNo)) {
            return null;
        }
        List<OperBaseInfoDTO> result = getResult(operFeignService.findOperByNodeNo(nodeNo));
        return CollUtil.isEmpty(result) ? CollUtil.newArrayList() : result;
    }

    @Override
    public List<BsgSsoOperatorDTO> findOperatorsByNodeNoAndBasePos(String nodeNo, String basePosCode) {
        return findOperatorsByNodeNoAndBasePos(CollUtil.newArrayList(nodeNo), CollUtil.newArrayList(basePosCode));
    }

    @Override
    public List<BsgSsoOperatorDTO> findOperatorsByNodeNoAndBasePos(List<String> nodeNoList, List<String> basePosCodeList) {
        List<BsgSsoOperatorDTO> result = getResult(operFeignService.findOperatorsByNodeNoAndBasePos(
                NodePostDTO.builder().nodeNoList(nodeNoList).basePosCodeList(basePosCodeList).build()
        ));
        return CollUtil.isEmpty(result) ? CollUtil.newArrayList() : result;
    }

    @Override
    public List<BsgSsoOperatorDTO> findOperatorsByNodeNoAndAppPos(String nodeNo, String appPosCode) {
        return findOperatorsByNodeNoAndAppPos(CollUtil.newArrayList(nodeNo), CollUtil.newArrayList(appPosCode));
    }

    @Override
    public List<BsgSsoOperatorDTO> findOperatorsByNodeNoAndAppPos(List<String> nodeNoList, List<String> appPosCodeList) {
        List<BsgSsoOperatorDTO> result = getResult(operFeignService.findOperatorsByNodeNoAndAppPos(
                NodePostDTO.builder().nodeNoList(nodeNoList).appPosCodeList(appPosCodeList).build()
        ));
        return CollUtil.isEmpty(result) ? CollUtil.newArrayList() : result;
    }

}
