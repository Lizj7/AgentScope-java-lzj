package com.hzbank.risk.newsagent.service.common.persistent;

import com.hzbank.micro.risk.auth.check.dto.outerface.MessageDTO;

import java.util.List;
import java.util.Map;

/**
 * @author yf014
 */
@SuppressWarnings("unused")
public interface MessageService {

    /**
     * 获取短信模板内容
     *
     * @param mouldId 模板编号
     * @return 返回
     */
    String findOneByMouldId(String mouldId);

    /**
     * 根据消息流水号查询短息回执状态
     *
     * @param bsgMsgIds 消息流水号集合
     * @return 返回
     */
    Map<String, String> findMsgByCallId(List<String> bsgMsgIds);

    /**
     * 发送一条手机短信
     *
     * @param messageDto 消息对象
     * @return 返回 消息流水号
     */
    String sendMsg(MessageDTO messageDto);

    /**
     * 批量发送手机短信
     *
     * @param messageDtos 消息对象集合
     * @return 返回 traceId
     */
    String sendMsgBatch(List<MessageDTO> messageDtos);

    /**
     * 批量发送手机短信，返回单条信息流水对应消息流水号，方便后续查看短信回执状态
     *
     * @param messageDtos 消息对象集合
     * @return 返回 消息流水号
     */
    Map<String, String> sendMsgBatchForReceipt(List<MessageDTO> messageDtos);

}
