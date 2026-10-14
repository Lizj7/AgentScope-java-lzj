package com.agentscope.platform.application;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.agentscope.platform.common.exception.ApiRequestException;
import com.agentscope.platform.config.PlatformProperties;
import com.agentscope.platform.domain.CutoverMode;
import com.agentscope.platform.persistence.repository.CutoverReadinessRepository;
import com.agentscope.platform.persistence.repository.CutoverReadinessRepository.IncompleteSession;
import com.agentscope.platform.service.CutoverService;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.Mock;
import org.mockito.MockitoAnnotations;

import java.time.LocalDateTime;
import java.util.List;

class CutoverServiceTest {

    private final PlatformProperties properties = new PlatformProperties();

    @Mock private CutoverReadinessRepository repository;

    private CutoverService service;

    @BeforeEach
    void setUp() {
        MockitoAnnotations.openMocks(this);
        service = new CutoverService(properties, repository);
    }

    @Test
    void shouldFailClosedInDrainModeWithoutReadingSessionState() {
        assertThatThrownBy(service::requireSessionCreationAllowed)
                .isInstanceOf(ApiRequestException.class)
                .satisfies(
                        exception ->
                                assertThat(((ApiRequestException) exception).getDetail())
                                        .asString()
                                        .contains("cutover_mode_blocks_creation", "DRAIN"));

        verify(repository, never()).findIncompleteSessions();
    }

    @Test
    void shouldAllowCanaryAfterVerificationWhenLegacyWorkerIsNotNeeded() {
        verified(CutoverMode.CANARY);
        when(repository.findIncompleteSessions()).thenReturn(List.of());

        service.requireSessionCreationAllowed();

        assertThat(service.readiness().readyForCanary()).isTrue();
    }

    @Test
    void shouldAllowCanaryWithRuntimeSafeLegacyWorker() {
        verified(CutoverMode.CANARY);
        properties.setLegacyWorkerEnabled(true);
        when(repository.findIncompleteSessions())
                .thenReturn(List.of(session("legacy-1", false, "waiting_human", true, 1)));

        service.requireSessionCreationAllowed();

        assertThat(service.readiness().readyForCanary()).isTrue();
        assertThat(service.readiness().readyForFullCutover()).isFalse();
    }

    @Test
    void shouldBlockFullModeWhileAnyRecoverableLegacySessionRemains() {
        verified(CutoverMode.FULL);
        properties.setLegacyWorkerEnabled(true);
        when(repository.findIncompleteSessions())
                .thenReturn(
                        List.of(
                                session("legacy-running", false, "running", true, 0),
                                session("legacy-waiting", false, "waiting_human", true, 1),
                                session("legacy-failed", false, "failed", true, 0),
                                session("java-waiting", true, "waiting_human", true, 1),
                                session("unrecoverable", false, "failed", false, 0)));

        assertThatThrownBy(service::requireSessionCreationAllowed)
                .isInstanceOf(ApiRequestException.class)
                .hasMessageContaining("cutover_blocked");

        var readiness = service.readiness();
        assertThat(readiness.legacyRunning()).isEqualTo(1);
        assertThat(readiness.legacyWaitingHuman()).isEqualTo(1);
        assertThat(readiness.legacyRecoverableFailed()).isEqualTo(1);
        assertThat(readiness.javaWaitingHuman()).isEqualTo(1);
        assertThat(readiness.fullCutoverBlockers())
                .extracting(blocker -> blocker.code())
                .contains("legacy_running", "legacy_waiting_human", "legacy_recoverable_failed");
        assertThat(readiness.incompleteSessions())
                .extracting(session -> session.sessionId())
                .doesNotContain("unrecoverable");
    }

    @Test
    void shouldAllowExplicitTestOverrideWithoutClaimingReadiness() {
        properties.setCutoverMode(CutoverMode.FULL);
        properties.setCutoverEnforceReadiness(false);

        service.requireSessionCreationAllowed();

        verify(repository, never()).findIncompleteSessions();
    }

    private void verified(CutoverMode mode) {
        properties.setCutoverMode(mode);
        properties.setCutoverDatabaseBackupVerified(true);
        properties.setCutoverDataBackupVerified(true);
        properties.setCutoverShadowVerified(true);
        properties.setCutoverLegacyRoutingVerified(true);
        properties.setCutoverSecurityVerified(true);
    }

    private IncompleteSession session(
            String id,
            boolean javaRuntime,
            String status,
            boolean checkpointAvailable,
            int pendingInteractions) {
        return new IncompleteSession(
                id,
                javaRuntime,
                status,
                "entity_resolution",
                checkpointAvailable,
                pendingInteractions,
                LocalDateTime.of(2026, 10, 1, 12, 0));
    }
}
