package com.hzbank.risk.newsagent.runtime;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.hzbank.risk.newsagent.common.platform.constant.RecordStatus;
import com.hzbank.risk.newsagent.config.platform.OpenAIModelFactory;
import com.hzbank.risk.newsagent.config.platform.PlatformProperties;
import com.hzbank.risk.newsagent.config.platform.SandboxProperties;
import com.hzbank.risk.newsagent.repository.platform.RuntimeConfigurationRepository;
import com.hzbank.risk.newsagent.runtime.RuntimeModels.AgentDefinition;
import com.hzbank.risk.newsagent.runtime.RuntimeModels.ExternalResult;
import com.hzbank.risk.newsagent.runtime.RuntimeModels.RuntimeCheckpoint;
import com.hzbank.risk.newsagent.runtime.RuntimeModels.SkillPackage;
import com.hzbank.risk.newsagent.runtime.async.AsyncServiceJobHandler;
import com.hzbank.risk.newsagent.runtime.async.AsyncServiceJobRegistry;
import com.hzbank.risk.newsagent.runtime.async.ControlledToolProvider;
import com.hzbank.risk.newsagent.service.platform.AsyncServiceJobQueuedEvent;
import com.hzbank.risk.newsagent.service.platform.RunArchiveService;
import com.hzbank.risk.newsagent.service.platform.RuntimeJournalService;
import com.hzbank.risk.newsagent.service.platform.SubagentSlotReleasedEvent;
import com.hzbank.risk.newsagent.workflow.platform.WorkflowManifestValidator;
import com.hzbank.risk.newsagent.workflow.platform.WorkflowState;
import com.hzbank.risk.newsagent.service.sandbox.opensandbox.OpenSandboxSandbox;
import com.hzbank.risk.newsagent.service.sandbox.opensandbox.OpenSandboxState;
import com.alibaba.opensandbox.sandbox.Sandbox;
import io.agentscope.core.message.Msg;
import io.agentscope.core.message.MsgRole;
import io.agentscope.core.middleware.ReasoningInput;
import com.hzbank.risk.newsagent.runtime.taskworkspace.StructuredToolResultOffloadMiddleware;
import io.agentscope.core.message.TextBlock;
import io.agentscope.core.message.ToolResultBlock;
import io.agentscope.core.message.ToolResultState;
import io.agentscope.core.message.ToolUseBlock;
import io.agentscope.core.model.ChatResponse;
import io.agentscope.core.tool.Toolkit;
import io.agentscope.extensions.model.openai.OpenAIChatModel;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.scheduling.TaskScheduler;
import org.springframework.test.util.ReflectionTestUtils;
import reactor.core.publisher.Flux;

import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

class AsyncServiceRuntimeTest {
    private final ObjectMapper mapper = new ObjectMapper();
    private final RuntimeStateCodec codec = new RuntimeStateCodec(mapper);
    private final AsyncServiceJobHandler handler = mock(AsyncServiceJobHandler.class);
    private final WorkflowManifestValidator.WorkflowSpec spec = new WorkflowManifestValidator().parse("""
            ---
            workflow:
              version: 1
              initial: last
              stages:
                last:
                  terminal: true
                  exit_requires: {tools: [LongLookup], stage_output: false}
            ---
            """);

    private AsyncServiceJobRegistry registry() {
        when(handler.toolName()).thenReturn("LongLookup");
        when(handler.description()).thenReturn("Perform a lookup");
        when(handler.inputSchema()).thenReturn(Map.of("type", "object", "properties", Map.of()));
        var other = mock(ControlledToolProvider.class);
        when(other.toolName()).thenReturn("PrivateTool");
        return new AsyncServiceJobRegistry(List.of(handler), List.of(other));
    }

    @Test
    void incompleteWorkflowNeverEnablesReadOnlyResume() {
        var runtime = new AgentScopeRuntime(null, null, null, null, null, null, codec, null, null, mapper, registry());
        var external = new ExternalResult(null, "reply", "call", "LongLookup", null, null,
                null, "last", "async_service_job", "job");
        var resume = new RuntimeCheckpoint("s", "r", "a", null, null, "go", null, null, null, null, external);
        assertTrue(runtime.readOnlyResume(resume, spec));
        assertFalse(runtime.readOnlyResume(resume, new WorkflowManifestValidator.WorkflowSpec(1, "last", null)));
        var noTools = new WorkflowManifestValidator.WorkflowExitRequirements(null, List.of(), false);
        for (var incomplete : List.of(
                new WorkflowManifestValidator.WorkflowStage(List.of(), true, null),
                new WorkflowManifestValidator.WorkflowStage(List.of(), true, noTools),
                new WorkflowManifestValidator.WorkflowStage(null, true, spec.stages().get("last").exitRequires()))) {
            var partial = new WorkflowManifestValidator.WorkflowSpec(1, "last", Map.of("last", incomplete));
            assertFalse(runtime.readOnlyResume(resume, partial));
        }
    }

    @Test
    void onlyDeclaredToolsAreMountedAndOldExternalJsonStillMeansHuman() throws Exception {
        var registry = registry();
        var plain = new Toolkit();
        registry.mount(plain, null);
        assertTrue(plain.getToolNames().isEmpty());
        var controlled = new Toolkit();
        registry.mount(controlled, spec);
        assertEquals(Set.of("LongLookup"), Set.copyOf(controlled.getToolNames()));
        var legacy = mapper.readValue("{\"interactionId\":\"human\"}", ExternalResult.class);
        assertFalse(legacy.fromAsyncJob());
        assertEquals("human", legacy.interactionId());
    }

    @Test
    void protectsControlledResultAndWholeMixedToolRound(@TempDir Path workDir) {
        var controlled = registry().names();
        var call = ToolUseBlock.builder().id("a").name("LongLookup").input(Map.of()).build();
        var read = ToolUseBlock.builder().id("b").name("read_file").input(Map.of("path", "local")).build();
        var assistant = Msg.builder().role(MsgRole.ASSISTANT).content(List.of(call, read)).build();
        var result = ToolResultBlock.text("[1,2,3,4,5,6,7]").withIdAndName("a", "LongLookup")
                .withState(ToolResultState.SUCCESS);
        var local = ToolResultBlock.text("local").withIdAndName("b", "read_file")
                .withState(ToolResultState.SUCCESS);
        var tools = Msg.builder().role(MsgRole.TOOL).content(List.of(result, local)).build();
        var messages = List.of(assistant, tools);
        assertEquals(1, StageToolHistory.pairs(messages, Set.of()).size());
        assertTrue(StageToolHistory.pairs(messages, controlled).isEmpty());
        var offload = new StructuredToolResultOffloadMiddleware(workDir, mapper, 1000, 5, 1, controlled);
        var input = new ReasoningInput(messages, List.of(), null);
        var captured = new java.util.concurrent.atomic.AtomicReference<ReasoningInput>();
        offload.onReasoning(null, null, input, projected -> {
            captured.set(projected);
            return Flux.empty();
        }).blockLast();
        assertEquals(messages, captured.get().messages());
    }

    @Test
    void realSdkSuspendsClosesMcpsAndReplaysSuccessInReadonlyWorkspace(@TempDir Path root) throws Exception {
        var configuration = mock(RuntimeConfigurationRepository.class);
        var properties = mock(PlatformProperties.class);
        when(properties.isModelConfigured()).thenReturn(true);
        var sandbox = mock(SandboxProperties.class);
        var definition = new AgentDefinition("fixture", "fixture", "rules", "model", 0.0, 10,
                List.of(new SkillPackage("s", "v", 1, "flow", "flow", "orchestrator", "flow", "", List.of())),
                List.of());
        var binding = mapper.createArrayNode();
        when(configuration.findPinnedAgent("fixture", binding)).thenReturn(definition);
        var journal = mock(RuntimeJournalService.class);
        var mcps = mock(McpClientFactory.class);
        var connected = mock(McpClientFactory.ConnectedMcps.class);
        when(mcps.connect(any(), any(), any(), any(), any())).thenReturn(connected);
        var materializer = mock(SkillPackageMaterializer.class);
        when(materializer.resolveTaskRootDir(any(), any(), any())).thenReturn(root);
        java.nio.file.Files.createDirectories(root.resolve("work"));
        var contracts = mock(HumanInteractionContractService.class);
        var runtime = new AgentScopeRuntime(properties, sandbox, configuration, materializer,
                mock(SessionPinnedSkillRepository.class), mcps, codec, journal, contracts, mapper, registry());
        ReflectionTestUtils.setField(runtime, "executionCoordinator", mock(SessionExecutionCoordinator.class));
        var checkpoint = new RuntimeCheckpoint("session", "run", "fixture", null, null, "go",
                codec.emptyEnvelope(), mapper.valueToTree(spec), mapper.valueToTree(WorkflowState.initial("last")),
                binding, null);
        var model = mock(OpenAIChatModel.class);
        when(model.getModelName()).thenReturn("model");
        List<List<Msg>> requests = new ArrayList<>();
        var call = ToolUseBlock.builder().id("call").name("LongLookup").input(Map.of("n", 1))
                .content("{\"n\":1}").build();
        when(model.stream(any(), any(), any())).thenAnswer(invocation -> {
            requests.add(List.copyOf(invocation.<List<Msg>>getArgument(0)));
            return Flux.just(ChatResponse.builder().id("reply-" + requests.size())
                    .content(requests.size() == 1 ? List.of(call) : List.of(TextBlock.builder().text("done").build()))
                    .build());
        });
        try (var factory = mockStatic(OpenAIModelFactory.class)) {
            factory.when(() -> OpenAIModelFactory.create(properties, "model", 0.0, true, "session")).thenReturn(model);
            var paused = runtime.registeringExecute(checkpoint, agent -> {});
            assertEquals(RecordStatus.WAITING_ASYNC_JOB, paused.status());
            assertNull(paused.pendingInteraction());
            assertEquals(1, paused.pendingAsyncJob().request().path("n").asInt());
            verifyNoInteractions(contracts);
            verify(connected).close();
            assertTrue(codec.decode(paused.stateJson(), "session").getContext().stream()
                    .flatMap(msg -> msg.getContentBlocks(ToolUseBlock.class).stream())
                    .anyMatch(tool -> "call".equals(tool.getId())));

            var receipt = new ExternalResult(null, paused.pendingAsyncJob().replyId(), "call", "LongLookup",
                    mapper.createObjectNode().put("answer", 42), paused.stateJson(), paused.workflowStateJson(),
                    "last", "async_service_job", "job");
            var resume = new RuntimeCheckpoint("session", "resume", "fixture", null, null, "go",
                    paused.stateJson(), checkpoint.workflowSpec(), paused.workflowStateJson(), binding, receipt);
            when(sandbox.isEnabled()).thenReturn(true);
            var result = runtime.registeringExecute(resume, agent -> {
                var tools = agent.getToolkit().getToolNames();
                assertTrue(tools.contains("read_file"));
                assertFalse(tools.contains("execute") || tools.contains("write_file") || tools.contains("edit_file"));
            });
            var results = requests.get(1).stream().flatMap(msg -> msg.getContentBlocks(ToolResultBlock.class).stream())
                    .filter(block -> "call".equals(block.getId())).toList();
            assertEquals(1, results.size());
            assertEquals(ToolResultState.SUCCESS, results.get(0).getState());
            assertEquals("LongLookup", results.get(0).getName());
            assertEquals(RecordStatus.SUCCEEDED, result.status());
            var scripts = new WorkflowManifestValidator.WorkflowSpec(1, "last", Map.of(
                    "last", new WorkflowManifestValidator.WorkflowStage(List.of("next"), false,
                            spec.stages().get("last").exitRequires()),
                    "next", new WorkflowManifestValidator.WorkflowStage(List.of(), true,
                            new WorkflowManifestValidator.WorkflowExitRequirements(
                                    List.of("execute"), List.of(), false))));
            assertFalse(runtime.readOnlyResume(resume, scripts));
            when(handler.requiresSandboxOnResume("last")).thenReturn(true);
            assertFalse(runtime.readOnlyResume(resume, spec));
        }
    }

    @Test
    void asyncPauseDestroysOnlyItsOwnedContainerEvenAfterSdkDetachesHandle() throws Exception {
        var runtime = new AgentScopeRuntime(null, null, null, null, null, null, codec, null, null, mapper, registry());
        var sandbox = mock(OpenSandboxSandbox.class);
        var other = mock(OpenSandboxSandbox.class);
        var handle = mock(Sandbox.class);
        var unrelated = mock(Sandbox.class);
        when(sandbox.getHandle()).thenReturn(handle);
        when(sandbox.getSandboxState()).thenReturn(new OpenSandboxState());
        when(other.getHandle()).thenReturn(unrelated);
        runtime.trackSandbox("s", sandbox);
        runtime.trackSandbox("other", other);
        when(sandbox.getHandle()).thenReturn(null);
        runtime.releaseSandbox("s", true);
        runtime.releaseSandbox("s", true);
        runtime.releaseSandbox("other", false);
        verify(handle).kill();
        verify(handle).close();
        verifyNoInteractions(unrelated);
    }

    @Test
    void slotIsReleasedAfterJournalAndBeforeEnqueueWithoutArchive() {
        var journal = mock(RuntimeJournalService.class);
        var runtime = mock(AgentScopeRuntime.class);
        var archive = mock(RunArchiveService.class);
        var events = mock(ApplicationEventPublisher.class);
        var checkpoint = new RuntimeCheckpoint("s", "r", "a", "c", null, "go",
                codec.emptyEnvelope(), null, null, null, null);
        when(journal.claimExecution(checkpoint)).thenReturn(true);
        var paused = new RuntimeModels.RuntimeResult(RecordStatus.WAITING_ASYNC_JOB, null, codec.emptyEnvelope(),
                mapper.createObjectNode(), "last", null, null, List.of(),
                new RuntimeModels.PendingAsyncJob("reply", "call", "LongLookup", mapper.createObjectNode()));
        when(runtime.registeringExecute(any(), any())).thenReturn(paused);
        var coordinator = new SessionExecutionCoordinator(Runnable::run, mock(TaskScheduler.class), runtime,
                journal, new PlatformProperties(), archive, events);
        org.mockito.Mockito.doAnswer(invocation -> {
            assertFalse(coordinator.isActive("s"));
            return null;
        }).when(events).publishEvent(any(AsyncServiceJobQueuedEvent.class));
        coordinator.submitCheckpointAsync(checkpoint);
        var order = org.mockito.Mockito.inOrder(journal, events);
        order.verify(journal).finish(checkpoint, paused);
        order.verify(events).publishEvent(new AsyncServiceJobQueuedEvent("s"));
        verify(events).publishEvent(new SubagentSlotReleasedEvent("s", RecordStatus.WAITING_ASYNC_JOB));
        verifyNoInteractions(archive);
    }
}
