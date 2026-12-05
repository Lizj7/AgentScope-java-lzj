package com.hzbank.risk.newsagent.client.feign.common;

import com.hzbank.risk.newsagent.client.feign.common.fallback.MessageFeignServiceImpl;
import com.hzbank.risk.newsagent.util.ResultObject;
import com.hzbank.micro.risk.auth.check.dto.outerface.MessageDTO;
import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

/**
 * @author yf014
 */
@FeignClient(contextId = "messageFeignService", value = "micro-risk-auth-check", fallbackFactory = MessageFeignServiceImpl.class)
public interface MessageFeignService {

    /**
     * 获取短信模板内容
     *
     * @param appName 应用名称
     * @param mouldId 模板编号
     * @return 返回
     */
    @GetMapping("/messageMould/findOneByMouldId")
    @ResponseBody
    ResultObject<String> findOneByMouldId(@RequestParam("appName") String appName,
                                          @RequestParam("mouldId") String mouldId);

    /**
     * 根据消息流水号查询短息回执状态
     *
     * @param bsgMsgIds 消息流水号集合
     * @return 返回
     */
    @PostMapping("/messageInfo/findMsgByCallId")
    @ResponseBody
    ResultObject<Map<String, String>> findMsgByCallId(@RequestBody List<String> bsgMsgIds);

    /**
     * 发送一条手机短信
     *
     * @param messageDto 消息对象
     * @return 返回 消息流水号
     */
    @PostMapping("/message/sendMessage")
    @ResponseBody
    ResultObject<String> sendMsg(@RequestBody MessageDTO messageDto);

    /**
     * 批量发送手机短信
     *
     * @param messageDtos 消息对象集合
     * @return 返回 traceId
     */
    @PostMapping("/message/sendMsgBatch")
    @ResponseBody
    ResultObject<String> sendMsgBatch(@RequestBody List<MessageDTO> messageDtos);

    /**
     * 批量发送手机短信，返回单条信息流水对应消息流水号，方便后续查看短信回执状态
     *
     * @param messageDtos 消息对象集合
     * @return 返回 消息流水号
     */
    @PostMapping("/message/sendMsgBatchForReceipt")
    @ResponseBody
    ResultObject<Map<String, String>> sendMsgBatchForReceipt(@RequestBody List<MessageDTO> messageDtos);

}
