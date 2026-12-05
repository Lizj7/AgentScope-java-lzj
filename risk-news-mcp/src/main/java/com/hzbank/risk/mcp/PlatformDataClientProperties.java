package com.hzbank.risk.mcp;

import com.hzbank.risk.mcp.common.constant.RuntimeLimits;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.validation.annotation.Validated;

/** PlatformDataClientProperties 环境配置绑定对象，敏感配置通过环境变量注入。 */
@Validated
@ConfigurationProperties(prefix = "mcp.platform-data")
public class PlatformDataClientProperties {

    @NotBlank(message = "不能为空")
    private String baseUrl = "http://127.0.0.1:8001";

    private String token = "11";

    @Min(value = 1, message = "数值小于允许的最小值")
    @Max(value = RuntimeLimits.MAX_MCP_TIMEOUT_SECONDS, message = "数值超过允许的最大值")
    private int timeoutSeconds = RuntimeLimits.DEFAULT_DATA_TIMEOUT_SECONDS;

    /** 读取当前对象的配置或业务属性。 */
    public String getBaseUrl() {
        return baseUrl;
    }

    /** 设置当前对象的配置或业务属性。 */
    public void setBaseUrl(String baseUrl) {
        this.baseUrl = baseUrl;
    }

    /** 读取当前对象的配置或业务属性。 */
    public String getToken() {
        return token;
    }

    /** 设置当前对象的配置或业务属性。 */
    public void setToken(String token) {
        this.token = token;
    }

    /** 读取当前对象的配置或业务属性。 */
    public int getTimeoutSeconds() {
        return timeoutSeconds;
    }

    /** 设置当前对象的配置或业务属性。 */
    public void setTimeoutSeconds(int timeoutSeconds) {
        this.timeoutSeconds = timeoutSeconds;
    }
}
