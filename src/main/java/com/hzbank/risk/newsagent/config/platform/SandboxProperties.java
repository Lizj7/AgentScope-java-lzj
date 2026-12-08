package com.hzbank.risk.newsagent.config.platform;

import com.hzbank.risk.newsagent.service.sandbox.opensandbox.VolumeMount;
import lombok.Data;
import lombok.Getter;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.cloud.context.config.annotation.RefreshScope;
import org.springframework.stereotype.Component;

import java.util.List;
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

    /** 沙箱容器内的工作区根路径（默认 /workspace，挂载当前任务最小子树）。 */
    private String workspaceRoot = "/workspace";

    /** 沙箱容器服务端最大存活时间（秒），作为异常崩溃场景的防泄漏兜底 TTL，默认 1800 秒（30 分钟）。 */
    private int timeoutSeconds = 1800;

    /** 可选容器 CPU 资源配额（如 "1" / "2"）。 */
    private String cpu;

    /** 可选容器内存资源配额（如 "2Gi"）。 */
    private String memory;

    /** 是否使用服务端代理访问沙箱内端口；开启后 SDK 经 server proxy 路由流量。 */
    private boolean useServerProxy;

    /** 重建沙箱时重放的扩展参数（注意：poolRef 与 volumes 挂载互斥）。 */
    private Map<String, String> extensions;

    /** 沙箱存储挂载列表（对齐内网 BatchSandbox 规范；池化模式 poolRef 下不可用）。 */
    private List<VolumeMount> volumes;

}
