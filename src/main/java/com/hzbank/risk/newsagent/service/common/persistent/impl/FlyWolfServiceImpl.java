package com.hzbank.risk.newsagent.service.common.persistent.impl;

import cn.hutool.core.collection.CollUtil;
import com.hzbank.risk.newsagent.client.feign.common.FlyWolfFeignService;
import com.hzbank.risk.newsagent.service.common.persistent.FlyWolfService;
import com.hzbank.risk.newsagent.util.ResultObject;
import com.hzbank.micro.risk.auth.check.dto.outerface.FlyWolfOperDTO;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.Objects;

/**
 * @author yf014
 */
@Slf4j
@Component
@RequiredArgsConstructor(onConstructor = @__(@Autowired))
public class FlyWolfServiceImpl implements FlyWolfService {

    private final FlyWolfFeignService flyWolfFeignService;

    private <T> T getResult(ResultObject<T> resultObject) {
        if (Objects.isNull(resultObject) || resultObject.isFail()) {
            log.error("获取客户数据的公共模块接口失败！");
            return null;
        }
        return resultObject.getResult();
    }

    @Override
    public String sendMessage(String receiveIds, String content) {
        return getResult(flyWolfFeignService.sendMessage(receiveIds, content));
    }

    @Override
    public List<FlyWolfOperDTO> getByOperName(String operName) {
        List<FlyWolfOperDTO> flyWolfOperDtos = getResult(flyWolfFeignService.getByOperName(operName));
        if (CollUtil.isEmpty(flyWolfOperDtos)) {
            return CollUtil.newArrayList();
        }
        return flyWolfOperDtos;
    }

}
