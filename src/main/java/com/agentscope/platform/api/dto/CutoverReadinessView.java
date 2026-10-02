package com.agentscope.platform.api.dto;

import com.agentscope.platform.domain.CutoverMode;
import java.time.LocalDateTime;
import java.util.List;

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

    public record CutoverBlockerView(String code, int count, String message) {
    }

    public record CutoverSessionView(
            String sessionId,
            String runtime,
            String status,
            String currentStage,
            boolean checkpointAvailable,
            int pendingInteractions,
            LocalDateTime updatedAt) {
    }
}
