package com.hzbank.risk.newsagent.runtime;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.hzbank.risk.newsagent.service.platform.RuntimeJournalService;
import com.hzbank.risk.newsagent.workflow.platform.WorkflowGuard;
import com.hzbank.risk.newsagent.workflow.platform.WorkflowManifestValidator;
import com.hzbank.risk.newsagent.workflow.platform.WorkflowState;
import io.agentscope.core.agent.RuntimeContext;
import io.agentscope.core.event.ModelCallEndEvent;
import io.agentscope.core.message.ContentBlock;
import io.agentscope.core.message.Msg;
import io.agentscope.core.message.MsgRole;
import io.agentscope.core.message.TextBlock;
import io.agentscope.core.message.ToolResultBlock;
import io.agentscope.core.message.ToolResultState;
import io.agentscope.core.message.ToolUseBlock;
import io.agentscope.core.middleware.ReasoningInput;
import io.agentscope.core.model.ChatResponse;
import io.agentscope.core.model.ChatUsage;
import io.agentscope.core.model.GenerateOptions;
import io.agentscope.core.model.Model;
import io.agentscope.core.model.ToolSchema;
import io.agentscope.core.state.AgentState;
import io.agentscope.core.tool.ToolCallParam;
import io.agentscope.core.tool.Toolkit;
import io.agentscope.harness.agent.HarnessAgent;
import org.junit.jupiter.api.Test;
import reactor.core.publisher.Flux;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.atomic.AtomicReference;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.argThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;

class StageContextMiddlewareTest {
    private final ObjectMapper mapper = new ObjectMapper();
    private final RuntimeStateCodec codec = new RuntimeStateCodec(mapper);
    private final WorkflowManifestValidator.WorkflowSpec spec = new WorkflowManifestValidator().parse("""
            ---
            workflow:
              version: 1
              initial: first
              stages:
                first:
                  next: [second]
                  exit_requires: {stage_output: true}
                second:
                  next: [last]
                  exit_requires: {stage_output: true}
                last:
                  terminal: true
            ---
            """);
    private final AgentState state = AgentState.builder().userId("platform").sessionId("session").build();
    private final WorkflowGuard guard = new WorkflowGuard(spec, new WorkflowState());
    private final RuntimeContext context = runtime(state, guard);
    private final StageContextMiddleware middleware = new StageContextMiddleware(600);

    private RuntimeContext runtime(AgentState agentState, WorkflowGuard workflow) {
        return RuntimeContext.builder().sessionId("session").userId("platform").agentState(agentState)
                .put(RuntimeExecutionContext.class, new RuntimeExecutionContext("session", "run", workflow,
                        codec, mock(RuntimeJournalService.class), mapper, codec.emptyEnvelope())).build();
    }

    private ToolUseBlock call(String id, String name, Map<String, Object> args) {
        return ToolUseBlock.builder().name(name).id(id).input(args)
                .content(mapper.valueToTree(args).toString()).build();
    }

    private ToolUseBlock enter(String id, String stage) {
        return call(id, "UpdateStage", Map.of("stage_code", stage, "stage_name", stage));
    }

    private ToolUseBlock publish(String id, String stage) {
        return call(id, "PublishStageResult", Map.of("stage_code", stage, "stage_name", stage,
                "summary", stage + "-summary", "content_markdown", "long-report-" + stage + "X".repeat(9000),
                "data", Map.of("file_ref", stage + ".json", "verified", true, "list", List.of("Y".repeat(2000)))));
    }

    private Msg message(MsgRole role, String text) {
        return Msg.builder().role(role).name(role.name()).textContent(text).build();
    }

    private String json(List<Msg> messages) {
        return mapper.valueToTree(messages).toString();
    }

    private ReasoningInput project(RuntimeContext runtime, ReasoningInput original) {
        AtomicReference<ReasoningInput> received = new AtomicReference<>();
        middleware.onReasoning(null, runtime, original, input -> {
            received.set(input);
            return Flux.empty();
        }).blockLast();
        return received.get();
    }

    @Test
    void sdkKeepsFullHistoryButSendsOnlyConfirmedStagesAndCurrentBatch() throws Exception {
        List<List<Msg>> requests = new ArrayList<>();
        List<ContentBlock> answers = List.of(enter("1", "first"), enter("2", "second"),
                publish("3", "first"), enter("4", "second"), publish("5", "second"),
                enter("6", "last"), TextBlock.builder().text("done").build(),
                TextBlock.builder().text("resumed").build());
        Model model = scriptedModel(requests, answers);
        AgentState saved;
        try (HarnessAgent agent = agent(model, null)) {
            agent.streamEvents(List.of(message(MsgRole.USER, "original-request")), context).blockLast();
            saved = agent.getDelegate().getAgentState(context);
        }
        assertEquals(7, requests.size());
        assertEquals("last", guard.state().getCurrentStage());
        assertTrue(json(requests.get(2)).contains("unmet_exit_requirements"));
        assertTrue(json(requests.get(3)).contains("long-report-first"));
        String second = json(requests.get(4));
        assertTrue(second.contains("previous_stage_results"));
        assertTrue(second.contains("first-summary"));
        assertFalse(second.contains("long-report-first"));
        assertTrue(json(requests.get(5)).contains("long-report-second"));
        String last = json(requests.get(6));
        assertTrue(last.contains("workflow-rules"));
        assertTrue(last.contains("original-request"));
        assertTrue(last.contains("first.json"));
        assertTrue(last.contains("second-summary"));
        assertTrue(last.contains("data_truncated"));
        assertFalse(last.contains("long-report"));
        assertFalse(last.contains("unmet_exit_requirements"));
        assertTrue(saved.toJson().contains("long-report-first"));
        assertTrue(saved.toJson().contains("long-report-second"));
        assertFalse(saved.toJson().contains("previous_stage_results"));

        AgentState restored = codec.decode(codec.encode(saved), "session");
        WorkflowGuard restoredGuard = new WorkflowGuard(spec,
                mapper.treeToValue(mapper.valueToTree(guard.state()), WorkflowState.class));
        RuntimeContext resumed = runtime(restored, restoredGuard);
        var input = new ReasoningInput(restored.getContext(), List.of(), null);
        String projected = json(project(resumed, input).messages());
        assertTrue(projected.contains("first-summary"));
        assertFalse(projected.contains("long-report"));
        assertEquals(projected, json(project(resumed, input).messages()));
        var accepted = StagePublication.accepted(restored.getContext(), mapper);
        assertEquals(2, accepted.size());
        assertEquals(ToolResultState.SUCCESS, read(resumed, accepted.get(0).id(), 0).getState());
        assertEquals(ToolResultState.ERROR, read(resumed, "unknown", 0).getState());
        try (HarnessAgent replacement = agent(model, restored)) {
            replacement.streamEvents(List.of(message(MsgRole.USER, "follow-up")), resumed).blockLast();
            String prompt = json(requests.get(7));
            assertTrue(prompt.contains("first-summary"));
            assertTrue(prompt.contains("follow-up"));
            assertFalse(prompt.contains("long-report"));
            assertTrue(replacement.getDelegate().getAgentState(resumed).toJson().contains("long-report-first"));
        }
    }

    private ToolResultBlock read(RuntimeContext runtime, String id, int offset) {
        var args = Map.<String, Object>of("stage_result_id", id, "field", "content_markdown", "offset", offset);
        return new ReadStageResultTool().callAsync(ToolCallParam.builder().runtimeContext(runtime)
                .toolUseBlock(call("read", "ReadStageResult", args)).input(args).build()).block();
    }

    private Model scriptedModel(List<List<Msg>> requests, List<ContentBlock> answers) {
        return new Model() {
            @Override
            public String getModelName() {
                return "local-fixture";
            }

            @Override
            public Flux<ChatResponse> stream(List<Msg> messages, List<ToolSchema> tools, GenerateOptions options) {
                int index = requests.size();
                requests.add(List.copyOf(messages));
                return Flux.just(ChatResponse.builder().id("answer-" + index)
                        .content(List.of(answers.get(index))).build());
            }
        };
    }

    @Test
    void resumesPendingHumanToolInDifferentAgentWithoutLosingReviewOrStage() throws Exception {
        List<List<Msg>> requests = new ArrayList<>();
        var review = call("human", "RequestHumanInput", Map.of("schema_version", 1,
                "interaction_type", "customer_relation_confirmation", "title", "review",
                "instruction", "confirm", "data", Map.of()));
        Model model = scriptedModel(requests, List.of(enter("1", "first"), publish("2", "first"),
                enter("3", "second"), review, publish("5", "second"), enter("6", "last"),
                TextBlock.builder().text("reviewed").build()));
        AgentState checkpoint;
        try (HarnessAgent agent = agent(model, null)) {
            var events = agent.streamEvents(List.of(message(MsgRole.USER, "request")), context).collectList().block();
            assertTrue(events.stream().anyMatch(event -> event instanceof
                    io.agentscope.core.event.RequireExternalExecutionEvent));
            checkpoint = codec.decode(codec.encode(agent.getDelegate().getAgentState(context)), "session");
        }
        var restoredGuard = new WorkflowGuard(spec, mapper.convertValue(guard.state(), WorkflowState.class));
        RuntimeContext resumed = runtime(checkpoint, restoredGuard);
        try (HarnessAgent agent = agent(model, checkpoint)) {
            agent.streamEvents(List.of(receipt(review, "human-approved")), resumed).blockLast();
            var saved = agent.getDelegate().getAgentState(resumed);
            assertTrue(saved.toJson().contains("long-report-first"));
            assertTrue(saved.toJson().contains("human-approved"));
        }
        assertEquals(7, requests.size());
        assertEquals("last", restoredGuard.state().getCurrentStage());
        String last = json(requests.get(6));
        assertTrue(last.contains("human-approved"));
        assertTrue(last.contains("first-summary"));
        assertTrue(last.contains("second-summary"));
        assertFalse(last.contains("long-report"));
    }

    private HarnessAgent agent(Model model, AgentState restored) {
        Toolkit toolkit = new Toolkit();
        toolkit.registerAgentTool(new UpdateStageTool());
        toolkit.registerAgentTool(new PublishStageResultTool());
        toolkit.registerAgentTool(new RequestHumanInputTool());
        toolkit.registerAgentTool(new ReadStageResultTool());
        return HarnessAgent.builder().name("fixture").agentId("fixture")
                .model(model).sysPrompt("workflow-rules").toolkit(toolkit)
                .stateStore(AgentScopeRuntime.workflowStore(restored)).enablePendingToolRecovery(false)
                .disableDynamicSkills().disableDefaultWorkspaceSkills().disableMemoryHooks().disableMemoryTools()
                .disableTranscript().disableSessionPersistence().disableWorkspaceContext().disableAtPathExpansion()
                .disableToolsConfig().disableFilesystemTools().disableShellTool().disableSubagents()
                .disableDynamicSubagents().disableCompaction().disableToolResultEviction()
                .middleware(middleware).build();
    }

    private Msg assistant(ToolUseBlock... calls) {
        return Msg.builder().role(MsgRole.ASSISTANT).name("fixture").content(List.of(calls)).build();
    }

    private Msg receipt(ToolUseBlock call, String text) {
        return Msg.builder().role(MsgRole.TOOL).name("tool").content(ToolResultBlock.text(text)
                .withIdAndName(call.getId(), call.getName()).withState(ToolResultState.SUCCESS)).build();
    }

    @Test
    void keepsReviewAndParallelCallsAndIgnoresRejectedPublication() {
        var history = state.contextMutable();
        var review = call("review", "RequestHumanInput", Map.of("question", "approval"));
        var accepted = publish("pub", "first");
        var rejected = publish("bad", "first");
        history.add(message(MsgRole.USER, "question"));
        guard.transition("first", state);
        history.add(assistant(review));
        history.add(receipt(review, "confirmed-choice"));
        history.add(assistant(accepted));
        history.add(receipt(accepted, """
                {"accepted":true,"stage_code":"first","stage_result_id":"accepted-id"}
                """));
        guard.recordStageOutput("first");
        history.add(assistant(rejected));
        history.add(receipt(rejected, """
                {"accepted":false,"stage_code":"first","stage_result_id":"rejected-id"}
                """));
        var update = enter("next", "second");
        var load = call("read", "load_skill_through_path", Map.of("path", "SKILL.md"));
        history.add(assistant(update, load));
        history.add(receipt(load, "new-stage-instructions"));
        guard.transition("second", state);
        history.add(receipt(update, """
                {"accepted":true,"current_stage":"second","allowed_next":["last"]}
                """));
        var denied = enter("reject", "last");
        history.add(assistant(denied));
        guard.transition("last", state);
        history.add(receipt(denied, """
                {"accepted":false,"error":{"code":"unmet_exit_requirements"}}
                """));
        var messages = new ArrayList<>(history);
        messages.add(0, message(MsgRole.SYSTEM, "system"));
        var input = new ReasoningInput(messages, List.of(), null);
        String original = state.toJson();
        var output = project(context, input);
        String prompt = json(output.messages());
        assertEquals(List.of(MsgRole.SYSTEM, MsgRole.USER, MsgRole.ASSISTANT, MsgRole.TOOL,
                MsgRole.ASSISTANT, MsgRole.TOOL, MsgRole.TOOL, MsgRole.ASSISTANT, MsgRole.TOOL),
                output.messages().stream().map(Msg::getRole).toList());
        assertTrue(prompt.contains("confirmed-choice"));
        assertTrue(prompt.contains("new-stage-instructions"));
        assertTrue(prompt.contains("accepted-id"));
        assertTrue(prompt.contains("unmet_exit_requirements"));
        assertFalse(prompt.contains("rejected-id"));
        assertFalse(prompt.contains("long-report"));
        assertEquals(original, state.toJson());
        assertEquals(ToolResultState.ERROR, read(context, "rejected-id", 0).getState());
        assertEquals(ToolResultState.ERROR, read(context, "accepted-id", -1).getState());
        assertEquals(ToolResultState.ERROR, read(context, "accepted-id", Integer.MAX_VALUE).getState());
        assertEquals(ToolResultState.ERROR, read(runtime(AgentState.builder().build(), guard),
                "accepted-id", 0).getState());
    }

    @Test
    void skipsUncontrolledInitialAndIncompleteHistory() {
        state.contextMutable().add(message(MsgRole.USER, "question"));
        var input = new ReasoningInput(state.getContext(), List.of(), null);
        assertSame(input, project(runtime(state, null), input));
        guard.transition("first", state);
        assertSame(input, project(context, input));
        guard.recordStageOutput("first");
        var update = enter("next", "second");
        state.contextMutable().add(assistant(update));
        guard.transition("second", state);
        state.contextMutable().add(receipt(update, """
                {"accepted":true,"current_stage":"second"}
                """));
        var incomplete = new ReasoningInput(state.getContext(), List.of(), null);
        assertSame(incomplete, project(context, incomplete));
    }

    @Test
    void readsOnlyRequestedPagesWithoutSplittingUnicode() throws Exception {
        String original = "z".repeat(3999) + "🌱" + "end";
        var call = call("publish", "PublishStageResult", Map.of("stage_code", "first",
                "content_markdown", original, "summary", "ok", "data", Map.of("count", 3)));
        state.contextMutable().add(assistant(call));
        state.contextMutable().add(receipt(call, """
                {"accepted":true,"stage_code":"first","stage_result_id":"page"}
                """));
        var result = StagePublication.accepted(state.getContext(), mapper).get(0);
        assertEquals(Map.of("count", 3), result.handoff(mapper, 100).get("data"));
        var first = mapper.readTree(((TextBlock) read(context, "page", 0).getOutput().get(0)).getText());
        assertEquals(3999, first.path("next_offset").asInt());
        var second = mapper.readTree(((TextBlock) read(context, "page", 3999).getOutput().get(0)).getText());
        assertTrue(second.path("next_offset").isNull());
        assertEquals(original, first.path("text").asText() + second.path("text").asText());
    }

    @Test
    void recordsUsageWithoutMessageBodies() {
        var journal = mock(RuntimeJournalService.class);
        var runtime = new AgentScopeRuntime(null, null, null, null, null, null, codec, journal, null, mapper,
                new com.hzbank.risk.newsagent.runtime.async.AsyncServiceJobRegistry(
                        java.util.List.of(), java.util.List.of()));
        var end = new ModelCallEndEvent("reply", new ChatUsage(1650, 81, 500, 0.1));
        runtime.journalEvents(Flux.just(end), "session", "run").blockLast();
        verify(journal).persistEvents(eq("session"), eq("run"), argThat(events -> {
            var event = events.get(0);
            var data = event.payload();
            return "MODEL_CALL_END".equals(event.type()) && "reply".equals(data.get("reply_id"))
                    && Integer.valueOf(1650).equals(data.get("input_tokens"))
                    && Integer.valueOf(81).equals(data.get("output_tokens"))
                    && Integer.valueOf(500).equals(data.get("cached_tokens")) && !data.containsKey("text");
        }));
    }
}
