package com.hzbank.risk.newsagent.config;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.web.servlet.config.annotation.AsyncSupportConfigurer;
import org.springframework.web.servlet.config.annotation.InterceptorRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

/**
 * @author yf014
 */
@Configuration
public class WebConfig implements WebMvcConfigurer {

    /**
     * 添加自定义过滤器
     *
     * @param interceptorRegistry 自定义过滤器
     */
    @Override
    public void addInterceptors(InterceptorRegistry interceptorRegistry) {
        // /internal/v1/data/* 的免 SSO 放行统一在 AuthJetInterceptor.WHITE_LIST 中维护
        interceptorRegistry.addInterceptor(authJetInterceptor());
    }

    /**
     * 配置异步支持，启用 Spring MVC 的异步请求处理
     */
    @Override
    public void configureAsyncSupport(AsyncSupportConfigurer configurer) {
        // 启用异步支持，使用默认线程池
        configurer.setDefaultTimeout(60000); // 60 秒超时
    }

    @Bean
    public AuthJetInterceptor authJetInterceptor() {
        return new AuthJetInterceptor();
    }

}
