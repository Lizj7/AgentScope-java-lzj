package com.hzbank.risk.newsagent.runtime;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.hzbank.risk.newsagent.common.platform.exception.ContextBudgetExceededException;
import com.hzbank.risk.newsagent.common.platform.exception.StaleRuntimeExecutionException;
import com.hzbank.risk.newsagent.config.platform.PlatformProperties;
import com.hzbank.risk.newsagent.config.platform.PlatformProperties.ModelBudget;
import com.hzbank.risk.newsagent.runtime.taskworkspace.StructuredToolResultOffloadMiddleware;
import com.hzbank.risk.newsagent.service.platform.RuntimeJournalService;
import com.hzbank.risk.newsagent.workflow.platform.WorkflowGuard;
import com.hzbank.risk.newsagent.workflow.platform.WorkflowManifestValidator;
import com.hzbank.risk.newsagent.workflow.platform.WorkflowState;
import io.agentscope.core.agent.RuntimeContext;
import io.agentscope.core.message.Msg;
import io.agentscope.core.message.MsgRole;
import io.agentscope.core.message.TextBlock;
import io.agentscope.core.message.ToolResultBlock;
import io.agentscope.core.message.ToolResultState;
import io.agentscope.core.message.ToolUseBlock;
import io.agentscope.core.middleware.ReasoningInput;
import io.agentscope.core.model.ChatResponse;
import io.agentscope.core.model.GenerateOptions;
import io.agentscope.core.model.Model;
import io.agentscope.core.model.ToolSchema;
import io.agentscope.core.state.AgentState;
import io.agentscope.core.tool.ToolCallParam;
import io.agentscope.core.tool.Toolkit;
import io.agentscope.extensions.model.openai.formatter.OpenAIChatFormatter;
import io.agentscope.harness.agent.HarnessAgent;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.springframework.boot.context.properties.bind.Binder;
import org.springframework.boot.context.properties.source.MapConfigurationPropertySource;
import reactor.core.publisher.Flux;

import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.atomic.AtomicReference;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.mock;

class StageBudgetMiddlewareTest {
    private final ObjectMapper mapper = new ObjectMapper();
    private final AgentState state = AgentState.builder().userId("platform").sessionId("budget-test").build();
    private final List<Msg> history = state.contextMutable();
    private final List<RuntimeModels.PlatformEvent> events = new ArrayList<>();
    private final WorkflowGuard guard = new WorkflowGuard(new WorkflowManifestValidator().parse("""
            ---
            workflow:
              initial: analysis
              stages:
                analysis:
                  next: [end]
                end:
                  terminal: true
            ---
            """), new WorkflowState());
    private final List<ToolSchema> tools = List.of(ToolSchema.builder().name("ReadStageInput")
            .parameters(Map.of("type", "object")).description("Retrieve old argument").build());
    private final RuntimeContext context = context(state);
    private final Map<String, Object> ref = Map.of("path", "skills/a/references/facts.md");
    private final String facts = "verified-source".repeat(400);
    private final String command = "original-command".repeat(180);
    private final String contents = "original-file".repeat(500);

    private RuntimeContext context(AgentState saved) {
        var journal = mock(RuntimeJournalService.class);
        doAnswer(invocation -> {
            events.addAll(invocation.getArgument(2));
            return null;
        }).when(journal).persistEvents(eq("budget-test"), eq("run"), anyList());
        var execution = new RuntimeExecutionContext("budget-test", "run", guard,
                new RuntimeStateCodec(mapper), journal, mapper, null);
        return RuntimeContext.builder().userId("platform").sessionId("budget-test").agentState(saved)
                .put(RuntimeExecutionContext.class, execution).build();
    }

    private ToolUseBlock call(String name, String id, Map<String, Object> args) {
        return ToolUseBlock.builder().name(name).id(id).content(mapper.valueToTree(args).toString())
                .input(args).build();
    }

    private Msg response(ToolUseBlock call, String text) {
        return Msg.builder().role(MsgRole.TOOL).name("tool").content(ToolResultBlock.text(text)
                .withIdAndName(call.getId(), call.getName()).withState(ToolResultState.SUCCESS)).build();
    }

    private void add(String name, String id, Map<String, Object> args, String result) {
        var tool = call(name, id, args);
        history.add(Msg.builder().role(MsgRole.ASSISTANT).name("test").content(tool).build());
        history.add(response(tool, result));
    }

    private void recent() {
        for (int i = 0; i < 4; i++) {
            add("read_file", "recent-" + i, ref, facts);
        }
    }

    private ReasoningInput apply(RuntimeContext runtime, ReasoningInput input, ModelBudget budget) {
        var seen = new AtomicReference<ReasoningInput>();
        new StageBudgetMiddleware(budget).onReasoning(null, runtime, input, sent -> {
            seen.set(sent);
            return Flux.empty();
        }).blockLast();
        return seen.get();
    }

    private String wire(List<Msg> messages) {
        return mapper.valueToTree(new OpenAIChatFormatter().format(messages)).toString();
    }

    @Test
    void bindsModelNamesWithDotsAndHonorsTierEdgesAndSchemaCost() {
        var config = new MapConfigurationPropertySource(Map.of(
                "platform.stage-model-budgets[demo-3.8].window-tokens", 12000,
                "platform.stage-model-budgets[demo-3.8].reserve-tokens", 2000));
        var properties = new Binder(config).bind("platform", PlatformProperties.class).get();
        assertEquals(new ModelBudget(12000, 2000), properties.getStageModelBudgets().get("demo-3.8"));
        assertThrows(IllegalArgumentException.class, () -> new ModelBudget(999, 999));
        assertEquals(0, StageBudgetMiddleware.tier(5999, 10000));
        assertEquals(60, StageBudgetMiddleware.tier(6000, 10000));
        assertEquals(75, StageBudgetMiddleware.tier(7500, 10000));
        assertEquals(85, StageBudgetMiddleware.tier(8500, 10000));
        var messages = List.of(Msg.builder().role(MsgRole.USER).textContent("中文".repeat(200)).build());
        var plain = StageTokenEstimate.measure(new ReasoningInput(messages, List.of(), null));
        var withTool = StageTokenEstimate.measure(new ReasoningInput(messages, tools, null));
        assertTrue(plain.tokens() >= 400);
        assertTrue(withTool.toolTokens() > 0);
        assertEquals(plain.tokens() + withTool.toolTokens(), withTool.tokens());
    }

    @Test
    void tieredProjectionPreservesPairingAndRestoresExactInputAfterResume() throws Exception {
        guard.transition("analysis", state);
        add("read_file", "duplicate", ref, facts);
        add("read_file", "changed", ref, "different-version");
        add("read_file", "failed", ref, "Error: " + "old-error".repeat(450));
        add("write_file", "write", Map.of("path", "work/a", "content", contents), "Written to work/a");
        add("execute", "exec", Map.of("command", command), "Exit code: 0\nvalidated-facts");
        recent();
        String saved = state.toJson();
        var input = new ReasoningInput(history, tools, null);
        int size = (int) StageTokenEstimate.measure(input).tokens();
        assertSame(input, apply(context, input, new ModelBudget(2 * size + 1000, 1000)));
        for (int percent : List.of(60, 75, 85)) {
            int available = size * 100 / percent;
            var output = apply(context, input, new ModelBudget(available + 1000, 1000));
            String prompt = wire(output.messages());
            assertTrue(prompt.contains("Identical reference"));
            assertTrue(prompt.contains("different-version"));
            assertTrue(prompt.contains("validated-facts"));
            assertEquals(percent < 75, prompt.contains(contents));
            assertEquals(percent < 85, prompt.contains(command));
            assertEquals(percent < 85, prompt.contains("old-error".repeat(300)));
            assertSame(tools, output.tools());
            assertEquals(history.size(), output.messages().size());
            for (int i = history.size() - 8; i < history.size(); i++) {
                assertSame(history.get(i), output.messages().get(i));
            }
            var event = events.get(events.size() - 1);
            assertEquals("CONTEXT_COMPACTED", event.type());
            assertEquals(percent, event.payload().get("threshold_percent"));
            assertTrue((long) event.payload().get("estimated_tokens_saved") > 0);
            assertFalse(event.payload().toString().contains("original-"));
            assertEquals(saved, state.toJson());
        }
        var codec = new RuntimeStateCodec(mapper);
        var resumed = context(codec.decode(codec.encode(state), "budget-test"));
        var first = mapper.readTree(read(resumed, "write", 0));
        var second = mapper.readTree(read(resumed, "write", first.path("next_offset").asInt()));
        assertEquals(contents, first.path("text").asText() + second.path("text").asText());
        assertEquals(command, mapper.readTree(read(resumed, "exec", 0)).path("text").asText());
        guard.transition("end", state);
        assertFalse(read(resumed, "write", 0).contains("original-file"));
    }

    private String read(RuntimeContext runtime, String id, int offset) {
        var args = Map.<String, Object>of("tool_call_id", id, "offset", offset);
        var tool = new ReadStageInputTool();
        var result = tool.callAsync(ToolCallParam.builder().input(args).runtimeContext(runtime)
                .toolUseBlock(call(tool.getName(), "read", args)).build()).block();
        return ((TextBlock) result.getOutput().get(0)).getText();
    }

    @Test
    void refusesToDropProtectedMaterialAndNeverCallsModelOnOverflow() {
        history.add(Msg.builder().role(MsgRole.SYSTEM).textContent("system").build());
        history.add(Msg.builder().role(MsgRole.USER).textContent("private-query".repeat(2200)).build());
        add("write_file", "failed", Map.of("path", "work/a", "content", contents), "Error: denied");
        add("execute", "error", Map.of("command", command), "Exit code: 1\nfailed");
        add("load_skill_through_path", "skill", Map.of("path", "SKILL.md"), "current-instructions");
        add("UpdateStage", "gate", Map.of("stage_code", "end"), "{\"accepted\":false}");
        add("RequestHumanInput", "human", Map.of(), "confirmed");
        add("read_file", "evidence", Map.of("path", "work/evidence.json"), facts);
        for (int i = 0; i < 4; i++) {
            add("read_file", "recent-" + i, Map.of("path", "work/fact-" + i), facts);
        }
        var pending = call("execute", "pending", Map.of("command", command));
        history.add(Msg.builder().role(MsgRole.ASSISTANT).content(pending).build());
        var options = GenerateOptions.builder().maxTokens(5000).build();
        var input = new ReasoningInput(history, tools, options);
        assertSame(input, apply(context, input, null));
        var failure = assertThrows(ContextBudgetExceededException.class, () -> apply(context, input,
                new ModelBudget(8000, 1000)));
        assertTrue(failure.getMessage().contains("3000"));
        assertFalse(failure.getMessage().contains("private-query"));
        var event = events.get(events.size() - 1);
        assertTrue((boolean) event.payload().get("blocked"));
        assertEquals(5000, event.payload().get("reserved_output_tokens"));
        assertEquals(Map.of(), event.payload().get("changes"));
        assertTrue(read(context, "error", 0).contains("Unavailable"));
        assertTrue(read(context, "human", 0).contains("Unavailable"));
    }

    @Test
    void requiresExactPairAndReviewFreeBatchAndRecoveryTool() {
        var first = call("read_file", "first", ref);
        var human = call("RequestHumanInput", "human", Map.of());
        history.add(Msg.builder().role(MsgRole.ASSISTANT).content(first, human).build());
        history.add(response(human, "decision"));
        history.add(response(first, facts));
        var unpaired = call("read_file", "missing", ref);
        history.add(Msg.builder().role(MsgRole.ASSISTANT).content(unpaired).build());
        history.add(response(first, facts));
        add("read_file", "reused", ref, facts);
        add("read_file", "reused", ref, facts);
        add("read_file", "page", Map.of("path", ref.get("path"), "offset", 20), facts);
        add("read_file", "other", Map.of("path", "skills/b/references/facts.md"), facts);
        add("write_file", "write", Map.of("path", "work/a", "content", contents), "Written to work/a");
        recent();
        var input = new ReasoningInput(history, List.of(), null);
        assertSame(input, StageHistoryCompactor.compact(context, input, 85, new java.util.HashMap<>()));
    }

    @Test
    void unknownModelOnlySoftCompactsAndNeverBlocks() {
        history.add(Msg.builder().role(MsgRole.SYSTEM).textContent("system".repeat(20000)).build());
        add("write_file", "write", Map.of("path", "work/a", "content", contents), "Written to work/a");
        recent();
        var projected = apply(context, new ReasoningInput(history, tools, null), null);
        assertFalse(wire(projected.messages()).contains(contents));
        assertEquals(false, events.get(0).payload().get("window_configured"));
        assertEquals(false, events.get(0).payload().get("blocked"));
    }

    @Test
    void sdkBudgetRunsAfterOffloadAndBeforeModel(@TempDir Path work) {
        guard.transition("analysis", state);
        add("lookup", "business", Map.of(), "large-mcp-result".repeat(8000));
        add("write_file", "write", Map.of("path", "work/a", "content", contents), "Written to work/a");
        recent();
        AtomicReference<String> prompt = new AtomicReference<>();
        Model model = new Model() {
            @Override
            public String getModelName() {
                return "fixture";
            }

            @Override
            public Flux<ChatResponse> stream(List<Msg> messages, List<ToolSchema> schemas, GenerateOptions options) {
                prompt.set(wire(messages));
                return Flux.just(ChatResponse.builder().id("end")
                        .content(List.of(TextBlock.builder().text("done").build())).build());
            }
        };
        var input = Msg.builder().role(MsgRole.USER).textContent("question").build();
        try (var agent = agent(model, work, new ModelBudget(15000, 4000))) {
            agent.streamEvents(List.of(input), context).blockLast();
            assertTrue(agent.getDelegate().getAgentState(context).toJson().contains(contents));
        }
        assertTrue(prompt.get().contains("offloaded"));
        assertFalse(prompt.get().contains(contents));
        assertTrue(prompt.get().contains("ReadStageInput"));
        assertFalse(events.isEmpty());
        prompt.set(null);
        try (var agent = agent(model, work, new ModelBudget(1200, 1000))) {
            var failure = assertThrows(RuntimeException.class,
                    () -> agent.streamEvents(List.of(input), context).blockLast());
            assertTrue(failure.getMessage().contains("上下文超限"));
            assertSame(null, prompt.get());
            assertEquals(true, events.get(events.size() - 1).payload().get("blocked"));
        }
    }

    @Test
    void compactsJsonWrappedToolOutputsAndResolvesWrappedErrors() {
        guard.transition("analysis", state);
        add("read_file", "dup", ref, facts);
        add("read_file", "wrappedErr", ref, "\"Error: " + "bad-path".repeat(100) + "\"");
        add("read_file", "okRead", ref, facts);
        add("write_file", "wrappedWrite", Map.of("path", "/workspace/work/a", "content", contents),
                "\"Written to work/a\"");
        add("execute", "wrappedExec", Map.of("command", command), "\"Exit code: 0\\nvalidated-facts\"");
        recent();
        var input = new ReasoningInput(history, tools, null);
        int size = (int) StageTokenEstimate.measure(input).tokens();
        int available = size * 100 / 85;
        var output = apply(context, input, new ModelBudget(available + 1000, 1000));
        String prompt = wire(output.messages());
        assertFalse(prompt.contains(contents));
        assertFalse(prompt.contains(command));
        assertTrue(prompt.contains("validated-facts"));
        assertTrue(prompt.contains("Earlier error resolved by identical retry"));
        assertFalse(prompt.contains("\\\"Error:"));
    }

    @Test
    void skipsRedundantSoftTargetAuditAndIsolatesNonStaleAuditFailures() {
        // 未配置窗口且无可压缩内容时，即使超过软目标也不应刷保护事件。
        history.add(Msg.builder().role(MsgRole.SYSTEM).textContent("system".repeat(20000)).build());
        var input = new ReasoningInput(history, tools, null);
        assertSame(input, apply(context, input, null));
        assertTrue(events.isEmpty());

        // 非阻断态审计异常仅记录告警，不中断模型调用；阻断态仍抛 ContextBudgetExceededException；stale 仍上抛。
        add("write_file", "write", Map.of("path", "work/a", "content", contents), "\"Written to work/a\"");
        recent();
        var compactInput = new ReasoningInput(history, tools, null);
        var failingJournal = mock(RuntimeJournalService.class);
        doAnswer(invocation -> {
            throw new IllegalStateException("duplicate key");
        }).when(failingJournal).persistEvents(eq("budget-test"), eq("run"), anyList());
        var failingContext = RuntimeContext.builder().userId("platform").sessionId("budget-test").agentState(state)
                .put(RuntimeExecutionContext.class, new RuntimeExecutionContext("budget-test", "run", guard,
                        new RuntimeStateCodec(mapper), failingJournal, mapper, null)).build();
        var projected = apply(failingContext, compactInput, null);
        assertFalse(wire(projected.messages()).contains(contents));
        assertThrows(ContextBudgetExceededException.class,
                () -> apply(failingContext, compactInput, new ModelBudget(1200, 1000)));

        var staleJournal = mock(RuntimeJournalService.class);
        doAnswer(invocation -> {
            throw new StaleRuntimeExecutionException("stale run");
        }).when(staleJournal).persistEvents(eq("budget-test"), eq("run"), anyList());
        var staleContext = RuntimeContext.builder().userId("platform").sessionId("budget-test").agentState(state)
                .put(RuntimeExecutionContext.class, new RuntimeExecutionContext("budget-test", "run", guard,
                        new RuntimeStateCodec(mapper), staleJournal, mapper, null)).build();
        assertThrows(StaleRuntimeExecutionException.class, () -> apply(staleContext, compactInput, null));
    }

    private HarnessAgent agent(Model model, Path work, ModelBudget budget) {
        Toolkit toolkit = new Toolkit();
        toolkit.registerAgentTool(new ReadStageInputTool());
        return HarnessAgent.builder().name("fixture").agentId("budget-test")
                .model(model).toolkit(toolkit).sysPrompt("system")
                .disableSessionPersistence().disableWorkspaceContext().disableMemoryTools().disableMemoryHooks()
                .disableDynamicSkills().disableDefaultWorkspaceSkills().disableAtPathExpansion().disableToolsConfig()
                .disableTranscript().disableCompaction().disableToolResultEviction().disableSubagents()
                .disableDynamicSubagents().disableFilesystemTools().disableShellTool()
                .stateStore(AgentScopeRuntime.workflowStore(state))
                .middleware(new StageContextMiddleware(6000))
                .middleware(new StructuredToolResultOffloadMiddleware(work, mapper, 6000, 15, 5))
                .middleware(new StageBudgetMiddleware(budget)).build();
    }
}
