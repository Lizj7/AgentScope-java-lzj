package com.hzbank.risk.newsagent.runtime;

import com.hzbank.risk.newsagent.common.platform.constant.ErrorMessages;
import com.hzbank.risk.newsagent.config.platform.PlatformProperties;
import com.hzbank.risk.newsagent.mapper.platform.JngAgentRunMapper;
import com.hzbank.risk.newsagent.mapper.platform.JngAgentSessionMapper;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.context.event.EventListener;
import org.springframework.dao.DataAccessException;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

/** 应用启动时的运行时故障恢复监听器：扫描并关闭租约超时的 Java 会话与运行记录。 */
@Component
@lombok.RequiredArgsConstructor
public class RuntimeRecoveryService {

    private static final Logger LOGGER = LoggerFactory.getLogger(RuntimeRecoveryService.class);

    private final JngAgentSessionMapper jngAgentSessionMapper;

    private final JngAgentRunMapper jngAgentRunMapper;

    private final PlatformProperties properties;

    /**
     * 【事件驱动 | Spring @EventListener(ApplicationReadyEvent.class)】
     * 应用完全启动就绪后自动触发，扫描租约已过期的 AgentScope Java 运行中会话与 run，
     * 批量标记为 failed 以便前端从检查点安全发起重试。
     */
    @EventListener(ApplicationReadyEvent.class)
    @Transactional
    public void markExpiredJavaExecutionsFailed() {
        try {
            int leaseSeconds = properties.getRuntimeLeaseSeconds();
            int sessions = jngAgentSessionMapper.failExpiredSessions(leaseSeconds);
            int runs =
                    jngAgentRunMapper.failExpiredRuns(
                            leaseSeconds,
                            ErrorMessages
                                    .AGENT_RUNTIME_LEASE_EXPIRED_RETRY_FROM_THE_JAVA_CHECKPOINT);
            if (sessions > 0 || runs > 0) {
                LOGGER.warn(
                        "Marked {} expired Java sessions and {} runs as failed", sessions, runs);
            }
        } catch (DataAccessException exception) {
            LOGGER.warn("Unable to scan expired AgentScope Java sessions", exception);
        }
    }
}
