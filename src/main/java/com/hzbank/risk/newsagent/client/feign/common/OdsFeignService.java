package com.hzbank.risk.newsagent.client.feign.common;

import com.hzbank.risk.newsagent.client.feign.common.fallback.OdsFeignServiceImpl;
import com.hzbank.risk.newsagent.util.ResultObject;
import com.hzbank.micro.risk.auth.check.dto.outerface.OdsOutputDTO;
import com.hzbank.micro.risk.auth.check.dto.outerface.RequestInfoBodyDTO;
import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.ResponseBody;

/**
 * @author yf014
 */
@FeignClient(contextId = "odsFeignService", value = "micro-risk-auth-check", fallbackFactory = OdsFeignServiceImpl.class)
public interface OdsFeignService {

    /**
     * 汇聚平台-被动分发
     *
     * @param requestInfoBodyDto 被动分发参数
     * @return 返回
     */
    @PostMapping("/ods/handOut")
    @ResponseBody
    ResultObject<OdsOutputDTO> handOut(@RequestBody RequestInfoBodyDTO requestInfoBodyDto);

}
