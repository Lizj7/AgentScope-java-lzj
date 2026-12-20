package com.hzbank.risk.newsagent.runtime;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.hzbank.risk.newsagent.repository.platform.RuntimeConfigurationRepository;
import com.hzbank.risk.newsagent.runtime.RuntimeModels.SkillAsset;
import com.hzbank.risk.newsagent.runtime.RuntimeModels.SkillPackage;
import com.hzbank.risk.newsagent.runtime.StageArtifactResolver.StageArtifactException;
import com.hzbank.risk.newsagent.service.platform.RuntimeJournalService;
import com.hzbank.risk.newsagent.workflow.platform.WorkflowGuard;
import com.hzbank.risk.newsagent.workflow.platform.WorkflowManifestValidator;
import io.agentscope.core.agent.Agent;
import io.agentscope.core.agent.RuntimeContext;
import io.agentscope.core.message.ContentBlock;
import io.agentscope.core.message.Msg;
import io.agentscope.core.message.MsgRole;
import io.agentscope.core.message.TextBlock;
import io.agentscope.core.message.ToolResultBlock;
import io.agentscope.core.message.ToolResultState;
import io.agentscope.core.message.ToolUseBlock;
import io.agentscope.core.middleware.ActingInput;
import io.agentscope.core.model.ChatResponse;
import io.agentscope.core.model.GenerateOptions;
import io.agentscope.core.model.Model;
import io.agentscope.core.model.ToolSchema;
import io.agentscope.core.state.AgentState;
import io.agentscope.core.tool.ToolBase;
import io.agentscope.core.tool.ToolCallParam;
import io.agentscope.core.tool.Toolkit;
import io.agentscope.harness.agent.HarnessAgent;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.mockito.ArgumentCaptor;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.MessageDigest;
import java.util.ArrayList;
import java.util.HexFormat;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.argThat;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class StageArtifactReuseTest {
    private static final String ROOT = "/nas/task";
    private static final String SCRIPT = "scripts/validate.py";
    private static final String COMMAND = "python3 skills/alpha/" + SCRIPT + " ";
    private static final Map<String, List<String>> SCRIPTS = Map.of("alpha", List.of(SCRIPT));
    private static final String REF = "artifact_file_ref";
    private static final String FILE = "work/out.json";
    private static final String BODY = "简要解读";
    private final ObjectMapper mapper = new ObjectMapper();
    private final RuntimeStateCodec codec = new RuntimeStateCodec(mapper);
    private final RuntimeJournalService journal = mock(RuntimeJournalService.class);
    private final AgentState state = AgentState.builder().userId("platform").sessionId("session").build();
    private final WorkflowGuard workflow = new WorkflowGuard(new WorkflowManifestValidator().parse("""
            ---
            workflow:
              version: 1
              initial: first
              stages:
                first:
                  next: [last]
                  exit_requires: {stage_output: true}
                last:
                  terminal: true
            ---
            """), null);
    private final SandboxScriptGuardMiddleware guard = new SandboxScriptGuardMiddleware(ROOT, SCRIPTS);
    @TempDir
    Path temp;
    private Path work;
    private RuntimeContext context;
    private int sequence;

    @BeforeEach
    void setUp() throws IOException {
        work = Files.createDirectory(temp.resolve("work"));
        context = RuntimeContext.builder().sessionId("session").userId("platform").agentState(state)
                .put(RuntimeExecutionContext.class, new RuntimeExecutionContext("session", "run", workflow,
                        codec, journal, mapper, codec.emptyEnvelope(), work, ROOT, SCRIPTS)).build();
    }

    @Test
    void normalizesAliasesAndAcceptsLargeJsonWithoutChangingMapper() throws Exception {
        Path path = Files.writeString(temp.resolve(FILE), "{\"key\":\"内容\"}");
        var digest = HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(Files.readAllBytes(path)));
        for (String ref : List.of(FILE, "out.json", ROOT + "/" + FILE, "/workspace/" + FILE)) {
            var result = StageArtifactResolver.resolveAndRead(work, ROOT, ref, mapper);
            assertEquals(FILE, result.relativeRef());
            assertEquals(ROOT + "/" + FILE, result.containerPath());
            assertEquals(path, result.hostPath());
            assertEquals("内容", result.json().get("key").asText());
            assertEquals(digest, result.sha256());
            assertEquals(Files.size(path), result.bytes());
        }
        Files.writeString(path, "\"" + "x".repeat(2_700_000) + "\"");
        var large = StageArtifactResolver.resolveAndRead(work, null, FILE, mapper);
        assertEquals(2_700_002, large.bytes());
        var data = StageArtifactResolver.hydrateData(Map.of("artifact_payload", "bad", "n", 1), large, mapper);
        assertEquals(large.json(), data.path("artifact_payload"));
        assertEquals(1, data.path("n").asInt());
    }

    @Test
    void rejectsUnsafePathsLinksAndInvalidJson() throws Exception {
        Files.writeString(temp.resolve(FILE), "{}");
        Files.createSymbolicLink(work.resolve("link.json"), temp.resolve(FILE));
        Files.createSymbolicLink(work.resolve("parent"), work);
        for (String ref : List.of("", " ", "a\0.json", "../out.json", "work/x/../out.json", "work/out.txt",
                ROOT + "/skills/out.json", "skills/out.json", "/etc/out.json", "work/missing.json",
                "link.json", "work/parent/out.json", "/workspace/../work/out.json")) {
            assertThrows(StageArtifactException.class,
                    () -> StageArtifactResolver.resolveAndRead(work, ROOT, ref, mapper), ref);
        }
        assertThrows(StageArtifactException.class,
                () -> StageArtifactResolver.resolveAndRead(null, ROOT, FILE, mapper));
        assertThrows(StageArtifactException.class,
                () -> StageArtifactResolver.resolveAndRead(work.resolve("parent"), ROOT, FILE, mapper));
        for (String content : List.of("", "  ", "{", "{}垃圾", "[] true", "null 0")) {
            Files.writeString(temp.resolve(FILE), content);
            assertThrows(StageArtifactException.class,
                    () -> StageArtifactResolver.resolveAndRead(work, ROOT, FILE, mapper), content);
        }
        assertTrue(mapper.readTree("{} true").isObject());
    }

    private ToolUseBlock call(String name, Map<String, Object> input) {
        return ToolUseBlock.builder().name(name).id("id-" + ++sequence).input(input)
                .content(mapper.valueToTree(input).toString()).build();
    }

    private ToolUseBlock publish(Map<String, Object> extra) {
        var args = new LinkedHashMap<String, Object>(Map.of("stage_code", "first", "stage_name", "first",
                "summary", "摘要", "content_markdown", BODY));
        args.putAll(extra);
        return call("PublishStageResult", args);
    }

    private ToolResultBlock invoke(ToolBase tool, ToolUseBlock call) {
        return tool.callAsync(ToolCallParam.builder().runtimeContext(context)
                .toolUseBlock(call).input(call.getInput()).build()).block();
    }

    private JsonNode json(ToolResultBlock result) {
        try {
            return mapper.readTree(((TextBlock) result.getOutput().get(0)).getText());
        } catch (IOException exception) {
            throw new AssertionError(exception);
        }
    }

    private void append(ToolUseBlock call, ToolResultBlock result) {
        state.contextMutable().add(Msg.builder().name("fixture").role(MsgRole.ASSISTANT).content(call).build());
        state.contextMutable().add(Msg.builder().name("fixture").role(MsgRole.TOOL).content(result).build());
    }

    private void success(ToolUseBlock call, String text) {
        append(call, ToolResultBlock.text(text).withIdAndName(call.getId(), call.getName())
                .withState(ToolResultState.SUCCESS));
    }

    private ToolUseBlock loadSkill() {
        return call(LoadPinnedSkillTool.TOOL_NAME, Map.of("skillId", "alpha", "path", "SKILL.md"));
    }

    private void validate(String args) {
        success(call("execute", Map.of("command", COMMAND + args)), "Exit code: 0");
    }

    private record Saved(String markdown, JsonNode data) {}

    private Saved persisted() {
        var body = ArgumentCaptor.forClass(String.class);
        var data = ArgumentCaptor.forClass(Object.class);
        verify(journal).persistStageResult(any(), eq("session"), eq("run"), eq("first"), any(), any(),
                eq("摘要"), body.capture(), data.capture(), any(), any());
        return new Saved(body.getValue(), mapper.valueToTree(data.getValue()));
    }

    @Test
    void publishesAuthoritativeFieldsAndKeepsInputLightweight() throws Exception {
        Path path = Files.writeString(temp.resolve(FILE), "{\"key\":42,\"nullable\":null}");
        var request = publish(Map.of(REF, "/workspace/" + FILE, "data", Map.of("key", 0, "uid", "extra",
                "nullable", "override", REF, "wrong.json", "artifact_sha256", "fake", "artifact_bytes", -1,
                "empty", "", "valid", false)));
        var result = invoke(new PublishStageResultTool(), request);
        assertEquals(ToolResultState.SUCCESS, result.getState());
        var receipt = json(result);
        assertTrue(receipt.path("accepted").asBoolean());
        assertTrue(receipt.path("reused_from_file").asBoolean());
        assertFalse(receipt.has("auto_bound_artifact"));
        assertEquals(FILE, receipt.path(REF).asText());
        assertEquals(Files.size(path), receipt.path("artifact_bytes").asLong());
        assertTrue(receipt.path("artifact_sha256").asText().matches("[0-9a-f]{64}"));
        var saved = persisted();
        assertEquals(42, saved.data().path("key").asInt());
        assertTrue(saved.data().path("nullable").isNull());
        assertEquals("extra", saved.data().path("uid").asText());
        assertFalse(saved.data().has("empty"));
        assertFalse(saved.data().path("valid").asBoolean(true));
        for (String key : List.of(REF, "artifact_sha256", "artifact_bytes")) {
            assertEquals(receipt.get(key).asText(), saved.data().get(key).asText());
        }
        assertTrue(saved.markdown().startsWith(BODY + "\n\n### 详细数据"));
        assertTrue(saved.markdown().contains("```json\n" + mapper.readTree(path.toFile()).toPrettyString() + "\n```"));
        assertEquals(BODY, request.getInput().get("content_markdown"));
    }

    @Test
    void nestedReferenceDoesNotDuplicateAnExistingFence() throws Exception {
        Files.writeString(temp.resolve(FILE), "[1,2]");
        String body = "说明\n```JSON\n[1,2]\n```";
        var result = invoke(new PublishStageResultTool(), publish(Map.of("content_markdown", body,
                "data", Map.of(REF, "out.json", "artifact_payload", "fake"))));
        assertEquals(FILE, json(result).get(REF).asText());
        var saved = persisted();
        assertEquals(body, saved.markdown());
        assertEquals(mapper.readTree("[1,2]"), saved.data().get("artifact_payload"));
    }

    @ParameterizedTest
    @ValueSource(strings = {"missing.json", "bad.json", "../bad.json"})
    void invalidExplicitFilePreservesPendingGateAndAudits(String ref) throws Exception {
        Files.writeString(work.resolve("bad.json"), "{} trailing");
        workflow.transition("last", state);
        var pending = workflow.pendingGateRejection();
        assertNotNull(pending);
        var result = invoke(new PublishStageResultTool(), publish(Map.of(REF, ref)));
        assertEquals(ToolResultState.ERROR, result.getState());
        var error = json(result).get("error");
        assertEquals("invalid_stage_artifact_file", error.get("code").asText());
        assertFalse(error.get("action_required").asText().isBlank());
        assertSame(pending, workflow.pendingGateRejection());
        assertTrue(workflow.state().getCompletedStageOutputs().isEmpty());
        verify(journal).persistEvents(eq("session"), eq("run"), argThat(list ->
                "WORKFLOW_GATE_REJECTED".equals(list.get(0).type())
                        && "invalid_stage_artifact_file".equals(list.get(0).payload().get("code"))));
        verify(journal, never()).persistStageResult(any(), any(), any(), any(), any(), any(), any(),
                any(), any(), any(), any());
    }

    @ParameterizedTest
    @ValueSource(strings = {"inline", "data", "ambiguous", "missing", "invalid", "edited"})
    void keepsOriginalPayloadWhenAutoBindingIsUnsafe(String scenario) throws Exception {
        success(loadSkill(), "loaded");
        validate(FILE);
        if (!"missing".equals(scenario)) {
            Files.writeString(temp.resolve(FILE), "invalid".equals(scenario) ? "{} extra" : "[1]");
        }
        if ("ambiguous".equals(scenario)) {
            Files.writeString(work.resolve("other.json"), "[]");
            validate("--input work/other.json");
        } else if ("edited".equals(scenario)) {
            success(call("edit_file", Map.of("path", FILE)), "ok");
        }
        String body = "inline".equals(scenario) ? "```JsOn\n{}\n```" : BODY;
        var data = "data".equals(scenario) ? Map.of("n", 3) : Map.of();
        var result = invoke(new PublishStageResultTool(), publish(Map.of("content_markdown", body, "data", data)));
        assertTrue(json(result).get("accepted").asBoolean());
        assertFalse(json(result).has(REF));
        var saved = persisted();
        assertEquals(body, saved.markdown());
        assertEquals(mapper.valueToTree(data), saved.data());
    }

    @Test
    void automaticallyBindsOnlyFreshUniqueTargetAndRechecksEveryPage() throws Exception {
        success(loadSkill(), "loaded");
        Files.writeString(temp.resolve(FILE), "{\"long\":\"" + "正文".repeat(4600) + "\"}");
        validate("--input '/workspace/" + FILE + "'");
        success(call("write_file", Map.of("path", "work/other.json")), "ok");
        var request = publish(Map.of());
        var result = invoke(new PublishStageResultTool(), request);
        var receipt = json(result);
        assertTrue(receipt.path("auto_bound_artifact").asBoolean());
        assertTrue(receipt.path("reused_from_file").asBoolean());
        assertEquals(FILE, receipt.path(REF).asText());
        append(request, result);
        String id = receipt.get("stage_result_id").asText();
        var saved = persisted();
        assertEquals(saved.data().toString(), pages(id, "data"));
        assertEquals(saved.markdown(), pages(id, "content_markdown"));
        Files.writeString(temp.resolve(FILE), "{\"changed\":true}");
        var changed = read(id, "data", 0);
        assertEquals(ToolResultState.ERROR, changed.getState());
        assertTrue(((TextBlock) changed.getOutput().get(0)).getText().contains("SHA-256"));
        Files.delete(temp.resolve(FILE));
        assertEquals(ToolResultState.ERROR, read(id, "content_markdown", 0).getState());
        assertEquals("摘要", json(read(id, "summary", 0)).get("text").asText());
    }

    private ToolResultBlock read(String id, String field, int offset) {
        return invoke(new ReadStageResultTool(), call("ReadStageResult", Map.of("stage_result_id", id,
                "field", field, "offset", offset)));
    }

    private String pages(String id, String field) {
        StringBuilder text = new StringBuilder();
        JsonNode page;
        do {
            var result = read(id, field, text.length());
            assertEquals(ToolResultState.SUCCESS, result.getState());
            page = json(result);
            text.append(page.get("text").asText());
            assertTrue(page.get("next_offset").isNull() || text.length() == page.get("next_offset").asInt());
        } while (!page.get("next_offset").isNull());
        return text.toString();
    }

    private boolean allowed(ToolUseBlock request) {
        var agent = mock(Agent.class);
        when(agent.getName()).thenReturn("fixture");
        List<ToolUseBlock> allowed = new ArrayList<>();
        guard.onActing(agent, context, new ActingInput(List.of(request)), next -> {
            allowed.addAll(next.toolCalls());
            return Flux.empty();
        }).blockLast();
        return allowed.contains(request);
    }

    private ToolResultBlock lastResult(List<Msg> messages) {
        return messages.get(messages.size() - 1).getContentBlocks(ToolResultBlock.class).get(0);
    }

    @Test
    void rejectsWrongFileAndStaleEvidenceUntilSameFilePassesAgain() {
        success(loadSkill(), "ok");
        validate("--input /workspace/work/a.json");
        assertFalse(allowed(publish(Map.of("data", Map.of(REF, "work/b.json")))));
        var denial = lastResult(state.getContext());
        assertEquals(ToolResultState.DENIED, denial.getState());
        assertEquals("artifact_not_validated", json(denial).get("code").asText());
        assertTrue(json(denial).get("action_required").asText().contains("work/b.json"));
        verify(journal).persistEvents(eq("session"), eq("run"), argThat(events ->
                "SANDBOX_SCRIPT_GUARD_BLOCKED".equals(events.get(0).type())));
        assertTrue(allowed(publish(Map.of(REF, ROOT + "/work/a.json"))));
        assertTrue(allowed(publish(Map.of(REF, "a.json", "data", Map.of(REF, "b.json")))));
        assertTrue(allowed(publish(Map.of(REF, "../bad.json"))));
        success(call("edit_file", Map.of("path", "work/b.json")), "ok");
        assertTrue(allowed(publish(Map.of(REF, "a.json"))));
        success(call("write_file", Map.of("path", ROOT + "/work/a.json")), "ok");
        assertFalse(allowed(publish(Map.of(REF, "work/a.json"))));
        assertEquals("official_validation_script_required", json(lastResult(state.getContext())).get("code").asText());
        validate("--input=" + ROOT + "/work/a.json");
        assertTrue(allowed(publish(Map.of(REF, "/workspace/work/a.json"))));
    }

    @Test
    void auxiliaryJsonArgumentsAreNotValidationTargets() {
        success(loadSkill(), "ok");
        validate("--schema work/schema.json --input work/a.json --output=work/b.json > work/report.json");
        assertEquals("work/a.json",
                SandboxScriptPolicy.findUniqueValidatedWorkJson(ROOT, SCRIPTS, state, 0).orElseThrow());
        assertFalse(allowed(publish(Map.of(REF, "b.json"))));
        assertEquals("artifact_not_validated", json(lastResult(state.getContext())).get("code").asText());
    }

    @Test
    void latestValidTargetSurvivesEditsToADifferentFile() {
        success(loadSkill(), "ok");
        validate("work/b.json");
        validate("work/a.json");
        assertFalse(allowed(publish(Map.of(REF, "b.json"))));
        success(call("edit_file", Map.of("path", "work/a.json")), "ok");
        assertTrue(allowed(publish(Map.of(REF, "b.json"))));
        assertFalse(allowed(publish(Map.of(REF, "a.json"))));
        assertEquals("work/b.json",
                SandboxScriptPolicy.findUniqueValidatedWorkJson(ROOT, SCRIPTS, state, 0).orElseThrow());
        workflow.transition("last", state);
        assertTrue(guard.permitsValidation(call("execute", Map.of("command", COMMAND + "work/a.json")),
                state, workflow));
        assertFalse(guard.permitsValidation(call("execute", Map.of("command", COMMAND + "work/b.json")),
                state, workflow));
    }

    @Test
    void requiresCommonTargetAcrossLoadedScriptsAndHonorsStageBoundary() {
        var scripts = Map.of("alpha", List.of(SCRIPT, "scripts/validate2.py"));
        success(loadSkill(), "ok");
        validate("work/a.json");
        validate("work/b.json");
        assertTrue(SandboxScriptPolicy.findUniqueValidatedWorkJson(ROOT, scripts, state, 0).isEmpty());
        success(call("execute", Map.of("command", "python3 skills/alpha/scripts/validate2.py work/a.json")),
                "Exit code: 0");
        assertEquals("work/a.json",
                SandboxScriptPolicy.findUniqueValidatedWorkJson(ROOT, scripts, state, 0).orElseThrow());
        assertTrue(SandboxScriptPolicy.findUniqueValidatedWorkJson(ROOT, scripts, state, 2).isEmpty());
        success(call("edit_file", Map.of("path", "/workspace/work/a.json")), "ok");
        assertTrue(SandboxScriptPolicy.findUniqueValidatedWorkJson(ROOT, scripts, state, 0).isEmpty());
        assertEquals("work/b.json",
                SandboxScriptPolicy.findUniqueValidatedWorkJson(ROOT, SCRIPTS, state, 0).orElseThrow());
    }

    @Test
    void harnessWritesAndValidatesOnceThenHandsOffAndReadsAllPages() throws Exception {
        String validator = """
                import json, sys
                with open(sys.argv[1], encoding="utf-8") as stream:
                    assert len(json.load(stream)["items"]) == 9500
                """;
        Path script = temp.resolve("skills/alpha/" + SCRIPT);
        Files.createDirectories(script.getParent());
        Files.writeString(script, validator);
        var config = mock(RuntimeConfigurationRepository.class);
        var skill = new SkillPackage("alpha", "v1", 1, "alpha", "test", "capability", SCRIPT, "version",
                List.of(new SkillAsset(SCRIPT, validator, "")));
        when(config.findPinnedSkills("session")).thenReturn(List.of(skill));
        var toolkit = new Toolkit();
        toolkit.registerAgentTool(new LoadPinnedSkillTool(new SessionPinnedSkillRepository(config), ROOT));
        toolkit.registerAgentTool(new WorkspaceTool("write_file"));
        toolkit.registerAgentTool(new WorkspaceTool("execute"));
        toolkit.registerAgentTool(new PublishStageResultTool());
        toolkit.registerAgentTool(new UpdateStageTool());
        toolkit.registerAgentTool(new ReadStageResultTool());
        var model = new ScriptedModel();
        AgentState saved;
        try (var agent = HarnessAgent.builder().name("fixture").agentId("fixture").sysPrompt("rules")
                .model(model).maxIters(15).toolkit(toolkit).stateStore(AgentScopeRuntime.workflowStore(state))
                .enablePendingToolRecovery(false).disableDynamicSkills().disableDefaultWorkspaceSkills()
                .disableMemoryTools().disableMemoryHooks().disableTranscript().disableSessionPersistence()
                .disableWorkspaceContext().disableAtPathExpansion().disableToolsConfig().disableFilesystemTools()
                .disableShellTool().disableSubagents().disableDynamicSubagents().disableCompaction()
                .disableToolResultEviction().middleware(new WorkflowGateMiddleware(guard)).middleware(guard)
                .middleware(new StageContextMiddleware(1)).build()) {
            agent.streamEvents(List.of(Msg.builder().name("user").role(MsgRole.USER).textContent("go").build()),
                    context).blockLast();
            saved = agent.getDelegate().getAgentState(context);
        }
        var calls = ToolBatchSupport.successes(saved, 0);
        for (String name : List.of("write_file", "execute", "PublishStageResult", "UpdateStage")) {
            assertEquals(1, calls.stream().filter(s -> name.equals(s.call().getName())).count());
        }
        var publication = StagePublication.accepted(saved.getContext(), mapper).get(0);
        assertEquals(BODY, publication.input().get("content_markdown"));
        assertFalse(publication.input().containsKey("data"));
        assertEquals("last", workflow.state().getCurrentStage());
        assertEquals(FILE, model.handoff.get(REF).asText());
        assertEquals(ROOT + "/" + FILE, model.handoff.get("artifact_container_path").asText());
        assertEquals(publication.artifactSha256(), model.handoff.get("artifact_sha256").asText());
        assertTrue(model.handoff.get("data_truncated").asBoolean());
        var persisted = persisted();
        assertEquals(persisted.data().toString(), model.fullData.toString());
        assertEquals(9500, persisted.data().get("items").asText().length());
        assertEquals(3, calls.stream().filter(s -> "ReadStageResult".equals(s.call().getName())).count());
    }

    /** 仅在临时工作目录中写文件和执行测试绑定包内的固定脚本，保留真实退出码。 */
    private final class WorkspaceTool extends ToolBase {
        WorkspaceTool(String name) {
            super(ToolBase.builder().name(name).description("fixture")
                    .inputSchema(Map.of("type", "object", "properties", Map.of())));
        }

        @Override
        public Mono<ToolResultBlock> callAsync(ToolCallParam parameter) {
            return Mono.fromCallable(() -> {
                String text;
                if ("write_file".equals(getName())) {
                    assertEquals(FILE, parameter.getInput().get("path"));
                    Files.writeString(temp.resolve(FILE), parameter.getInput().get("content").toString());
                    text = "ok";
                } else {
                    assertEquals(COMMAND + FILE, parameter.getInput().get("command"));
                    var process = new ProcessBuilder("python3", "skills/alpha/" + SCRIPT, FILE)
                            .directory(temp.toFile()).start();
                    text = "Exit code: " + process.waitFor();
                }
                return ToolResultBlock.text(text).withIdAndName(parameter.getToolUseBlock().getId(), getName())
                        .withState(ToolResultState.SUCCESS);
            });
        }
    }

    @Test
    void hydratesLargeJsonPastTextLimitAndDegradesOverMediumTextSafetyThreshold() throws Exception {
        String largePayload = "{\"blob\":\"" + "a".repeat(150_000) + "\"}";
        Path path = Files.writeString(temp.resolve(FILE), largePayload);
        var large = StageArtifactResolver.resolveAndRead(work, ROOT, FILE, mapper);
        String hydrated = StageArtifactResolver.hydrateMarkdown(BODY, large);
        assertTrue(hydrated.contains("```json\n"));
        assertTrue(hydrated.contains("a".repeat(150_000)));

        String hugePayload = "{\"blob\":\"" + "b".repeat(StageArtifactResolver.MAX_HYDRATED_MARKDOWN_UTF8_BYTES + 16)
                + "\"}";
        Files.writeString(path, hugePayload);
        var huge = StageArtifactResolver.resolveAndRead(work, ROOT, FILE, mapper);
        String degraded = StageArtifactResolver.hydrateMarkdown(BODY, huge);
        assertTrue(degraded.startsWith(BODY));
        assertTrue(degraded.contains(FILE));
        assertTrue(degraded.contains(huge.sha256()));
        assertFalse(degraded.contains("```json\n"));
    }

    @Test
    void publishCheckpointClosesCurrentToolResultWithoutMutatingLiveState() throws Exception {
        Files.writeString(temp.resolve(FILE), "{\"ok\":true}");
        var request = publish(Map.of(REF, FILE));
        state.contextMutable().add(Msg.builder().name("fixture").role(MsgRole.ASSISTANT).content(request).build());
        int liveSizeBefore = state.getContext().size();

        var result = invoke(new PublishStageResultTool(), request);
        assertEquals(ToolResultState.SUCCESS, result.getState());
        assertEquals(liveSizeBefore, state.getContext().size());

        var encodedState = ArgumentCaptor.forClass(JsonNode.class);
        verify(journal).persistStageResult(any(), eq("session"), eq("run"), eq("first"), any(), any(),
                eq("摘要"), any(), any(), encodedState.capture(), any());
        AgentState saved = codec.decode(encodedState.getValue(), "session");
        var savedResults = saved.getContext().stream()
                .flatMap(msg -> msg.getContentBlocks(ToolResultBlock.class).stream())
                .toList();
        assertEquals(1, savedResults.size());
        assertEquals(request.getId(), savedResults.get(0).getId());
        assertEquals(ToolResultState.SUCCESS, savedResults.get(0).getState());
    }

    /** 下游从真实模型请求的交接摘要取结果 ID，再跟随工具返回的分页偏移。 */
    private final class ScriptedModel implements Model {
        private final StringBuilder fullData = new StringBuilder();
        private JsonNode handoff;
        private int turn;

        @Override
        public String getModelName() {
            return "scripted";
        }

        @Override
        public Flux<ChatResponse> stream(List<Msg> messages, List<ToolSchema> tools, GenerateOptions options) {
            ContentBlock next = switch (turn++) {
                case 0 -> loadSkill();
                case 1 -> call("write_file", Map.of("path", FILE, "content",
                        "{\"items\":\"" + "x".repeat(9500) + "\"}"));
                case 2 -> call("execute", Map.of("command", COMMAND + FILE));
                case 3 -> publish(Map.of(REF, FILE));
                case 4 -> call("UpdateStage", Map.of("stage_code", "last", "stage_name", "last"));
                default -> nextPage(json(lastResult(messages)));
            };
            return Flux.just(ChatResponse.builder().id("turn-" + turn).content(List.of(next)).build());
        }

        private ContentBlock nextPage(JsonNode result) {
            if (handoff == null) {
                handoff = result.get("previous_stage_results").get(0);
            } else {
                fullData.append(result.get("text").asText());
                if (result.get("next_offset").isNull()) {
                    return TextBlock.builder().text("done").build();
                }
            }
            return call("ReadStageResult", Map.of("stage_result_id", handoff.get("stage_result_id").asText(),
                    "field", "data", "offset", result.path("next_offset").asInt(0)));
        }
    }
}
