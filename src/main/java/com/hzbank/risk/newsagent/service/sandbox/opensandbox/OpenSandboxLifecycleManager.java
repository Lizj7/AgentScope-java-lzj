package com.hzbank.risk.newsagent.service.sandbox.opensandbox;

import com.hzbank.risk.newsagent.util.LogSupport;

import com.alibaba.opensandbox.sandbox.Sandbox;
import com.alibaba.opensandbox.sandbox.config.ConnectionConfig;
import com.hzbank.risk.newsagent.config.platform.SandboxProperties;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

/**
 * OpenSandbox 跨副本生命周期管理器。
 *
 * <p>在多副本 K8s 部署下，停止请求或僵尸巡检可能落在非执行副本上；本服务基于落库的
 * {@code jng_agent_session.sandbox_id} 通过 OpenSandbox SDK 远程连接并立即销毁容器，
 * 确保宿主机算力与并发槽位秒级释放。
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class OpenSandboxLifecycleManager {

    private final SandboxProperties sandboxProperties;

    /**
     * 静默远程销毁指定 OpenSandbox 容器实例；任何异常仅记告警日志，不中断主业务流程。
     *
     * @param sandboxId OpenSandbox 服务端容器实例 ID
     * @return true 表示已成功发送销毁指令；false 表示沙箱未启用、ID 为空或远程销毁失败
     */
    public boolean killSandboxQuietly(String sandboxId) {
        if (!sandboxProperties.isEnabled() || sandboxId == null || sandboxId.isBlank()) {
            return false;
        }
        String trimmedId = sandboxId.trim();
        long startNanos = System.nanoTime();
        Sandbox sandbox = null;
        try {
            sandbox =
                    Sandbox.connector()
                            .sandboxId(trimmedId)
                            .connectionConfig(buildConnectionConfig())
                            .connect();
            sandbox.kill();
            log.info("[沙箱] 远程销毁沙箱成功 sandboxId={} owned=true reason=跨副本生命周期销毁 costMs={}",
                    trimmedId, LogSupport.costMs(startNanos));
            return true;
        } catch (Exception e) {
            log.warn(
                    "[沙箱] 远程销毁沙箱失败 sandboxId={} reason=跨副本生命周期销毁 costMs={} error={}",
                    trimmedId,
                    LogSupport.costMs(startNanos),
                    LogSupport.error(e));
            return false;
        } finally {
            if (sandbox != null) {
                try {
                    sandbox.close();
                } catch (Exception e) {
                    log.debug(
                            "[沙箱] 关闭远程沙箱句柄失败 sandboxId={} error={}",
                            trimmedId,
                            LogSupport.error(e));
                }
            }
        }
    }

    /** 根据当前环境 {@link SandboxProperties} 构建 OpenSandbox 连接配置。 */
    private ConnectionConfig buildConnectionConfig() {
        ConnectionConfig.Builder builder = ConnectionConfig.builder();
        if (notBlank(sandboxProperties.getDomain())) {
            builder.domain(sandboxProperties.getDomain().trim());
        }
        if (notBlank(sandboxProperties.getProtocol())) {
            builder.protocol(sandboxProperties.getProtocol().trim());
        }
        if (notBlank(sandboxProperties.getApiKey())) {
            builder.apiKey(sandboxProperties.getApiKey().trim());
        }
        if (sandboxProperties.isUseServerProxy()) {
            builder.useServerProxy(true);
        }
        return builder.build();
    }

    /** 判断字符串是否非空且非纯空白。 */
    private static boolean notBlank(String value) {
        return value != null && !value.isBlank();
    }
}
