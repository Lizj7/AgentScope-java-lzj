package com.hzbank.risk.newsagent.service.common.persistent.impl;

import cn.hutool.core.collection.CollUtil;
import cn.hutool.core.map.MapUtil;
import com.hzbank.risk.newsagent.client.feign.common.MessageFeignService;
import com.hzbank.risk.newsagent.service.common.persistent.MessageService;
import com.hzbank.risk.newsagent.util.ResultObject;
import com.hzbank.micro.risk.auth.check.dto.outerface.MessageDTO;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.stream.Collectors;

/**
 * @author yf014
 */
@Slf4j
@Service(value = "messageService")
@RequiredArgsConstructor(onConstructor = @__(@Autowired))
public class MessageServiceImpl implements MessageService {

    private final MessageFeignService messageFeignService;

    @Value(value = "${app-name}")
    private String appName;

    private <T> T getResult(ResultObject<T> resultObject) {
        if (resultObject.isFail()) {
            return null;
        }
        return resultObject.getResult();
    }

    @Override
    public String findOneByMouldId(String mouldId) {
        return getResult(messageFeignService.findOneByMouldId(appName, mouldId));
    }

    /**
     * 根据消息流水号查询短息回执状态
     *
     * @param bsgMsgIds 消息流水号集合
     * @return 返回
     */
    @Override
    public Map<String, String> findMsgByCallId(List<String> bsgMsgIds) {
        return getResult(messageFeignService.findMsgByCallId(bsgMsgIds));
    }

    @Override
    public String sendMsg(MessageDTO messageDto) {
        if (Objects.isNull(messageDto)) {
            return null;
        }
        messageDto.setAppName(appName);
        return getResult(messageFeignService.sendMsg(messageDto));
    }

    @Override
    public String sendMsgBatch(List<MessageDTO> messageDtos) {
        if (CollUtil.isEmpty(messageDtos)) {
            return null;
        }
        messageDtos = messageDtos.stream().filter(Objects::nonNull).peek(messageDto -> messageDto.setAppName(appName))
                .collect(Collectors.toList());
        if (CollUtil.isEmpty(messageDtos)) {
            return null;
        }
        return getResult(messageFeignService.sendMsgBatch(messageDtos));
    }

    @Override
    public Map<String, String> sendMsgBatchForReceipt(List<MessageDTO> messageDtos) {
        if (CollUtil.isEmpty(messageDtos)) {
            return MapUtil.newHashMap();
        }
        messageDtos = messageDtos.stream().filter(Objects::nonNull).peek(messageDto -> messageDto.setAppName(appName))
                .collect(Collectors.toList());
        if (CollUtil.isEmpty(messageDtos)) {
            return MapUtil.newHashMap();
        }
        return getResult(messageFeignService.sendMsgBatchForReceipt(messageDtos));
    }

}
