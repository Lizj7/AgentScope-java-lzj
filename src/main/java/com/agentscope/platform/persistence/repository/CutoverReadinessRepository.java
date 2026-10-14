package com.agentscope.platform.persistence.repository;

import com.agentscope.platform.common.constant.RecordStatus;
import com.agentscope.platform.persistence.mapper.JngAgentSessionMapper;
import com.agentscope.platform.persistence.projection.IncompleteSessionProjection;

import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;

/** CutoverReadinessRepository 持久层聚合适配器，协调 Mapper 结果与业务对象转换。 */
@Repository
@lombok.RequiredArgsConstructor
public class CutoverReadinessRepository {

    private static final String JAVA_RUNTIME = "agentscope-java";

    private final JngAgentSessionMapper jngAgentSessionMapper;

    /** 查询并返回匹配的业务数据。 */
    public List<IncompleteSession> findIncompleteSessions() {
        return jngAgentSessionMapper.findIncompleteSessions(Map.of()).stream()
                .map(IncompleteSession::from)
                .toList();
    }

    /** IncompleteSession 类型，封装当前模块的数据与行为。 */
    public record IncompleteSession(
            String sessionId,
            boolean javaRuntime,
            String status,
            String currentStage,
            boolean checkpointAvailable,
            int pendingInteractions,
            LocalDateTime updatedAt) {

        /** 处理 runtime 对应的业务逻辑。 */
        public String runtime() {
            return javaRuntime ? JAVA_RUNTIME : "legacy-or-unknown";
        }

        /** 判断当前对象是否满足指定业务条件。 */
        public boolean isRecoverableFailed() {
            return RecordStatus.FAILED.equals(status) && checkpointAvailable;
        }

        /** 处理 from 对应的业务逻辑。 */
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
