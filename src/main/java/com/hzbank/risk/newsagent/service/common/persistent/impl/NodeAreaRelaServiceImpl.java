package com.hzbank.risk.newsagent.service.common.persistent.impl;

import cn.hutool.core.collection.CollUtil;
import cn.hutool.core.util.StrUtil;
import com.hzbank.risk.newsagent.client.feign.common.NodeAreaRelaFeignService;
import com.hzbank.risk.newsagent.service.common.persistent.NodeAreaRelaService;
import com.hzbank.risk.newsagent.util.ResultObject;
import com.hzbank.micro.risk.auth.check.dto.outerface.NodeAreaDTO;
import com.hzbank.micro.risk.auth.check.dto.outerface.NodeBaseInfoDTO;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import java.util.List;

/**
 * @author yf014
 */
@Slf4j
@Service(value = "nodeAreaRelaService")
@RequiredArgsConstructor(onConstructor = @__(@Autowired))
public class NodeAreaRelaServiceImpl implements NodeAreaRelaService {

    private final NodeAreaRelaFeignService nodeAreaRelaFeignService;

    private <T> T getResult(ResultObject<T> resultObject) {
        if (resultObject.isFail()) {
            return null;
        }
        return resultObject.getResult();
    }

    @Override
    public List<NodeBaseInfoDTO> findNodesByAreaCode(String areaCode) {
        if (StrUtil.isBlank(areaCode)) {
            return null;
        }
        List<NodeBaseInfoDTO> result = getResult(nodeAreaRelaFeignService.findNodesByAreaCode(areaCode));
        return CollUtil.isEmpty(result) ? CollUtil.newArrayList() : result;
    }

    @Override
    public NodeAreaDTO findNodeAreaByNodeNo(String nodeNo) {
        if (StrUtil.isBlank(nodeNo)) {
            return null;
        }
        return getResult(nodeAreaRelaFeignService.findNodeAreaByNodeNo(nodeNo));
    }

}
