package com.hzbank.risk.newsagent.service.common.persistent.impl;

import cn.hutool.core.collection.CollUtil;
import cn.hutool.core.map.MapUtil;
import cn.hutool.core.util.StrUtil;
import com.hzbank.risk.newsagent.client.feign.common.LuceneFeignService;
import com.hzbank.risk.newsagent.config.OperBaseInfo;
import com.hzbank.risk.newsagent.dto.common.LuceneDTO;
import com.hzbank.risk.newsagent.service.common.persistent.LuceneService;
import com.hzbank.risk.newsagent.util.ResultObject;
import com.hzbank.micro.risk.auth.check.dto.outerface.*;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import java.util.List;
import java.util.Map;

/**
 * @author yf014
 */
@Slf4j
@Service(value = "luceneService")
@RequiredArgsConstructor(onConstructor = @__(@Autowired))
public class LuceneServiceImpl implements LuceneService {

    private final OperBaseInfo operBaseInfo;

    private final LuceneFeignService luceneFeignService;

    @Value(value = "${app-name}")
    private String appName;

    private <T> T getResult(ResultObject<T> resultObject) {
        if (resultObject.isFail()) {
            return null;
        }
        return resultObject.getResult();
    }

    @Override
    public LuceneDTO searchOper(String keyword, String nodeNo) {
        List<OperBaseInfoDTO> list = getResult(luceneFeignService.searchOper(keyword, nodeNo));
        if (CollUtil.isEmpty(list)) {
            return null;
        }
        List<String> keyNos = CollUtil.newArrayList();
        Map<String, Object> map = MapUtil.newHashMap();
        for (OperBaseInfoDTO operBaseInfoDto : list) {
            keyNos.add(operBaseInfoDto.getOperNo());
            map.put(operBaseInfoDto.getOperNo(), operBaseInfoDto);
        }
        return LuceneDTO.builder().keyNos(keyNos).map(map).build();
    }

    @Override
    public LuceneDTO searchCust(String keyword, String custType) {
        List<CustSearchDTO> list = getResult(luceneFeignService.searchCust(keyword, custType));
        if (CollUtil.isEmpty(list)) {
            return null;
        }
        List<String> keyNos = CollUtil.newArrayList();
        Map<String, Object> map = MapUtil.newHashMap();
        for (CustSearchDTO custSearchDto : list) {
            keyNos.add(custSearchDto.getCustomerNo());
            map.put(custSearchDto.getCustomerNo(), custSearchDto);
        }
        return LuceneDTO.builder().keyNos(keyNos).map(map).build();
    }

    @Override
    public LuceneDTO searchNode(OrgnzationTreeDTO orgnzationTreeDto) {
        if (StrUtil.isBlank(orgnzationTreeDto.getCustomerNameSearch())) {
            return null;
        }
        orgnzationTreeDto.setCurrentNodeNo(operBaseInfo.getNodeNo());
        List<NodeSearchDTO> list = getResult(luceneFeignService.searchNode(orgnzationTreeDto));
        if (CollUtil.isEmpty(list)) {
            return null;
        }
        List<String> keyNos = CollUtil.newArrayList();
        Map<String, Object> map = MapUtil.newHashMap();
        for (NodeSearchDTO nodeSearchDto : list) {
            keyNos.add(nodeSearchDto.getNodeNo());
            map.put(nodeSearchDto.getNodeNo(), nodeSearchDto);
        }
        return LuceneDTO.builder().keyNos(keyNos).map(map).build();
    }

    @Override
    public LuceneDTO searchPost(String keyword) {
        List<AppPosDTO> list = getResult(luceneFeignService.searchPost(keyword));
        if (CollUtil.isEmpty(list)) {
            return null;
        }
        List<String> keyNos = CollUtil.newArrayList();
        Map<String, Object> map = MapUtil.newHashMap();
        for (AppPosDTO appPosDto : list) {
            keyNos.add(appPosDto.getAppPosCode());
            map.put(appPosDto.getAppPosCode(), appPosDto);
        }
        return LuceneDTO.builder().keyNos(keyNos).map(map).build();
    }

    @Override
    public LuceneDTO searchProduct(String keyword) {
        List<ProductSearchDTO> list = getResult(luceneFeignService.searchProduct(keyword));
        if (CollUtil.isEmpty(list)) {
            return null;
        }
        List<String> keyNos = CollUtil.newArrayList();
        Map<String, Object> map = MapUtil.newHashMap();
        for (ProductSearchDTO productSearchDto : list) {
            keyNos.add(productSearchDto.getProductCustomerName());
            map.put(productSearchDto.getProductCustomerName(), productSearchDto);
        }
        return LuceneDTO.builder().keyNos(keyNos).map(map).build();
    }

    @Override
    public LuceneDTO searchNodeArea(String keyword) {
        List<NodeAreaDTO> list = getResult(luceneFeignService.searchNodeArea(keyword));
        if (CollUtil.isEmpty(list)) {
            return null;
        }
        List<String> keyNos = CollUtil.newArrayList();
        Map<String, Object> map = MapUtil.newHashMap();
        for (NodeAreaDTO nodeAreaDto : list) {
            keyNos.add(nodeAreaDto.getAreaCode());
            map.put(nodeAreaDto.getAreaCode(), nodeAreaDto);
        }
        return LuceneDTO.builder().keyNos(keyNos).map(map).build();
    }

    @Override
    public LuceneDTO searchCreditProduct(String keyword) {
        List<BsgIcrtCustomerRegDTO> list = getResult(luceneFeignService.searchCreditProduct(keyword));
        if (CollUtil.isEmpty(list)) {
            return null;
        }
        List<String> keyNos = CollUtil.newArrayList();
        Map<String, Object> map = MapUtil.newHashMap();
        for (BsgIcrtCustomerRegDTO bsgIcrtCustomerRegDto : list) {
            keyNos.add(bsgIcrtCustomerRegDto.getProductCustomerNo());
            map.put(bsgIcrtCustomerRegDto.getProductCustomerNo(), bsgIcrtCustomerRegDto);
        }
        return LuceneDTO.builder().keyNos(keyNos).map(map).build();
    }

    @Override
    public LuceneDTO searchGroup(String keyword, String custCycleType) {
        List<BsgGrcGroupDTO> list = getResult(luceneFeignService.searchGroup(keyword, custCycleType));
        if (CollUtil.isEmpty(list)) {
            return null;
        }
        List<String> keyNos = CollUtil.newArrayList();
        Map<String, Object> map = MapUtil.newHashMap();
        for (BsgGrcGroupDTO bsgGrcGroupDto : list) {
            keyNos.add(bsgGrcGroupDto.getGroupNo());
            map.put(bsgGrcGroupDto.getGroupNo(), bsgGrcGroupDto);
        }
        return LuceneDTO.builder().keyNos(keyNos).map(map).build();
    }

    @Override
    public LuceneDTO searchMenu(String keyword) {
        List<AuthSysMenuInfoDTO> list = getResult(luceneFeignService
                .searchMenu(keyword, operBaseInfo.getOperNo(), appName));
        if (CollUtil.isEmpty(list)) {
            return null;
        }
        List<String> keyNos = CollUtil.newArrayList();
        Map<String, Object> map = MapUtil.newHashMap();
        for (AuthSysMenuInfoDTO authSysMenuInfoDto : list) {
            keyNos.add(authSysMenuInfoDto.getId().toString());
            map.put(authSysMenuInfoDto.getId().toString(), authSysMenuInfoDto);
        }
        return LuceneDTO.builder().keyNos(keyNos).map(map).build();
    }

    @Override
    public List<OperBaseInfoDTO> searchOperList(String keyword, String nodeNo) {
        List<OperBaseInfoDTO> list = getResult(luceneFeignService.searchOper(keyword, nodeNo));
        if (CollUtil.isEmpty(list)) {
            return null;
        }
        return list;
    }

}
