package com.hzbank.risk.newsagent.config.platform;

import lombok.Getter;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.cloud.context.config.annotation.RefreshScope;
import org.springframework.stereotype.Component;

import lombok.Data;

import java.util.Map;

/** OpenSandbox 沙箱服务连接配置。 */
@Component
@Data
@RefreshScope
@ConfigurationProperties(prefix = "platform.sandbox")
public class SandboxProperties {

    @Getter
    private boolean enabled;

    private String domain;

    private String protocol;

    private String image;

    private String apiKey;

    private String workspaceRoot;

    /** 是否使用服务端代理访问沙箱内端口；开启后 SDK 经 server proxy 路由流量。 */
    private boolean useServerProxy;

    /** 重建沙箱时重放的扩展参数。 */
    private Map<String, String> extensions;

}
