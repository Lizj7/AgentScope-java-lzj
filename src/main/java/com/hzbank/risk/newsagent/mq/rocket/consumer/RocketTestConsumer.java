/*
package com.hzbank.risk.newsagent.mq.rocket.consumer;

import lombok.extern.slf4j.Slf4j;
import org.apache.rocketmq.common.message.Message;
import org.apache.rocketmq.spring.annotation.RocketMQMessageListener;
import org.apache.rocketmq.spring.core.RocketMQListener;
import org.springframework.stereotype.Component;

import java.util.Objects;

*/
/**
 * @author yf014
 *//*

@Slf4j
@Component
@RocketMQMessageListener(consumerGroup = "consumer_group", topic = "bsg-risk-data-kafka")
public class RocketTestConsumer implements RocketMQListener<Message> {

    @Override
    public void onMessage(Message message) {
        if (Objects.nonNull(message.getBody())) {
            log.info("message.getBody={}", new String(message.getBody()));
        }
    }

}
*/
