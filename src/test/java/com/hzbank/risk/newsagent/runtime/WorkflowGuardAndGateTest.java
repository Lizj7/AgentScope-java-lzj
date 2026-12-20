package com.hzbank.risk.newsagent.runtime;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.hzbank.risk.newsagent.common.platform.constant.RecordStatus;
import com.hzbank.risk.newsagent.common.platform.exception.ApiRequestException;
import com.hzbank.risk.newsagent.config.platform.OpenAIModelFactory;
import com.hzbank.risk.newsagent.config.platform.PlatformProperties;
import com.hzbank.risk.newsagent.config.platform.SandboxProperties;
import com.hzbank.risk.newsagent.dto.platform.SessionViews.AgentSessionView;
import com.hzbank.risk.newsagent.entity.platform.JngAgentSessionEntity;
import com.hzbank.risk.newsagent.mapper.platform.JngAgentMessageMapper;
import com.hzbank.risk.newsagent.mapper.platform.JngAgentRunMapper;
import com.hzbank.risk.newsagent.mapper.platform.JngAgentSessionMapper;
import com.hzbank.risk.newsagent.mapper.platform.support.JsonColumnMapper;
import com.hzbank.risk.newsagent.repository.platform.ChatRepository;
import com.hzbank.risk.newsagent.repository.platform.RuntimeConfigurationRepository;
import com.hzbank.risk.newsagent.repository.platform.SessionCommandRepository;
import com.hzbank.risk.newsagent.repository.platform.SessionCommandRepository.LockedSession;
import com.hzbank.risk.newsagent.repository.platform.SessionQueryRepository;
import com.hzbank.risk.newsagent.runtime.RuntimeModels.AgentDefinition;
import com.hzbank.risk.newsagent.runtime.RuntimeModels.RuntimeCheckpoint;
import com.hzbank.risk.newsagent.runtime.RuntimeModels.SkillPackage;
import com.hzbank.risk.newsagent.service.platform.RuntimeCommandService;
import com.hzbank.risk.newsagent.service.platform.RuntimeJournalService;
import com.hzbank.risk.newsagent.workflow.platform.WorkflowGuard;
import com.hzbank.risk.newsagent.workflow.platform.WorkflowManifestValidator;
import com.hzbank.risk.newsagent.workflow.platform.WorkflowManifestValidator.WorkflowSpec;
import com.hzbank.risk.newsagent.workflow.platform.WorkflowState;
import io.agentscope.core.agent.Agent;
import io.agentscope.core.agent.RuntimeContext;
import io.agentscope.core.event.AgentEvent;
import io.agentscope.core.event.ToolResultEndEvent;
import io.agentscope.core.event.ToolResultStartEvent;
import io.agentscope.core.event.ToolResultTextDeltaEvent;
import io.agentscope.core.message.ContentBlock;
import io.agentscope.core.message.Msg;
import io.agentscope.core.message.MsgRole;
import io.agentscope.core.message.TextBlock;
import io.agentscope.core.message.ToolResultBlock;
import io.agentscope.core.message.ToolResultState;
import io.agentscope.core.message.ToolUseBlock;
import io.agentscope.core.middleware.ActingInput;
import io.agentscope.core.middleware.ReasoningInput;
import io.agentscope.core.model.ChatResponse;
import io.agentscope.core.model.GenerateOptions;
import io.agentscope.core.model.Model;
import io.agentscope.core.model.ToolSchema;
import io.agentscope.core.state.AgentState;
import io.agentscope.core.tool.ToolCallParam;
import io.agentscope.core.tool.Toolkit;
import io.agentscope.extensions.model.openai.OpenAIChatModel;
import io.agentscope.harness.agent.HarnessAgent;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.mockito.ArgumentCaptor;
import org.springframework.test.util.ReflectionTestUtils;
import reactor.core.publisher.Flux;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.atomic.AtomicReference;
import java.util.function.Function;
import java.util.stream.Collectors;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.argThat;
import static org.mockito.ArgumentMatchers.contains;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class WorkflowGuardAndGateTest {
    private static final String CORRECTION = "<workflow-gate-correction>";
    private final ObjectMapper mapper = new ObjectMapper();
    private final RuntimeStateCodec codec = new RuntimeStateCodec(mapper);
    private final RuntimeJournalService journal = mock(RuntimeJournalService.class);
    private final AgentState state = AgentState.builder().userId("platform").sessionId("session").build();
    private final WorkflowGateMiddleware gate = new WorkflowGateMiddleware();
    private final WorkflowSpec spec = new WorkflowManifestValidator().parse("""
            ---
            workflow:
              version: 1
              initial: first
              stages:
                first:
                  next: [last]
                  exit_requires: {tools: [lookup], stage_output: true}
                last:
                  terminal: true
                  exit_requires: {tools: [save], stage_output: true}
            ---
            """);
    private final WorkflowGuard guard = new WorkflowGuard(spec, null);
    private final RuntimeContext context = RuntimeContext.builder().sessionId("session").userId("platform")
            .agentState(state).put(RuntimeExecutionContext.class, new RuntimeExecutionContext(
                    "session", "run", guard, codec, journal, mapper, codec.emptyEnvelope())).build();

    private ToolUseBlock call(String id, String name, Map<String, Object> args) {
        return ToolUseBlock.builder().id(id).name(name).input(args)
                .content(mapper.valueToTree(args).toString()).build();
    }

    private ToolUseBlock update(String id, String stage) {
        return call(id, "UpdateStage", Map.of("stage_code", stage, "stage_name", stage));
    }

    private ToolUseBlock publish(String id, String stage) {
        return call(id, "PublishStageResult", Map.of("stage_code", stage, "stage_name", stage,
                "summary", "summary", "content_markdown", "body"));
    }

    private ToolUseBlock load(String id, String skill) {
        return call(id, LoadPinnedSkillTool.TOOL_NAME, Map.of("skillId", skill, "path", "references/guide.md"));
    }

    private ToolResultBlock invoke(ToolUseBlock call) {
        var param = ToolCallParam.builder().runtimeContext(context).toolUseBlock(call).input(call.getInput()).build();
        return "UpdateStage".equals(call.getName()) ? new UpdateStageTool().callAsync(param).block()
                : new PublishStageResultTool().callAsync(param).block();
    }

    private JsonNode json(ToolResultBlock result) throws Exception {
        return mapper.readTree(((TextBlock) result.getOutput().get(0)).getText());
    }

    private void success(ToolUseBlock call) {
        state.contextMutable().add(Msg.builder().role(MsgRole.ASSISTANT).name("fixture").content(call).build());
        var result = ToolResultBlock.text("ok").withIdAndName(call.getId(), call.getName())
                .withState(ToolResultState.SUCCESS);
        state.contextMutable().add(Msg.builder().role(MsgRole.TOOL).name("fixture").content(result).build());
    }

    @Test
    void initializesNewAndOldCheckpointsAndPreservesEvidenceOnIdempotentEntry() throws Exception {
        var initial = WorkflowState.initial("first");
        assertEquals("first", initial.getCurrentStage());
        assertEquals(List.of("first"), initial.getVisitedStages());
        assertEquals(0, initial.getStageStartedAtContextIndex());
        assertEquals(List.of("first"), guard.state().getVisitedStages());
        var legacy = mapper.readValue("{}", WorkflowState.class);
        assertNull(legacy.getPendingGateRejection());
        success(call("lookup", "mcp__source__lookup", Map.of()));
        var restored = new WorkflowGuard(spec, legacy);
        assertEquals("first", legacy.getCurrentStage());
        assertEquals(List.of("first"), legacy.getVisitedStages());
        assertEquals(true, restored.transition("first", state).get("already_in_stage"));
        assertEquals(0, legacy.getStageStartedAtContextIndex());
        assertEquals(List.of(), restored.unmetCurrentRequirements(state).get("tools"));

        // 新会话不调用 UpdateStage(first)，直接完成工作、发布并推进。
        assertEquals(ToolResultState.SUCCESS, invoke(publish("p", "first")).getState());
        assertTrue(guard.previewTransition("last", state, false).accepted());
        assertEquals(ToolResultState.SUCCESS, invoke(update("u", "last")).getState());
        assertEquals(List.of("first", "last"), guard.state().getVisitedStages());
        int boundary = guard.state().getStageStartedAtContextIndex();
        success(call("save", "save", Map.of()));
        assertTrue(json(invoke(update("again", "last"))).path("already_in_stage").asBoolean());
        assertEquals(boundary, guard.state().getStageStartedAtContextIndex());
        assertThrows(IllegalArgumentException.class, () -> new WorkflowGuard(spec, WorkflowState.initial("wrong")));
    }

    @Test
    void insertsInitialStageAlongsideWorkflowJson() {
        var sessions = mock(JngAgentSessionMapper.class);
        var repository = new SessionCommandRepository(sessions, null, mock(JngAgentMessageMapper.class),
                null, null, mock(JngAgentRunMapper.class), new JsonColumnMapper(mapper));
        repository.insertSession("agent", "model", "go", "test", spec, WorkflowState.initial(spec.initial()),
                Map.of(), codec.emptyEnvelope(), null, null);
        verify(sessions).insert(argThat((JngAgentSessionEntity entity) -> "first".equals(entity.getCurrentStage())
                && entity.getWorkflowStateJson().contains("first")));
    }

    @Test
    void failedPublicationCannotUnlockStage() {
        success(call("lookup", "lookup", Map.of()));
        guard.transition("last", state);
        var lock = guard.pendingGateRejection();
        doThrow(new IllegalStateException()).when(journal).persistStageResult(
                any(), any(), any(), any(), any(), any(), any(), any(), any(), any(), any());
        assertThrows(IllegalStateException.class, () -> invoke(publish("failed", "first")));
        assertEquals(lock, guard.pendingGateRejection());
        assertTrue(guard.state().getCompletedStageOutputs().isEmpty());
        assertFalse(guard.previewTransition("last", state, false).accepted());
    }

    @Test
    void previewsWithoutMutationAndAuditsBothBusinessErrors() throws Exception {
        var preview = guard.previewTransition("last", state, true);
        assertFalse(preview.accepted());
        assertFalse(preview.missingStageOutput());
        assertTrue(guard.state().getViolations().isEmpty());
        assertNull(guard.pendingGateRejection());
        var update = invoke(update("u", "last"));
        assertEquals(ToolResultState.ERROR, update.getState());
        assertFalse(json(update).path("accepted").asBoolean());
        assertTrue(guard.pendingGateRejection().missingStageOutput());
        assertEquals(List.of("lookup"), guard.pendingGateRejection().missingTools());
        verifyAudit("UpdateStage", "unmet_exit_requirements", "last");
        var mismatch = invoke(publish("bad", "final_report"));
        assertEquals(ToolResultState.ERROR, mismatch.getState());
        assertEquals("stage_output_mismatch", json(mismatch).at("/error/code").asText());
        assertEquals("final_report", json(mismatch).at("/error/requested_stage").asText());
        assertTrue(guard.state().getCompletedStageOutputs().isEmpty());
        verifyAudit("PublishStageResult", "stage_output_mismatch", "final_report");
        doThrow(new IllegalStateException()).when(journal).persistEvents(any(), any(), any());
        assertEquals(ToolResultState.ERROR, invoke(update("u2", "last")).getState());
        var saved = mapper.readValue(mapper.writeValueAsString(guard.state()), WorkflowState.class);
        assertEquals(guard.pendingGateRejection(), saved.getPendingGateRejection());
        assertEquals(2, saved.getPendingGateRejection().consecutiveRejections());
        guard.transition("first", state);
        assertNull(guard.pendingGateRejection());
    }

    private void verifyAudit(String name, String code, String target) {
        verifyAudit(name, code, "first", target);
    }

    private void verifyAudit(String name, String code, String current, String target) {
        verify(journal).persistEvents(eq("session"), eq("run"), argThat(events -> events.stream().anyMatch(event -> {
            var data = event.payload();
            return event.type().equals("WORKFLOW_GATE_REJECTED") && name.equals(data.get("tool_name"))
                    && code.equals(data.get("code")) && target.equals(data.get("requested_stage"))
                    && current.equals(data.get("current_stage")) && data.keySet().containsAll(List.of(
                            "missing_tools", "missing_interactions", "missing_stage_output",
                            "allowed_next", "action_required"));
        })));
    }

    private List<ToolUseBlock> allowed(ToolUseBlock... calls) {
        var agent = mock(Agent.class);
        when(agent.getName()).thenReturn("fixture");
        List<ToolUseBlock> forwarded = new ArrayList<>();
        gate.onActing(agent, context, new ActingInput(List.of(calls)), input -> {
            forwarded.addAll(input.toolCalls());
            return Flux.empty();
        }).blockLast();
        return forwarded;
    }

    @Test
    void blocksAfterMismatchedPublicationButStillAllowsReads() throws Exception {
        var mismatch = publish("bad", "last");
        var read = call("read", "read_file", Map.of());
        assertEquals(List.of(mismatch, read), allowed(mismatch, update("u", "last"), read, load("l", "new")));
        var results = state.getContext().stream().flatMap(msg -> msg.getContentBlocks(ToolResultBlock.class).stream())
                .toList();
        assertEquals(2, results.size());
        for (var result : results) {
            assertEquals(ToolResultState.DENIED, result.getState());
            assertEquals("stage_output_mismatch", json(result).path("code").asText());
        }
    }

    @Test
    void laterTransitionsInSameBatchUseProjectedStageAndDoNotMutateTheCheckpoint() {
        success(call("lookup", "lookup", Map.of()));
        var publication = publish("p", "first");
        var first = update("next", "last");
        var illegal = update("back", "first");
        assertEquals(List.of(publication, first, illegal),
                allowed(publication, first, illegal, load("blocked", "other")));
        assertEquals("first", guard.state().getCurrentStage());
        assertTrue(guard.state().getCompletedStageOutputs().isEmpty());
        assertNull(guard.pendingGateRejection());
        assertTrue(guard.state().getViolations().isEmpty());
    }

    @Test
    void missingInteractionAllowsHumanRequestAndIsRecheckedAtTerminal() {
        var reviewSpec = new WorkflowManifestValidator().parse("""
                ---
                workflow:
                  version: 1
                  initial: review
                  stages:
                    review:
                      next: [end]
                      exit_requires: {human_interactions: [confirm]}
                    end:
                      terminal: true
                      exit_requires: {human_interactions: [approve]}
                ---
                """);
        var review = new WorkflowGuard(reviewSpec, null);
        context.put(RuntimeExecutionContext.class, new RuntimeExecutionContext(
                "session", "run", review, codec, null, mapper, codec.emptyEnvelope()));
        review.transition("end", state);
        var human = call("request", "RequestHumanInput", Map.of());
        assertEquals(List.of(human), allowed(human, update("u", "end"), call("after", "execute", Map.of())));
        review.recordHumanInteraction("confirm");
        var retry = update("retry", "end");
        assertEquals(List.of(retry), allowed(retry));
        assertNull(review.pendingGateRejection());
        review.transition("end", state);
        assertEquals(List.of("approve"), review.completionError(state).get("missing_interactions"));
        assertFalse(review.canFinish(state));
        review.recordHumanInteraction("approve");
        assertTrue(review.canFinish(state));
    }

    @Test
    void missingToolAllowsPreparationAndSameSkillReferencesThenUnlocks() {
        success(load("old", "active"));
        guard.recordStageOutput("first");
        guard.transition("last", state);
        var reference = load("ref", "active");
        var prepare = call("prepare", "write_file", Map.of());
        var lookup = call("lookup", "mcp__source__lookup", Map.of());
        assertEquals(List.of(reference, prepare), allowed(load("new", "next"), reference,
                prepare, publish("bad", "last")));
        assertEquals("lookup__page", WorkflowGuard.shortToolName("mcp__source__lookup__page"));
        assertEquals(List.of(lookup), allowed(lookup, update("u", "last"), call("after", "execute", Map.of())));
        success(lookup);
        var next = update("retry", "last");
        assertEquals(List.of(next), allowed(next));
        assertNull(guard.pendingGateRejection());
    }

    @Test
    void invalidTargetUsesLiveRequirementsAndOnlyAllowsLegalRecovery() {
        guard.transition("unknown", state);
        var lookup = call("lookup", "lookup", Map.of());
        assertEquals(List.of(lookup), allowed(lookup, call("other", "save", Map.of())));
        success(lookup);
        var publish = publish("p", "first");
        assertEquals(List.of(publish), allowed(load("blocked", "other"), publish));
        invoke(publish);
        var next = update("next", "last");
        assertEquals(List.of(next), allowed(call("x", "execute", Map.of()), next));
        invoke(next);
        assertNull(guard.pendingGateRejection());
    }

    @Test
    void completedNonterminalStageCannotLoadFirstSkillUntilLegalTransition() throws Exception {
        success(call("lookup", "lookup", Map.of()));
        assertEquals(ToolResultState.SUCCESS, invoke(publish("output", "first")).getState());
        assertTrue(guard.previewTransition("last", state, false).accepted());
        assertEquals(ToolResultState.ERROR, invoke(update("invalid", "unknown")).getState());
        assertEquals("unknown_stage", guard.pendingGateRejection().code());

        var next = update("advance", "last");
        assertEquals(List.of(next), allowed(load("early", "next"), next));
        assertDenied("early", "unknown_stage");
        assertEquals(ToolResultState.SUCCESS, invoke(next).getState());
        assertEquals("last", guard.state().getCurrentStage());
        assertNull(guard.pendingGateRejection());
        var after = load("after", "next");
        assertEquals(List.of(after), allowed(after));
    }

    @ParameterizedTest
    @CsvSource({"unknown, unknown_stage", "first, invalid_transition"})
    void terminalRejectionOnlyBlocksTheRestOfItsBatch(String target, String code) throws Exception {
        success(call("lookup", "lookup", Map.of()));
        guard.recordStageOutput("first");
        guard.transition("last", state);
        assertTrue(guard.isAtTerminalStage());
        var invalid = update("invalid", target);
        var read = call("read", "read_file", Map.of());
        assertEquals(List.of(invalid, read), allowed(invalid, call("early", "query", Map.of()), read));
        assertDenied("early", code);
        var refusal = invoke(invalid);
        assertEquals(ToolResultState.ERROR, refusal.getState());
        assertFalse(json(refusal).path("accepted").asBoolean());
        assertEquals(code, json(refusal).at("/error/code").asText());
        assertEquals(1, guard.state().getViolations().size());
        assertEquals(code, guard.state().getViolations().get(0).get("code"));
        verifyAudit("UpdateStage", code, "last", target);
        verifyAudit("query", code, "last", target);
        assertNull(guard.pendingGateRejection());

        var system = Msg.builder().role(MsgRole.SYSTEM).name("system").textContent("rules").build();
        var projected = reasoning(new ReasoningInput(List.of(system), List.of(), null));
        assertFalse(projected.messages().get(0).getTextContent().contains(CORRECTION));
        var query = call("retry", "query", Map.of());
        var save = call("save", "save", Map.of());
        var output = publish("output", "last");
        assertEquals(List.of(query, save, output), allowed(query, save, output));
        success(query);
        success(save);
        assertFalse(guard.canFinish(state));
        assertEquals(ToolResultState.SUCCESS, invoke(output).getState());
        assertTrue(guard.canFinish(state));
    }

    private void assertDenied(String id, String code) throws Exception {
        var receipt = state.getContext().stream().flatMap(msg -> msg.getContentBlocks(ToolResultBlock.class).stream())
                .filter(result -> id.equals(result.getId())).findFirst().orElseThrow();
        assertEquals(ToolResultState.DENIED, receipt.getState());
        assertEquals(code, json(receipt).path("code").asText());
    }

    @Test
    void refreshClearsLegacyTerminalLockEvenWhileExitRequirementsAreMissing() throws Exception {
        var checkpoint = WorkflowState.initial("last");
        checkpoint.setPendingGateRejection(new WorkflowState.PendingGateRejection(
                "unknown_stage", "Unknown stage", "last", "unknown", List.of("save"), List.of(), true, 1));
        var restored = new WorkflowGuard(spec, mapper.readValue(mapper.writeValueAsBytes(checkpoint),
                WorkflowState.class));
        assertEquals(checkpoint.getPendingGateRejection(), restored.pendingGateRejection());
        restored.refreshGateRejection(state);
        assertNull(restored.pendingGateRejection());
        assertFalse(restored.canFinish(state));
    }

    @Test
    void correctionIsTransientEvenWithoutOriginalSystemMessage() {
        success(call("lookup", "lookup", Map.of()));
        guard.transition("last", state);
        var input = new ReasoningInput(state.getContext(), List.of(), null);
        String before = state.toJson();
        var projected = reasoning(input);
        assertEquals(MsgRole.SYSTEM, projected.messages().get(0).getRole());
        assertTrue(projected.messages().get(0).getTextContent().contains(CORRECTION));
        assertEquals(before, state.toJson());
        invoke(publish("p", "first"));
        assertNull(guard.pendingGateRejection());
        assertSame(input, reasoning(input));
    }

    private ReasoningInput reasoning(ReasoningInput input) {
        var result = new AtomicReference<ReasoningInput>();
        gate.onReasoning(null, context, input, projected -> {
            result.set(projected);
            return Flux.empty();
        }).blockLast();
        return result.get();
    }

    @Test
    void harnessPreservesMixedAndFullyDeniedBatchesAndUnlocksAfterPublication() throws Exception {
        success(call("lookup", "lookup", Map.of()));
        List<List<Msg>> requests = new ArrayList<>();
        List<List<ContentBlock>> answers = List.of(
                List.of(update("reject", "last"), load("early", "next"), call("clock", "get_current_time", Map.of())),
                List.of(load("again", "next"), call("business", "save", Map.of()), update("spin", "last")),
                List.of(publish("publish", "first"), update("advance", "last")),
                List.of(TextBlock.builder().text("done").build()));
        Model model = new Model() {
            @Override
            public String getModelName() {
                return "script";
            }

            @Override
            public Flux<ChatResponse> stream(List<Msg> messages, List<ToolSchema> tools, GenerateOptions options) {
                int index = requests.size();
                requests.add(List.copyOf(messages));
                return Flux.just(ChatResponse.builder().id("answer-" + index).content(answers.get(index)).build());
            }
        };
        var toolkit = new Toolkit();
        toolkit.registerAgentTool(new UpdateStageTool());
        toolkit.registerAgentTool(new PublishStageResultTool());
        toolkit.registerAgentTool(new GetCurrentTimeTool());
        toolkit.registerAgentTool(new LoadPinnedSkillTool(mock(SessionPinnedSkillRepository.class)));
        List<AgentEvent> events;
        AgentState saved;
        try (var agent = HarnessAgent.builder().name("fixture").agentId("fixture").sysPrompt("workflow-rules")
                .model(model).toolkit(toolkit).stateStore(AgentScopeRuntime.workflowStore(state))
                .enablePendingToolRecovery(false).disableDynamicSkills().disableDefaultWorkspaceSkills()
                .disableMemoryTools().disableMemoryHooks().disableTranscript().disableSessionPersistence()
                .disableWorkspaceContext().disableAtPathExpansion().disableToolsConfig().disableFilesystemTools()
                .disableShellTool().disableSubagents().disableDynamicSubagents().disableCompaction()
                .disableToolResultEviction().middleware(gate).middleware(new StageContextMiddleware(500))
                .middleware(new StageBudgetMiddleware(null)).build()) {
            events = agent.streamEvents(List.of(Msg.builder().role(MsgRole.USER).name("user").textContent("go")
                    .build()), context).collectList().block();
            saved = agent.getDelegate().getAgentState(context);
        }
        assertEquals(4, requests.size());
        assertFalse(saved.toJson().contains(CORRECTION));
        for (int i = 0; i < requests.size(); i++) {
            var system = requests.get(i).stream().filter(msg -> msg.getRole() == MsgRole.SYSTEM)
                    .findFirst().orElseThrow().getTextContent();
            assertTrue(system.contains("workflow-rules"));
            assertEquals(i == 1 || i == 2, system.contains(CORRECTION));
        }
        // 重复的调用 ID 会使 toMap 直接报错，缺回执则校验失败。
        var results = saved.getContext().stream().flatMap(msg -> msg.getContentBlocks(ToolResultBlock.class).stream())
                .collect(Collectors.toMap(ToolResultBlock::getId, Function.identity()));
        assertEquals(9, results.size());
        assertEquals(ToolResultState.ERROR, results.get("reject").getState());
        assertEquals(ToolResultState.SUCCESS, results.get("clock").getState());
        assertEquals(ToolResultState.SUCCESS, results.get("publish").getState());
        assertEquals(ToolResultState.SUCCESS, results.get("advance").getState());
        assertEquals("last", guard.state().getCurrentStage());
        assertNull(guard.pendingGateRejection());
        assertEquals(1, guard.state().getViolations().size());
        for (String id : List.of("early", "again", "business", "spin")) {
            assertEquals(ToolResultState.DENIED, results.get(id).getState());
            assertTrue(json(results.get(id)).path("blocked_by_workflow_gate").asBoolean());
            assertEquals(1, events.stream().filter(e -> e instanceof ToolResultStartEvent start
                    && id.equals(start.getToolCallId())).count());
            assertEquals(1, events.stream().filter(e -> e instanceof ToolResultTextDeltaEvent delta
                    && id.equals(delta.getToolCallId()) && delta.getDelta().contains("action_required")).count());
            assertEquals(1, events.stream().filter(e -> e instanceof ToolResultEndEvent end
                    && id.equals(end.getToolCallId()) && end.getState() == ToolResultState.DENIED).count());
        }
        verifyAudit("save", "unmet_exit_requirements", "last");
    }

    @Test
    void terminalNeedsCurrentStageEvidenceAndAllowsAliasOnlyHere() throws Exception {
        success(call("early", "save", Map.of()));
        success(call("lookup", "lookup", Map.of()));
        guard.recordStageOutput("first");
        assertEquals("premature_completion", guard.completionError(state).get("code"));
        guard.transition("last", state);
        assertTrue(guard.isAtTerminalStage());
        assertFalse(guard.canFinish(state));
        var error = guard.completionError(state);
        assertEquals("terminal_stage_requirements_unmet", error.get("code"));
        assertEquals(List.of("save"), error.get("missing_tools"));
        assertEquals(true, error.get("missing_stage_output"));
        var alias = invoke(publish("final", "final_report"));
        assertEquals(ToolResultState.SUCCESS, alias.getState());
        assertEquals("last", json(alias).path("stage_code").asText());
        assertFalse(guard.canFinish(state));
        success(call("save", "mcp__store__save", Map.of()));
        assertTrue(guard.canFinish(state));
        assertTrue(guard.completionError(state).isEmpty());
    }

    @Test
    void runtimeContinuesIncompleteTerminalAndRetryChecksRestoredState() {
        var configuration = mock(RuntimeConfigurationRepository.class);
        var properties = mock(PlatformProperties.class);
        when(properties.isModelConfigured()).thenReturn(true);
        var definition = new AgentDefinition("fixture", "fixture", "rules", "model", 0.0, 10,
                List.of(new SkillPackage("s", "v", 1, "flow", "flow", "orchestrator", "flow", "", List.of())),
                List.of());
        var binding = mapper.createObjectNode();
        when(configuration.findPinnedAgent("fixture", binding)).thenReturn(definition);
        var coordinator = mock(SessionExecutionCoordinator.class);
        var runtime = new AgentScopeRuntime(properties, mock(SandboxProperties.class), configuration,
                mock(SkillPackageMaterializer.class), mock(SessionPinnedSkillRepository.class),
                mock(McpClientFactory.class), codec, journal, null, mapper,
                new com.hzbank.risk.newsagent.runtime.async.AsyncServiceJobRegistry(
                        java.util.List.of(), java.util.List.of()));
        ReflectionTestUtils.setField(runtime, "executionCoordinator", coordinator);
        var checkpoint = new RuntimeCheckpoint("session", "run", "fixture", null, null, "go",
                codec.emptyEnvelope(), mapper.valueToTree(spec), mapper.valueToTree(WorkflowState.initial("last")),
                binding, null);
        var model = mock(OpenAIChatModel.class);
        when(model.getModelName()).thenReturn("model");
        List<List<Msg>> requests = new ArrayList<>();
        when(model.stream(any(), any(), any())).thenAnswer(invocation -> {
            requests.add(List.copyOf(invocation.<List<Msg>>getArgument(0)));
            return Flux.just(ChatResponse.builder().id("answer-" + requests.size())
                    .content(List.of(TextBlock.builder().text("premature").build())).build());
        });
        RuntimeModels.RuntimeResult result;
        try (var factory = mockStatic(OpenAIModelFactory.class)) {
            factory.when(() -> OpenAIModelFactory.create(properties, "model", 0.0, true, "session")).thenReturn(model);
            result = runtime.registeringExecute(checkpoint, agent -> {});
        }
        assertEquals(RecordStatus.FAILED, result.status());
        assertEquals(3, requests.size());
        assertTrue(requests.get(1).stream().anyMatch(m -> m.getTextContent().contains("Already at the terminal")));
        assertEquals(2, result.events().stream().filter(e -> e.type().equals("WORKFLOW_GUARD_CONTINUATION")
                && e.payload().get("error").toString().contains("terminal_stage_requirements_unmet")).count());
        assertTrue(result.errorMessage().contains("terminal_stage_requirements_unmet"));

        var commands = mock(SessionCommandRepository.class);
        var queries = mock(SessionQueryRepository.class);
        var view = mock(AgentSessionView.class);
        when(queries.findById("session")).thenReturn(Optional.of(view));
        var service = new RuntimeCommandService(null, configuration, commands, queries, null, journal,
                null, codec, coordinator, runtime, null, mapper, null, mock(ChatRepository.class), null, null);
        var failed = new LockedSession("session", "fixture", RecordStatus.FAILED, "last", "go",
                result.stateJson(), checkpoint.workflowSpec(), result.workflowStateJson(), binding, null);
        when(commands.lockSession("session")).thenReturn(Optional.of(failed));
        assertSame(view, service.retrySession("session"));
        verify(commands).startRecoveryRun(eq(failed), eq("model"), contains("unmet_requirements"));
        success(call("saved", "save", Map.of()));
        var completed = WorkflowState.initial("last");
        completed.setCompletedStageOutputs(List.of("last"));
        var finished = new LockedSession("session", "fixture", RecordStatus.FAILED, "last", "go",
                codec.encode(state), checkpoint.workflowSpec(), mapper.valueToTree(completed), binding, null);
        when(commands.lockSession("session")).thenReturn(Optional.of(finished));
        assertThrows(ApiRequestException.class, () -> service.retrySession("session"));
    }

    @Test
    void updateStageCheckpointClosesReceiptWithoutMutatingLiveState() {
        var guard = new WorkflowGuard(new WorkflowManifestValidator().parse("""
                ---
                workflow:
                  initial: first
                  stages:
                    first:
                      next: [last]
                    last:
                      terminal: true
                ---
                """), null);
        var execution = new RuntimeExecutionContext("session", "run", guard, codec, journal, mapper,
                codec.emptyEnvelope());
        var call = call("upd-1", "UpdateStage", Map.of("stage_code", "last", "stage_name", "last"));
        state.contextMutable().add(Msg.builder().name("fixture").role(MsgRole.ASSISTANT).content(call).build());
        int liveSizeBefore = state.getContext().size();
        var runtimeContext = RuntimeContext.builder().userId("platform").sessionId("session")
                .agentState(state).put(RuntimeExecutionContext.class, execution).build();

        var result = new UpdateStageTool().callAsync(ToolCallParam.builder()
                .runtimeContext(runtimeContext).toolUseBlock(call).input(call.getInput()).build()).block();
        assertEquals(ToolResultState.SUCCESS, result.getState());
        assertEquals(liveSizeBefore, state.getContext().size());

        var encodedState = ArgumentCaptor.forClass(JsonNode.class);
        verify(journal).persistStageUpdate(eq("session"), eq("run"), eq("last"), encodedState.capture(), any());
        AgentState saved = codec.decode(encodedState.getValue(), "session");
        var receipts = saved.getContext().stream()
                .flatMap(msg -> msg.getContentBlocks(ToolResultBlock.class).stream())
                .toList();
        assertEquals(1, receipts.size());
        assertEquals("upd-1", receipts.get(0).getId());
        assertEquals(ToolResultState.SUCCESS, receipts.get(0).getState());
    }

    @Test
    void recoveryClosesPendingCallsAndPreservesHandoffForHarnessAndSupervisorConversationId() throws Exception {
        var workflowSpec = new WorkflowManifestValidator().parse("""
                ---
                workflow:
                  initial: first
                  stages:
                    first:
                      next: [last]
                      exit_requires: {stage_output: true}
                    last:
                      terminal: true
                ---
                """);
        var guard = new WorkflowGuard(workflowSpec, null);
        var firstPub = call("pub-1", "PublishStageResult", Map.of(
                "stage_code", "first", "stage_name", "first", "summary", "摘要", "content_markdown", "正文"));
        var dangling = call("tool-dangling", "bd_search", Map.of("query", "恒大"));
        state.contextMutable().add(Msg.builder().name("user").role(MsgRole.USER).textContent("go").build());
        state.contextMutable().add(Msg.builder().name("fixture").role(MsgRole.ASSISTANT)
                .content(List.of(firstPub, dangling)).build());
        state.contextMutable().add(Msg.builder().name("fixture").role(MsgRole.TOOL)
                .content(ToolResultBlock.text(
                                "{\"accepted\":true,\"stage_code\":\"first\",\"stage_result_id\":\"sr-1\"}")
                        .withIdAndName("pub-1", "PublishStageResult").withState(ToolResultState.SUCCESS)).build());
        var update = call("upd-pending", "UpdateStage", Map.of("stage_code", "last", "stage_name", "last"));
        state.contextMutable().add(Msg.builder().name("fixture").role(MsgRole.ASSISTANT).content(update).build());
        guard.recordStageOutput("first");
        guard.transition("last", state);

        AgentScopeRuntime.closePendingToolCallsForRecovery(state, guard, mapper);
        // 早期插入 1 条合成 ERROR 回执后，stageStartedAtContextIndex 必须同步右移 1。
        assertEquals(5, guard.state().getStageStartedAtContextIndex());
        var allResults = state.getContext().stream()
                .flatMap(msg -> msg.getContentBlocks(ToolResultBlock.class).stream())
                .collect(Collectors.toMap(ToolResultBlock::getId, Function.identity()));
        assertEquals(ToolResultState.ERROR, allResults.get("tool-dangling").getState());
        assertEquals(ToolResultState.SUCCESS, allResults.get("upd-pending").getState());
        assertTrue(((TextBlock) allResults.get("upd-pending").getOutput().get(0)).getText().contains("last"));

        var seenMessages = new AtomicReference<List<Msg>>();
        Model model = new Model() {
            @Override
            public String getModelName() {
                return "scripted";
            }

            @Override
            public Flux<ChatResponse> stream(List<Msg> messages, List<ToolSchema> tools, GenerateOptions options) {
                seenMessages.set(messages);
                return Flux.just(ChatResponse.builder().id("end")
                        .content(List.of(TextBlock.builder().text("done").build())).build());
            }
        };
        var runtimeContext = RuntimeContext.builder().userId("platform").sessionId("session").agentState(state)
                .put(RuntimeExecutionContext.class, new RuntimeExecutionContext(
                        "session", "run", guard, codec, journal, mapper, codec.emptyEnvelope())).build();
        try (var agent = HarnessAgent.builder().name("fixture").agentId("fixture").sysPrompt("sys")
                .model(model).toolkit(new Toolkit()).maxIters(3)
                .stateStore(AgentScopeRuntime.workflowStore(state))
                .enablePendingToolRecovery(false).disableDynamicSkills().disableDefaultWorkspaceSkills()
                .disableMemoryTools().disableMemoryHooks().disableTranscript().disableSessionPersistence()
                .disableWorkspaceContext().disableAtPathExpansion().disableToolsConfig().disableFilesystemTools()
                .disableShellTool().disableSubagents().disableDynamicSubagents().disableCompaction()
                .disableToolResultEviction().middleware(new StageContextMiddleware(2000)).build()) {
            agent.streamEvents(List.of(Msg.builder().role(MsgRole.USER).name("user").textContent("continue").build()),
                    runtimeContext).blockLast();
        }
        String joined = seenMessages.get().stream()
                .flatMap(msg -> msg.getContentBlocks(ToolResultBlock.class).stream())
                .map(block -> ((TextBlock) block.getOutput().get(0)).getText())
                .collect(Collectors.joining("\n"));
        assertTrue(joined.contains("previous_stage_results"));
        assertTrue(joined.contains("sr-1"));

        // Supervisor 任务的 conversation_id 存在 jng_agent_session 表，retrySession 必须优先使用。
        var configuration = mock(RuntimeConfigurationRepository.class);
        var binding = mapper.createObjectNode();
        when(configuration.findPinnedAgent("fixture", binding)).thenReturn(
                new AgentDefinition("fixture", "fixture", "sys", "model", 0.0, 5, List.of(), List.of()));
        var commands = mock(SessionCommandRepository.class);
        var queries = mock(SessionQueryRepository.class);
        var chatRepository = mock(ChatRepository.class);
        var view = mock(AgentSessionView.class);
        when(queries.findById("session")).thenReturn(Optional.of(view));
        when(chatRepository.findConversationIdBySessionId("session")).thenReturn(null);
        var failed = new LockedSession("session", "fixture", RecordStatus.FAILED, "first", "go",
                codec.encode(state), mapper.valueToTree(workflowSpec),
                mapper.valueToTree(WorkflowState.initial("first")), binding, "local-dev", "conv-from-session");
        when(commands.lockSession("session")).thenReturn(Optional.of(failed));
        when(commands.startRecoveryRun(eq(failed), eq("model"), any())).thenReturn("run-2");
        when(commands.checkpoint(eq(failed), eq("run-2"), any(), eq("conv-from-session"), any()))
                .thenReturn(new RuntimeCheckpoint("session", "run-2", "fixture", "conv-from-session",
                        "local-dev", "go", codec.encode(state), mapper.valueToTree(workflowSpec),
                        mapper.valueToTree(WorkflowState.initial("first")), binding, null));
        var service = new RuntimeCommandService(null, configuration, commands, queries, null, journal,
                null, codec, mock(SessionExecutionCoordinator.class), null, null, mapper, null,
                chatRepository, null, null);
        assertSame(view, service.retrySession("session"));
        verify(commands).checkpoint(eq(failed), eq("run-2"), any(), eq("conv-from-session"), any());
    }
}
