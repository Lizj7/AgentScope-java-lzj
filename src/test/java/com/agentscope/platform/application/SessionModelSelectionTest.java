package com.agentscope.platform.application;



import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import com.agentscope.platform.common.exception.ApiRequestException;
import com.agentscope.platform.config.PlatformProperties;
import com.agentscope.platform.domain.CutoverMode;
import com.agentscope.platform.dto.RuntimeRequests.SessionCreateRequest;
import com.agentscope.platform.dto.SessionViews.AgentSessionView;
import com.agentscope.platform.persistence.repository.RuntimeConfigurationRepository;
import com.agentscope.platform.persistence.repository.SessionCommandRepository;
import com.agentscope.platform.persistence.repository.SessionCommandRepository.CreatedSession;
import com.agentscope.platform.persistence.repository.SessionCommandRepository.LockedSession;
import com.agentscope.platform.persistence.repository.SessionQueryRepository;
import com.agentscope.platform.runtime.RuntimeModels.AgentDefinition;
import com.agentscope.platform.runtime.RuntimeModels.RuntimeCheckpoint;
import com.agentscope.platform.runtime.RuntimeModels.SkillPackage;
import com.agentscope.platform.runtime.RuntimeStateCodec;
import com.agentscope.platform.runtime.SessionExecutionCoordinator;
import com.agentscope.platform.service.CutoverService;
import com.agentscope.platform.service.ModelCatalogService;
import com.agentscope.platform.service.RuntimeCommandService;
import com.agentscope.platform.workflow.WorkflowManifestValidator;
import com.fasterxml.jackson.databind.ObjectMapper;

import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;
import java.util.Optional;

class SessionModelSelectionTest {

    @Test
    void shouldPinSelectedModelWithoutChangingAgentOrCallingModel() throws Exception {
        AgentDefinition agent = agent();
        RuntimeConfigurationRepository configuration = mock(RuntimeConfigurationRepository.class);
        when(configuration.findCurrentAgent("agent")).thenReturn(Optional.of(agent));
        when(configuration.bindingSnapshot(any())).thenCallRealMethod();
        SessionCommandRepository commands = mock(SessionCommandRepository.class);
        when(commands.insertSession(any(), any(), any(), any(), any(), any(), any()))
                .thenReturn(new CreatedSession("session", "run"));
        when(commands.lockSession("session"))
                .thenReturn(
                        Optional.of(
                                new LockedSession(
                                        "session", "agent", "running", null, "news", null, null,
                                        null, null)));
        RuntimeCheckpoint checkpoint =
                new RuntimeCheckpoint(
                        "session", "run", "agent", "news", null, null, null, null, null);
        when(commands.checkpoint(any(), eq("run"), eq("news"), isNull())).thenReturn(checkpoint);
        SessionQueryRepository queries = mock(SessionQueryRepository.class);
        when(queries.findById("session"))
                .thenReturn(
                        Optional.of(
                                new AgentSessionView(
                                        "session", "agent", "news", "running", null, "news", null,
                                        null, null, null, null, null, null, List.of(), List.of(),
                                        List.of(), "model-b")));
        SessionExecutionCoordinator coordinator = mock(SessionExecutionCoordinator.class);
        CutoverService cutover = mock(CutoverService.class);
        when(cutover.currentMode()).thenReturn(CutoverMode.DRAIN);
        ObjectMapper mapper = new ObjectMapper();
        RuntimeCommandService service =
                new RuntimeCommandService(
                        cutover,
                        configuration,
                        commands,
                        queries,
                        null,
                        null,
                        new WorkflowManifestValidator(),
                        new RuntimeStateCodec(mapper),
                        coordinator,
                        null,
                        null,
                        mapper,
                        catalog());
        service.createSession(new SessionCreateRequest("agent", "news", "model-b"));
        ArgumentCaptor<Object> snapshot = ArgumentCaptor.forClass(Object.class);
        verify(commands)
                .insertSession(
                        eq("agent"),
                        eq("model-b"),
                        eq("news"),
                        any(),
                        any(),
                        snapshot.capture(),
                        any());
        List<?> entries = (List<?>) snapshot.getValue();
        assertThat(((Map<?, ?>) entries.get(0)).get("model_name")).isEqualTo("model-b");
        assertThat(agent.modelName()).isEqualTo("model-a");
        verify(coordinator).submit(checkpoint);
        assertThat(catalog().forTask(agent, null).modelName()).isEqualTo("model-a");
        assertThat(
                        catalog()
                                .forTask(
                                        new AgentDefinition(
                                                "id", "name", "prompt", "retired", null, 10,
                                                List.of(), List.of()),
                                        null)
                                .modelName())
                .isEqualTo("model-a");
    }

    @Test
    void shouldRejectUnavailableModelBeforeCreatingSession() throws Exception {
        RuntimeConfigurationRepository configuration = mock(RuntimeConfigurationRepository.class);
        when(configuration.findCurrentAgent("agent")).thenReturn(Optional.of(agent()));
        SessionCommandRepository commands = mock(SessionCommandRepository.class);
        RuntimeCommandService service =
                new RuntimeCommandService(
                        mock(CutoverService.class),
                        configuration,
                        commands,
                        null,
                        null,
                        null,
                        null,
                        null,
                        null,
                        null,
                        null,
                        null,
                        catalog());
        assertThatThrownBy(
                        () ->
                                service.createSession(
                                        new SessionCreateRequest("agent", "news", "unknown")))
                .isInstanceOf(ApiRequestException.class)
                .hasMessageContaining("LLM_MODELS");
        verifyNoInteractions(commands);
    }

    private ModelCatalogService catalog() {
        PlatformProperties properties = new PlatformProperties();
        properties.setLlmModel("model-a");
        properties.setLlmModels(" model-a, model-b,model-b, ");
        ModelCatalogService catalog = new ModelCatalogService(properties);
        assertThat(catalog.catalog().models()).containsExactly("model-a", "model-b");
        return catalog;
    }

    private AgentDefinition agent() throws Exception {
        SkillPackage skill =
                new SkillPackage(
                        "skill",
                        "version",
                        5,
                        "orchestrator",
                        "",
                        "orchestrator",
                        Files.readString(Path.of("docs/skills/opinion-risk-investigation-v5.md")),
                        "checksum",
                        List.of());
        return new AgentDefinition(
                "agent", "assistant", "prompt", "model-a", 0.2, 10, List.of(skill), List.of());
    }
}
