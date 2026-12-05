package com.hzbank.risk.newsagent.dto.platform;

import com.hzbank.risk.newsagent.domain.platform.CutoverMode;

import java.time.LocalDateTime;
import java.util.List;

/** CutoverReadinessView 类型，封装当前模块的数据与行为。 */
public record CutoverReadinessView(
        CutoverMode mode,
        boolean acceptsNewJavaSessions,
        boolean readinessEnforced,
        boolean databaseBackupVerified,
        boolean dataBackupVerified,
        boolean shadowVerified,
        boolean legacyRoutingVerified,
        boolean securityVerified,
        boolean legacyWorkerEnabled,
        boolean readyForCanary,
        boolean readyForFullCutover,
        int legacyRunning,
        int legacyWaitingHuman,
        int legacyRecoverableFailed,
        int javaRunning,
        int javaWaitingHuman,
        int javaRecoverableFailed,
        List<CutoverBlockerView> canaryBlockers,
        List<CutoverBlockerView> fullCutoverBlockers,
        List<CutoverSessionView> incompleteSessions) {

    /** CutoverBlockerView 类型，封装当前模块的数据与行为。 */
    public record CutoverBlockerView(String code, int count, String message) {}

    /** CutoverSessionView 类型，封装当前模块的数据与行为。 */
    public record CutoverSessionView(
            String sessionId,
            String runtime,
            String status,
            String currentStage,
            boolean checkpointAvailable,
            int pendingInteractions,
            LocalDateTime updatedAt) {}
}
