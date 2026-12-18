package com.hzbank.risk.newsagent.config.sensitive;

import cn.hutool.core.collection.CollUtil;
import lombok.Data;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.web.servlet.FilterRegistrationBean;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.util.List;

/**
 * @author yf014
 */
@Data
@Configuration
@ConfigurationProperties(prefix = "input-parameters")
public class SensitiveWordsConfig {

    private List<String> dangerousCharacters;

    private List<String> sensitiveWords;

    @Bean
    public FilterRegistrationBean<SensitiveWordsFilter> sensitiveWordsFilterRegistrationBean() {
        FilterRegistrationBean<SensitiveWordsFilter> filterRegistrationBean = new FilterRegistrationBean<>();
        List<String> whiteList = CollUtil.newArrayList(
                "/file/uploadFile", "/mcp", "/whiteList/mcp", "/api/v1",
                // /utility 下所有接口统一放行（含 imageParse/recognize、msgPush/*、mail/sendPdfReportMail、pc|mobile/filePreview）
                "/whiteList/utility/docCenter/download",
                "/utility"
        );
        filterRegistrationBean.setFilter(new SensitiveWordsFilter(dangerousCharacters, sensitiveWords, whiteList));
        filterRegistrationBean.addUrlPatterns("/*");
        filterRegistrationBean.setName("sensitiveWordsFilter");
        filterRegistrationBean.setOrder(2);
        return filterRegistrationBean;
    }

}
