package com.hzbank.risk.newsagent.config;

import com.hzbank.ecm.client.bm.EcmBmClient;
import com.hzbank.ecm.client.core.env.EndpointConfigurationProvider;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * @author yf014
 */
@Slf4j
@Configuration
@EnableConfigurationProperties(EcmProperties.class)
public class EcmConfig {

    @Bean
    public EcmBmClient ecmClient(EcmProperties ecmProperties) {
        return new EcmBmClient(ecmProperties.getSubsysCode(), ecmProperties.getAccessKey(), ecmProperties.getSecretKey(),
                new EndpointConfigurationProvider(ecmProperties.getMsUa(), ecmProperties.getFileUa())
        );
    }

}
