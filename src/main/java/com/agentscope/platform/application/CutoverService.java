package com.agentscope.platform.application;

import com.agentscope.platform.api.ApiRequestException;
import com.agentscope.platform.api.dto.CutoverReadinessView;
import com.agentscope.platform.api.dto.CutoverReadinessView.CutoverBlockerView;
import com.agentscope.platform.api.dto.CutoverReadinessView.CutoverSessionView;
import com.agentscope.platform.config.PlatformProperties;
import com.agentscope.platform.domain.CutoverMode;
import com.agentscope.platform.persistence.CutoverReadinessRepository;
import com.agentscope.platform.persistence.CutoverReadinessRepository.IncompleteSession;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class CutoverService {

    private final PlatformProperties properties;

    private final CutoverReadinessRepository repository;

    public CutoverService(
            PlatformProperties properties,
            CutoverReadinessRepository repository) {
        this.properties = properties;
        this.repository = repository;
    }

    @Transactional(readOnly = true)
    public CutoverReadinessView readiness() {
        List<IncompleteSession> sessions = repository.findIncompleteSessions();
        int legacyRunning = count(sessions, false, "running", false);
        int legacyWaiting = count(sessions, false, "waiting_human", false);
        int legacyFailed = count(sessions, false, "failed", true);
        int javaRunning = count(sessions, true, "running", false);
        int javaWaiting = count(sessions, true, "waiting_human", false);
        int javaFailed = count(sessions, true, "failed", true);
        int legacyIncomplete = legacyRunning + legacyWaiting + legacyFailed;

        List<CutoverBlockerView> sharedBlockers = verificationBlockers();
        List<CutoverBlockerView> canaryBlockers = new ArrayList<>(sharedBlockers);
        if (legacyIncomplete > 0 && !properties.isLegacyWorkerEnabled()) {
            canaryBlockers.add(new CutoverBlockerView(
                    "legacy_worker_not_verified",
                    legacyIncomplete,
                    "Legacy sessions remain, but a runtime-safe Python legacy worker is not enabled"));
        }
        List<CutoverBlockerView> fullBlockers = new ArrayList<>(sharedBlockers);
        addLegacyBlocker(fullBlockers, "legacy_running", legacyRunning,
                "Legacy running sessions must finish before full cutover");
        addLegacyBlocker(fullBlockers, "legacy_waiting_human", legacyWaiting,
                "Legacy human checkpoints must be completed by the Python worker");
        addLegacyBlocker(fullBlockers, "legacy_recoverable_failed", legacyFailed,
                "Recoverable legacy failures must be resolved or explicitly retired");

        List<CutoverSessionView> views = sessions.stream()
                .filter(session -> !"failed".equals(session.status())
                        || session.isRecoverableFailed())
                .map(session -> new CutoverSessionView(
                        session.sessionId(),
                        session.runtime(),
                        session.status(),
                        session.currentStage(),
                        session.checkpointAvailable(),
                        session.pendingInteractions(),
                        session.updatedAt()))
                .toList();
        CutoverMode mode = properties.getCutoverMode();
        return new CutoverReadinessView(
                mode,
                mode.acceptsNewJavaSessions(),
                properties.isCutoverEnforceReadiness(),
                properties.isCutoverDatabaseBackupVerified(),
                properties.isCutoverDataBackupVerified(),
                properties.isCutoverShadowVerified(),
                properties.isCutoverLegacyRoutingVerified(),
                properties.isCutoverSecurityVerified(),
                properties.isLegacyWorkerEnabled(),
                canaryBlockers.isEmpty(),
                fullBlockers.isEmpty(),
                legacyRunning,
                legacyWaiting,
                legacyFailed,
                javaRunning,
                javaWaiting,
                javaFailed,
                List.copyOf(canaryBlockers),
                List.copyOf(fullBlockers),
                views);
    }

    public void requireSessionCreationAllowed() {
        CutoverMode mode = properties.getCutoverMode();
        if (!mode.acceptsNewJavaSessions()) {
            throw blocked(mode, List.of(new CutoverBlockerView(
                    "cutover_mode_blocks_creation",
                    1,
                    "New Java sessions are disabled in " + mode + " mode")));
        }
        if (!properties.isCutoverEnforceReadiness()) {
            return;
        }
        CutoverReadinessView view = readiness();
        List<CutoverBlockerView> blockers = mode == CutoverMode.CANARY
                ? view.canaryBlockers()
                : view.fullCutoverBlockers();
        if (!blockers.isEmpty()) {
            throw blocked(mode, blockers);
        }
    }

    public CutoverMode currentMode() {
        return properties.getCutoverMode();
    }

    private List<CutoverBlockerView> verificationBlockers() {
        List<CutoverBlockerView> blockers = new ArrayList<>();
        if (!properties.isCutoverDatabaseBackupVerified()) {
            blockers.add(new CutoverBlockerView(
                    "database_backup_unverified", 1, "Database backup has not been verified"));
        }
        if (!properties.isCutoverDataBackupVerified()) {
            blockers.add(new CutoverBlockerView(
                    "data_backup_unverified", 1, "Runtime data backup has not been verified"));
        }
        if (!properties.isCutoverShadowVerified()) {
            blockers.add(new CutoverBlockerView(
                    "shadow_verification_unverified", 1,
                    "Fixed-sample Java shadow comparison has not been verified"));
        }
        if (!properties.isCutoverLegacyRoutingVerified()) {
            blockers.add(new CutoverBlockerView(
                    "legacy_routing_unverified", 1,
                    "Sticky runtime routing and bidirectional checkpoint rejection are unverified"));
        }
        if (!properties.isCutoverSecurityVerified()) {
            blockers.add(new CutoverBlockerView(
                    "management_security_unverified", 1,
                    "MCP management authorization and child-process secret isolation are unverified"));
        }
        return blockers;
    }

    private int count(
            List<IncompleteSession> sessions,
            boolean javaRuntime,
            String status,
            boolean requireCheckpoint) {
        return (int) sessions.stream()
                .filter(session -> session.javaRuntime() == javaRuntime)
                .filter(session -> status.equals(session.status()))
                .filter(session -> !requireCheckpoint || session.checkpointAvailable())
                .count();
    }

    private void addLegacyBlocker(
            List<CutoverBlockerView> blockers,
            String code,
            int count,
            String message) {
        if (count > 0) {
            blockers.add(new CutoverBlockerView(code, count, message));
        }
    }

    private ApiRequestException blocked(
            CutoverMode mode,
            List<CutoverBlockerView> blockers) {
        Map<String, Object> detail = new LinkedHashMap<>();
        detail.put("code", "cutover_blocked");
        detail.put("mode", mode);
        detail.put("message", "Java session creation is blocked by the cutover policy");
        detail.put("blockers", blockers);
        return new ApiRequestException(HttpStatus.CONFLICT, detail);
    }
}
