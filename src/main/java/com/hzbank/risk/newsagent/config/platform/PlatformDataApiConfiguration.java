package com.hzbank.risk.newsagent.config.platform;

import com.hzbank.risk.newsagent.controller.platform.internal.PlatformDataAccessFilter;

import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.boot.web.servlet.FilterRegistrationBean;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/** PlatformDataApiConfiguration 组件装配配置。 */
@Configuration(proxyBeanMethods = false)
@EnableConfigurationProperties(PlatformDataApiProperties.class)
public class PlatformDataApiConfiguration {

    /** 处理 platformDataAccessFilter 对应的业务逻辑。 */
    @Bean
    FilterRegistrationBean<PlatformDataAccessFilter> platformDataAccessFilter(
            PlatformDataApiProperties properties) {
        FilterRegistrationBean<PlatformDataAccessFilter> registration =
                new FilterRegistrationBean<>(new PlatformDataAccessFilter(properties));
        registration.addUrlPatterns("/internal/v1/data/*");
        registration.setOrder(0);
        return registration;
    }
}
