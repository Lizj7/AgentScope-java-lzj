package com.hzbank.risk.newsagent.client.feign.common.fallback;

import com.hzbank.risk.newsagent.client.feign.common.MessageFeignService;
import com.hzbank.risk.newsagent.client.forest.common.MessageClient;
import com.hzbank.risk.newsagent.enums.SystemErrorCodeEnum;
import com.hzbank.risk.newsagent.util.ErrorMessageUtils;
import com.hzbank.risk.newsagent.util.ResultObject;
import com.hzbank.micro.risk.auth.check.dto.outerface.MessageDTO;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.cloud.openfeign.FallbackFactory;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.Map;
import java.util.Objects;

/**
 * @author yf014
 */
@Slf4j
@Component
@RequiredArgsConstructor(onConstructor = @__(@Autowired))
public class MessageFeignServiceImpl implements FallbackFactory<MessageFeignService> {

    private final MessageClient messageClient;

    private final static String SYSTEM = "公共模块（消息中心）";

    @Override
    public MessageFeignService create(Throwable cause) {
        log.error("MessageFeign接口异常！", cause);
        return new MessageFeignService() {
            @Override
            public ResultObject<String> findOneByMouldId(String appName, String mouldId) {
                ResultObject<String> resultObject = ErrorMessageUtils.getResultFromForestResponse(
                        messageClient.findOneByMouldId(appName, mouldId), SYSTEM
                );
                if (Objects.nonNull(resultObject)) {
                    return resultObject;
                }
                return ResultObject.fail(SystemErrorCodeEnum.FEIGN_ERROR);
            }

            @Override
            public ResultObject<Map<String, String>> findMsgByCallId(List<String> bsgMsgIds) {
                ResultObject<Map<String, String>> resultObject = ErrorMessageUtils.getResultFromForestResponse(
                        messageClient.findMsgByCallId(bsgMsgIds), SYSTEM
                );
                if (Objects.nonNull(resultObject)) {
                    return resultObject;
                }
                return ResultObject.fail(SystemErrorCodeEnum.FEIGN_ERROR);
            }

            @Override
            public ResultObject<String> sendMsg(MessageDTO messageDto) {
                ResultObject<String> resultObject = ErrorMessageUtils.getResultFromForestResponse(
                        messageClient.sendMsg(messageDto), SYSTEM
                );
                if (Objects.nonNull(resultObject)) {
                    return resultObject;
                }
                return ResultObject.fail(SystemErrorCodeEnum.FEIGN_ERROR);
            }

            @Override
            public ResultObject<String> sendMsgBatch(List<MessageDTO> messageDtos) {
                ResultObject<String> resultObject = ErrorMessageUtils.getResultFromForestResponse(
                        messageClient.sendMsgBatch(messageDtos), SYSTEM
                );
                if (Objects.nonNull(resultObject)) {
                    return resultObject;
                }
                return ResultObject.fail(SystemErrorCodeEnum.FEIGN_ERROR);
            }

            @Override
            public ResultObject<Map<String, String>> sendMsgBatchForReceipt(List<MessageDTO> messageDtos) {
                ResultObject<Map<String, String>> resultObject = ErrorMessageUtils.getResultFromForestResponse(
                        messageClient.sendMsgBatchForReceipt(messageDtos), SYSTEM
                );
                if (Objects.nonNull(resultObject)) {
                    return resultObject;
                }
                return ResultObject.fail(SystemErrorCodeEnum.FEIGN_ERROR);
            }
        };
    }

}
