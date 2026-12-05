package com.hzbank.risk.newsagent.repository.platform;

import com.hzbank.risk.newsagent.common.platform.constant.RecordStatus;
import com.hzbank.risk.newsagent.mapper.platform.JngAgentSessionMapper;
import com.hzbank.risk.newsagent.mapper.platform.projection.IncompleteSessionProjection;

import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;
import java.util.List;

/** 切流就绪检查持久层仓储。 */
@Repository
@lombok.RequiredArgsConstructor
public class CutoverReadinessRepository {

    private static final String JAVA_RUNTIME = "agentscope-java";

    private final JngAgentSessionMapper jngAgentSessionMapper;

    /** 查询所有未终态会话及其检查点/待审交互摘要。 */
    public List<IncompleteSession> findIncompleteSessions() {
        return jngAgentSessionMapper.findIncompleteSessions().stream()
                .map(IncompleteSession::from)
                .toList();
    }

    public record IncompleteSession(
            String sessionId,
            boolean javaRuntime,
            String status,
            String currentStage,
            boolean checkpointAvailable,
            int pendingInteractions,
            LocalDateTime updatedAt) {

        public String runtime() {
            return javaRuntime ? JAVA_RUNTIME : "legacy-or-unknown";
        }

        public boolean isRecoverableFailed() {
            return RecordStatus.FAILED.equals(status) && checkpointAvailable;
        }

        private static IncompleteSession from(IncompleteSessionProjection data) {
            return new IncompleteSession(
                    data.getId(),
                    JAVA_RUNTIME.equals(data.getRuntimeName()),
                    data.getStatus(),
                    data.getCurrentStage(),
                    data.getCheckpointAvailable() == 1,
                    data.getPendingInteractions(),
                    data.getUpdatedAt());
        }
    }
}
