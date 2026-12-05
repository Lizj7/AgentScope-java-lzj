package com.hzbank.risk.newsagent.client.feign.common;

import com.hzbank.risk.newsagent.client.feign.common.fallback.ChipherFeignServiceImpl;
import com.hzbank.risk.newsagent.util.ResultObject;
import com.hzbank.micro.risk.auth.check.dto.outerface.MacDTO;
import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.ResponseBody;

/**
 * @author yf014
 */
@FeignClient(contextId = "cipherFeignService", value = "micro-risk-auth-check", fallbackFactory = ChipherFeignServiceImpl.class)
public interface CipherFeignService {

    /**
     * mac计算
     *
     * @param macDto 输入参数
     * @return 返回
     */
    @PostMapping("/cipher/generateMac")
    @ResponseBody
    ResultObject<String> generateMac(@RequestBody MacDTO macDto);

    /**
     * mac校验
     *
     * @param macDto 输入参数
     * @return 返回
     */
    @PostMapping("/cipher/verifyMac")
    @ResponseBody
    ResultObject<Boolean> verifyMac(@RequestBody MacDTO macDto);

}
