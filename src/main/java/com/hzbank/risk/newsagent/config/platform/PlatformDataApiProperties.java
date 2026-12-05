package com.hzbank.risk.newsagent.config.platform;

import org.springframework.boot.context.properties.ConfigurationProperties;

/** PlatformDataApiProperties 环境配置绑定对象，敏感配置通过环境变量注入。 */
@ConfigurationProperties(prefix = "platform.data-api")
public class PlatformDataApiProperties {

    private String token = "11";

    /** 读取当前对象的配置或业务属性。 */
    public String getToken() {
        return token;
    }

    /** 设置当前对象的配置或业务属性。 */
    public void setToken(String token) {
        this.token = token;
    }
}
