/*
package com.hzbank.risk.newsagent.config;

import lombok.extern.slf4j.Slf4j;
import org.apache.rocketmq.client.producer.DefaultMQProducer;
import org.apache.rocketmq.spring.core.RocketMQTemplate;
import org.apache.rocketmq.spring.support.RocketMQMessageConverter;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

*/
/**
 * @author yf014
 *//*

@Slf4j
@Configuration
public class RocketConfig {

    @Value("${rocketmq.name-server}")
    private String nameServer;

    @Value("${rocketmq.producer.group}")
    private String producerGroup;

    @Value("${rocketmq.producer.send-message-timeout}")
    private Integer sendMsgTimeout;

    @Value("${rocketmq.producer.max-message-size}")
    private Integer maxMessageSize;

    @Value("${rocketmq.producer.retry-times-when-send-failed}")
    private Integer retryTimesWhenSendFailed;

    @Value("${rocketmq.producer.retry-times-when-send-async-failed}")
    private Integer retryTimesWhenSendAsyncFailed;

    @Bean
    public RocketMQTemplate rocketMqTemplate() {
        RocketMQTemplate rocketMqTemplate = new RocketMQTemplate();
        rocketMqTemplate.setMessageConverter(rocketMqMessageConverter().getMessageConverter());
        rocketMqTemplate.setProducer(defaultMqProducer());
        return rocketMqTemplate;
    }

    @Bean
    public RocketMQMessageConverter rocketMqMessageConverter() {
        return new RocketMQMessageConverter();
    }

    @Bean
    public DefaultMQProducer defaultMqProducer() {
        DefaultMQProducer defaultMqProducer = new DefaultMQProducer();
        defaultMqProducer.setNamesrvAddr(this.nameServer);
        defaultMqProducer.setProducerGroup(this.producerGroup);
        defaultMqProducer.setSendMsgTimeout(this.sendMsgTimeout);
        defaultMqProducer.setMaxMessageSize(this.maxMessageSize);
        defaultMqProducer.setRetryTimesWhenSendFailed(this.retryTimesWhenSendFailed);
        defaultMqProducer.setRetryTimesWhenSendAsyncFailed(this.retryTimesWhenSendAsyncFailed);
        return defaultMqProducer;
    }

}
*/
