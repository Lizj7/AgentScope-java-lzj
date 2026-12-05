package com.hzbank.risk.newsagent.client.feign.common;

import com.hzbank.heagle.bean.param.HeagleOutput;
import com.hzbank.risk.newsagent.client.feign.common.fallback.MpssFeignServiceImpl;
import com.hzbank.risk.newsagent.util.ResultObject;
import com.hzbank.mpss.mpev.microservice.param.MESS0001.MsgInfoInputDetail;
import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.ResponseBody;

import java.util.List;

/**
 * @author yf014
 */
@FeignClient(contextId = "mpssFeignService", value = "micro-risk-auth-check", fallbackFactory = MpssFeignServiceImpl.class)
public interface MpssFeignService {

    /**
     * 创建消息服务
     *
     * @param msgInfoInputDetailList 消息实体信息
     * @return 返回
     */
    @PostMapping("/crm/createMsg")
    @ResponseBody
    ResultObject<HeagleOutput> createMsg(@RequestBody List<MsgInfoInputDetail> msgInfoInputDetailList);

}
