package com.hzbank.risk.mcp;

import com.hzbank.risk.mcp.common.constant.RuntimeLimits;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.validation.annotation.Validated;

import java.util.List;

/** McpHttpProperties 环境配置绑定对象，敏感配置通过环境变量注入。 */
@Validated
@ConfigurationProperties(prefix = "mcp.http")
public class McpHttpProperties {

    private String token = "";

    private List<String> allowedOrigins = List.of();

    @Min(value = 1, message = "数值小于允许的最小值")
    @Max(value = RuntimeLimits.MAX_MCP_TIMEOUT_SECONDS, message = "数值超过允许的最大值")
    private int requestTimeoutSeconds = RuntimeLimits.DEFAULT_MCP_TIMEOUT_SECONDS;

    /** 读取当前对象的配置或业务属性。 */
    public String getToken() {
        return token;
    }

    /** 设置当前对象的配置或业务属性。 */
    public void setToken(String token) {
        this.token = token;
    }

    /** 读取当前对象的配置或业务属性。 */
    public List<String> getAllowedOrigins() {
        return allowedOrigins;
    }

    /** 设置当前对象的配置或业务属性。 */
    public void setAllowedOrigins(List<String> allowedOrigins) {
        this.allowedOrigins = List.copyOf(allowedOrigins);
    }

    /** 读取当前对象的配置或业务属性。 */
    public int getRequestTimeoutSeconds() {
        return requestTimeoutSeconds;
    }

    /** 设置当前对象的配置或业务属性。 */
    public void setRequestTimeoutSeconds(int requestTimeoutSeconds) {
        this.requestTimeoutSeconds = requestTimeoutSeconds;
    }
}
