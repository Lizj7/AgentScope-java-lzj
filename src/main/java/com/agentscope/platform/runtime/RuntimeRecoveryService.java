package com.agentscope.platform.runtime;

import com.agentscope.platform.common.constant.ErrorMessages;
import com.agentscope.platform.config.PlatformProperties;
import com.agentscope.platform.persistence.mapper.JngAgentRunMapper;
import com.agentscope.platform.persistence.mapper.JngAgentSessionMapper;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.context.event.EventListener;
import org.springframework.dao.DataAccessException;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.util.Map;

/** RuntimeRecoveryService 业务服务，负责业务校验与流程协调。 */
@Component
@lombok.RequiredArgsConstructor
public class RuntimeRecoveryService {

    private static final Logger LOGGER = LoggerFactory.getLogger(RuntimeRecoveryService.class);

    private final JngAgentSessionMapper jngAgentSessionMapper;

    private final JngAgentRunMapper jngAgentRunMapper;

    private final PlatformProperties properties;

    /** 处理 markExpiredJavaExecutionsFailed 对应的业务逻辑。 */
    @EventListener(ApplicationReadyEvent.class)
    @Transactional
    public void markExpiredJavaExecutionsFailed() {
        try {
            Map<String, Object> parameters =
                    Map.of(
                            "leaseSeconds",
                            properties.getRuntimeLeaseSeconds(),
                            "error",
                            ErrorMessages
                                    .AGENT_RUNTIME_LEASE_EXPIRED_RETRY_FROM_THE_JAVA_CHECKPOINT);
            int sessions = jngAgentSessionMapper.failExpiredSessions(parameters);
            int runs = jngAgentRunMapper.failExpiredRuns(parameters);
            if (sessions > 0 || runs > 0) {
                LOGGER.warn(
                        "Marked {} expired Java sessions and {} runs as failed", sessions, runs);
            }
        } catch (DataAccessException exception) {
            LOGGER.warn("Unable to scan expired AgentScope Java sessions", exception);
        }
    }
}
