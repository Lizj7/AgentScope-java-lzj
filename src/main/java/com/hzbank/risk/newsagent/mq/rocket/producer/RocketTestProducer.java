/*
package com.hzbank.risk.newsagent.mq.rocket.producer;

import com.alibaba.fastjson2.JSON;
import com.hzbank.risk.newsagent.dto.workflow.TestDTO;
import com.hzbank.risk.newsagent.util.MdcUtils;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.apache.rocketmq.client.producer.SendResult;
import org.apache.rocketmq.spring.core.RocketMQTemplate;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.messaging.Message;
import org.springframework.messaging.support.MessageBuilder;
import org.springframework.stereotype.Component;

*/
/**
 * @author yf014
 *//*

@Slf4j
@Component
@RequiredArgsConstructor(onConstructor = @__(@Autowired))
public class RocketTestProducer {

    private final RocketMQTemplate rocketMqTemplate;

    private static final String TRACE_ID = "traceId";

    private static final String SPAN_ID = "spanId";

    public void syncSend() {
        Message<TestDTO> message = MessageBuilder
                .withPayload(TestDTO.builder().test("micro-client-example").build())
                .setHeader(TRACE_ID, MdcUtils.getTraceId())
                .setHeader(SPAN_ID, MdcUtils.getSpanId())
                .build();
        SendResult sendResult = rocketMqTemplate.syncSend("bsg-risk-data-kafka", message);
        log.info("sendResult:{}", JSON.toJSONString(sendResult));
    }

}
*/
