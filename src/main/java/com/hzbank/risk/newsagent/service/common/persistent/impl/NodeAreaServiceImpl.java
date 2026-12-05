package com.hzbank.risk.newsagent.service.common.persistent.impl;

import cn.hutool.core.collection.CollUtil;
import cn.hutool.core.util.StrUtil;
import com.hzbank.risk.newsagent.client.feign.common.NodeAreaFeignService;
import com.hzbank.risk.newsagent.service.common.persistent.NodeAreaService;
import com.hzbank.risk.newsagent.util.ResultObject;
import com.hzbank.micro.risk.auth.check.dto.outerface.NodeAreaDTO;
import com.hzbank.micro.risk.auth.check.dto.outerface.NodeBaseInfoDTO;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.cache.annotation.Cacheable;
import org.springframework.stereotype.Service;

import java.util.List;

/**
 * @author yf014
 */
@Slf4j
@Service(value = "nodeAreaService")
@RequiredArgsConstructor(onConstructor = @__(@Autowired))
public class NodeAreaServiceImpl implements NodeAreaService {

    private final NodeAreaFeignService nodeAreaFeignService;

    private <T> T getResult(ResultObject<T> resultObject) {
        if (resultObject.isFail()) {
            return null;
        }
        return resultObject.getResult();
    }

    @Override
    public NodeAreaDTO findNodeByAreaCode(String areaCode) {
        if (StrUtil.isBlank(areaCode)) {
            return null;
        }
        return getResult(nodeAreaFeignService.findNodeByAreaCode(areaCode));
    }

    @Override
    @Cacheable(cacheManager = "objectNameCache", value = "areaName", key = "#areaCode", condition = "#areaCode!=null", sync = true)
    public String findAreaNameByCode(String areaCode) {
        if (StrUtil.isBlank(areaCode)) {
            return null;
        }
        return getResult(nodeAreaFeignService.findAreaNameByCode(areaCode));
    }

    @Override
    public List<NodeBaseInfoDTO> findNodesByAreaCode(String areaCode) {
        if (StrUtil.isBlank(areaCode)) {
            return CollUtil.newArrayList();
        }
        List<NodeBaseInfoDTO> result = getResult(nodeAreaFeignService.findNodesByAreaCode(areaCode));
        return CollUtil.isEmpty(result) ? CollUtil.newArrayList() : result;
    }

}
