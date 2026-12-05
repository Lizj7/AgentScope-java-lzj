package com.hzbank.risk.newsagent.client.forest.common;

import com.dtflys.forest.annotation.*;
import com.dtflys.forest.http.ForestResponse;
import com.hzbank.risk.newsagent.util.ResultObject;
import com.hzbank.micro.risk.auth.check.dto.outerface.MessageDTO;

import java.util.List;
import java.util.Map;

/**
 * desc
 *
 * @author wy
 * @date 2024/8/8
 */
@BaseRequest(baseURL = "${gateway.url}/micro-risk-auth-check")
public interface MessageClient {

    /**
     * 获取短信模板内容
     *
     * @param appName 应用名称
     * @param mouldId 模板编号
     * @return 返回
     */
    @Get(value = "/messageMould/findOneByMouldId", dataType = "json")
    ForestResponse<ResultObject<String>> findOneByMouldId(@Query("appName") String appName,
                                                          @Query("mouldId") String mouldId);

    /**
     * 根据消息流水号查询短息回执状态
     *
     * @param bsgMsgIds 消息流水号集合
     * @return 返回
     */
    @Post(value = "/messageInfo/findMsgByCallId", contentType = "application/json", dataType = "json")
    ForestResponse<ResultObject<Map<String, String>>> findMsgByCallId(@Body List<String> bsgMsgIds);

    /**
     * 发送一条手机短信
     *
     * @param messageDto 消息对象
     * @return 返回 traceId
     */
    @Post(url = "/message/sendMessage", contentType = "application/json", dataType = "json")
    ForestResponse<ResultObject<String>> sendMsg(@Body MessageDTO messageDto);

    /**
     * 批量发送手机短信
     *
     * @param messageDtos 消息对象集合
     * @return 返回 traceId
     */
    @Post(url = "/message/sendMsgBatch", contentType = "application/json", dataType = "json")
    ForestResponse<ResultObject<String>> sendMsgBatch(@Body List<MessageDTO> messageDtos);

    /**
     * 批量发送手机短信，返回单条信息流水对应消息流水号，方便后续查看短信回执状态
     *
     * @param messageDtos 消息对象集合
     * @return 返回 消息流水号
     */
    @Post(url = "/message/sendMsgBatchForReceipt", contentType = "application/json", dataType = "json")
    ForestResponse<ResultObject<Map<String, String>>> sendMsgBatchForReceipt(@Body List<MessageDTO> messageDtos);

}
