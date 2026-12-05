package com.hzbank.risk.newsagent.client.feign.common;

import com.hzbank.risk.newsagent.client.feign.common.fallback.PostFeignServiceImpl;
import com.hzbank.risk.newsagent.util.ResultObject;
import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseBody;

/**
 * @author yf014
 */
@FeignClient(contextId = "postFeignService", value = "micro-risk-auth-check", fallbackFactory = PostFeignServiceImpl.class)
public interface PostFeignService {

    /**
     * 根据应用岗位编码获取应用岗位名称
     *
     * @param appPosCode 应用岗位编码
     * @return 返回
     */
    @GetMapping("/posmenu/findPosNameByAppCode")
    @ResponseBody
    ResultObject<String> findPosNameByAppCode(@RequestParam("appPosCode") String appPosCode);

    /**
     * 根据基础岗位编码获取基础岗位名称
     *
     * @param basePosCode 基础岗位编码
     * @return 返回
     */
    @GetMapping("/posmenu/findPosNameByBaseCode")
    @ResponseBody
    ResultObject<String> findPosNameByBaseCode(@RequestParam("basePosCode") String basePosCode);

}

