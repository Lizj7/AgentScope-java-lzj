package com.hzbank.risk.newsagent.service.common.persistent.impl;

import cn.hutool.core.util.StrUtil;
import com.hzbank.risk.newsagent.client.feign.common.PostFeignService;
import com.hzbank.risk.newsagent.service.common.persistent.PostService;
import com.hzbank.risk.newsagent.util.ResultObject;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.cache.annotation.Cacheable;
import org.springframework.stereotype.Service;

/**
 * @author yf014
 */
@Service("postService")
@RequiredArgsConstructor(onConstructor = @__(@Autowired))
public class PostServiceImpl implements PostService {

    private final PostFeignService postFeignService;

    private <T> T getResult(ResultObject<T> resultObject) {
        if (resultObject.isFail()) {
            return null;
        }
        return resultObject.getResult();
    }

    @Override
    @Cacheable(cacheManager = "objectNameCache", value = "appPosName", key = "#appPosCode", condition = "#appPosCode!=null", sync = true)
    public String findPosNameByAppCode(String appPosCode) {
        if (StrUtil.isBlank(appPosCode)) {
            return null;
        }
        return getResult(postFeignService.findPosNameByAppCode(appPosCode));
    }

    @Override
    @Cacheable(cacheManager = "objectNameCache", value = "basePosName", key = "#basePosCode", condition = "#basePosCode!=null", sync = true)
    public String findPosNameByBaseCode(String basePosCode) {
        if (StrUtil.isBlank(basePosCode)) {
            return null;
        }
        return getResult(postFeignService.findPosNameByBaseCode(basePosCode));
    }

}
