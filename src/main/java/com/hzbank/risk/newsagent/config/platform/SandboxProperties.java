package com.hzbank.risk.newsagent.config.platform;

import com.hzbank.risk.newsagent.service.sandbox.opensandbox.VolumeMount;
import lombok.Data;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.RequiredArgsConstructor;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.cloud.context.config.annotation.RefreshScope;
import org.springframework.stereotype.Component;

import java.time.Duration;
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

    /** 启动时校验绑定资产完整性和容器挂载可见性。 */
    private boolean strictAssetCheck = true;

    /** 强制保护只读 SKILL 并在阶段发布前核验正式脚本回执。 */
    private boolean enforceOfficialValidationScript = true;

    private String domain;

    private String protocol;

    private String image;

    private String apiKey;

    /** 沙箱容器内的工作区根路径（默认 /home/app/nas-data/workspace ，挂载当前任务最小子树）。 */
    private String workspaceRoot = "/home/app/nas-data/workspace";

    private boolean useServerProxy;

    private Map<String, String> extensions;

    private List<VolumeMount> volumes;

    // ------------------------------------------------------------------
    // 沙箱 TTL 续期配置
    // ------------------------------------------------------------------

    private Renewal renewal;

    /** 沙箱续期时机与失败重试限制。 */
    @Data
    public static class Renewal {
        /** 是否启用沙箱自动续期，默认 true。 */
        private boolean enabled;

        /** 续期提前窗口（到期前多久触发续期），默认 2 分钟。 */
        private Duration before;

        /** 每次续期延长的时长，默认 10 分钟。 */
        private Duration extension;

        /** 续期连续失败上限，超过后不再重试，默认 3 次。 */
        private int maxFailures;
    }

}
