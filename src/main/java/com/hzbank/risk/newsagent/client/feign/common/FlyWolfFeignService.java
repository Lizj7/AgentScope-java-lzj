package com.hzbank.risk.newsagent.client.feign.common;

import com.hzbank.risk.newsagent.client.feign.common.fallback.FlyWolfFeignServiceImpl;
import com.hzbank.risk.newsagent.util.ResultObject;
import com.hzbank.micro.risk.auth.check.dto.outerface.FlyWolfOperDTO;
import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseBody;

import java.util.List;

/**
 * @author yf014
 */
@FeignClient(contextId = "flyWolfFeignService", value = "micro-risk-auth-check", fallbackFactory = FlyWolfFeignServiceImpl.class)
public interface FlyWolfFeignService {

    /**
     * 飞狼发送消息通知给个人接口
     *
     * @param receiveIds 要发送的个人的飞狼id，（多人使用“,”隔开）
     * @param content    发送内容（不能超过750个字）
     * @return 返回
     */
    @GetMapping("/flyWolf/sendMessage")
    @ResponseBody
    ResultObject<String> sendMessage(@RequestParam("receiveIds") String receiveIds,
                                     @RequestParam("content") String content);

    /**
     * 通过姓名/用户名模糊搜索查询飞狼人员信息
     *
     * @param operName 要查询的人员姓名
     * @return 返回
     */
    @GetMapping("/flyWolf/getByOperName")
    @ResponseBody
    ResultObject<List<FlyWolfOperDTO>> getByOperName(@RequestParam("operName") String operName);

}
