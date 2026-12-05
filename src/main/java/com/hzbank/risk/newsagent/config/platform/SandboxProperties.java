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

    /** 沙箱容器内的工作区根路径（默认 /workspace，挂载当前任务最小子树）。 */
    private String workspaceRoot = "/workspace";

    /** 卷挂载模式：host（本地 Docker 绑定挂载当前任务目录）、pvc（内网 K8s PVC+subPath）、none（不挂卷）。 */
    private String mountMode = "host";

    /** PVC 模式下的共享 NAS 卷名称（如 nas-workspaces-pvc）。 */
    private String pvcClaimName;

    /** 沙箱容器服务端最大存活时间（秒），作为异常崩溃场景的防泄漏兜底 TTL，默认 1800 秒（30 分钟）。 */
    private int timeoutSeconds = 1800;

    /** 可选容器 CPU 资源配额（如 "1" / "2"）。 */
    private String cpu;

    /** 可选容器内存资源配额（如 "2Gi"）。 */
    private String memory;

    /** 是否使用服务端代理访问沙箱内端口；开启后 SDK 经 server proxy 路由流量。 */
    private boolean useServerProxy;

    /** 重建沙箱时重放的扩展参数。 */
    private Map<String, String> extensions;

}
