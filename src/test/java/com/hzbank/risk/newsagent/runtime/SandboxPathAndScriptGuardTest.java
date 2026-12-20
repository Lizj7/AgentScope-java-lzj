package com.hzbank.risk.newsagent.runtime;

import com.alibaba.opensandbox.sandbox.Sandbox;
import com.alibaba.opensandbox.sandbox.domain.models.execd.executions.Execution;
import com.alibaba.opensandbox.sandbox.domain.models.execd.executions.ExecutionLogs;
import com.alibaba.opensandbox.sandbox.domain.models.execd.executions.OutputMessage;
import com.alibaba.opensandbox.sandbox.domain.models.execd.executions.RunCommandRequest;
import com.alibaba.opensandbox.sandbox.domain.services.Commands;
import com.alibaba.opensandbox.sandbox.domain.services.Filesystem;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ObjectNode;
import com.hzbank.risk.newsagent.config.platform.PlatformProperties;
import com.hzbank.risk.newsagent.config.platform.SandboxProperties;
import com.hzbank.risk.newsagent.repository.platform.RuntimeConfigurationRepository;
import com.hzbank.risk.newsagent.runtime.RuntimeModels.AgentDefinition;
import com.hzbank.risk.newsagent.runtime.RuntimeModels.RuntimeCheckpoint;
import com.hzbank.risk.newsagent.runtime.RuntimeModels.SkillAsset;
import com.hzbank.risk.newsagent.runtime.RuntimeModels.SkillPackage;
import com.hzbank.risk.newsagent.service.platform.RuntimeJournalService;
import com.hzbank.risk.newsagent.service.sandbox.opensandbox.OpenSandboxClient;
import com.hzbank.risk.newsagent.service.sandbox.opensandbox.OpenSandboxSandbox;
import com.hzbank.risk.newsagent.service.sandbox.opensandbox.OpenSandboxState;
import com.hzbank.risk.newsagent.service.sandbox.opensandbox.SandboxWorkspacePathResolver;
import com.hzbank.risk.newsagent.service.sandbox.opensandbox.VolumeMount;
import com.hzbank.risk.newsagent.workflow.platform.WorkflowGuard;
import com.hzbank.risk.newsagent.workflow.platform.WorkflowManifestValidator;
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
import io.agentscope.core.model.ChatResponse;
import io.agentscope.core.model.GenerateOptions;
import io.agentscope.core.model.Model;
import io.agentscope.core.model.ToolSchema;
import io.agentscope.core.state.AgentState;
import io.agentscope.core.tool.ToolBase;
import io.agentscope.core.tool.ToolCallParam;
import io.agentscope.core.tool.Toolkit;
import io.agentscope.harness.agent.HarnessAgent;
import io.agentscope.harness.agent.sandbox.WorkspaceSpec;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.test.util.ReflectionTestUtils;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.function.Function;
import java.util.stream.Collectors;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.argThat;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.atLeastOnce;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

class SandboxPathAndScriptGuardTest {
    private static final String ROOT = "/nas/task";
    private static final String SCRIPT = "scripts/validate_output.py";
    private static final String OFFICIAL = ROOT + "/skills/alpha/" + SCRIPT;
    private static final Map<String, List<String>> SCRIPTS = Map.of("alpha", List.of(SCRIPT));
    private final ObjectMapper mapper = new ObjectMapper();
    private final RuntimeStateCodec codec = new RuntimeStateCodec(mapper);
    private final RuntimeJournalService journal = mock(RuntimeJournalService.class);
    private final RuntimeConfigurationRepository config = mock(RuntimeConfigurationRepository.class);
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
                  exit_requires: {stage_output: true}
            ---
            """), null);
    private final RuntimeContext context = RuntimeContext.builder().sessionId("session").userId("platform")
            .agentState(state).put(RuntimeExecutionContext.class, new RuntimeExecutionContext(
                    "session", "run", workflow, codec, journal, mapper, codec.emptyEnvelope())).build();
    private final SandboxScriptGuardMiddleware guard = new SandboxScriptGuardMiddleware(ROOT, SCRIPTS);

    @TempDir
    Path temp;

    @Test
    void rootsMountsAndTokenBoundaries() {
        assertEquals("/home/app/nas-data/workspace", SandboxWorkspacePathResolver.normalizeWorkspaceRoot(" "));
        assertEquals("/", SandboxWorkspacePathResolver.normalizeWorkspaceRoot("///"));
        assertEquals(ROOT, SandboxWorkspacePathResolver.normalizeWorkspaceRoot(" /nas/task/// "));
        for (String invalid : List.of("work", "/tmp/../task", "/tmp\0")) {
            assertThrows(IllegalArgumentException.class,
                    () -> SandboxWorkspacePathResolver.normalizeWorkspaceRoot(invalid));
        }
        var task = new VolumeMount();
        task.setMountPath(ROOT + "/");
        var other = new VolumeMount();
        other.setMountPath("/elsewhere");
        other.setReadOnly(true);
        SandboxWorkspacePathResolver.validateTaskMountAlignment(ROOT, List.of(task, other));
        var mismatch = assertThrows(IllegalStateException.class,
                () -> SandboxWorkspacePathResolver.validateTaskMountAlignment("/wrong", List.of(task, other)));
        assertTrue(mismatch.getMessage().contains("workspaceRoot=/wrong"));
        assertTrue(mismatch.getMessage().contains("mountPath=" + ROOT));
        task.setName("TASK-WORKSPACE");
        other.setReadOnly(false);
        SandboxWorkspacePathResolver.validateTaskMountAlignment(ROOT, List.of(other, task));
        assertThrows(IllegalStateException.class,
                () -> SandboxWorkspacePathResolver.validateTaskMountAlignment("/elsewhere", List.of(other, task)));
        String protectedText = " /my/workspace/x /workspace-foo /workspace.txt x/workspace /workspace_1";
        assertEquals("(/nas/task) /nas/task/work" + protectedText,
                SandboxWorkspacePathResolver.renderSkillMarkdown("(/workspace) /workspace/work" + protectedText, ROOT));
        assertEquals(ROOT, SandboxWorkspacePathResolver.remapLegacyWorkspacePath("/workspace", ROOT));
        assertEquals(ROOT + "/x", SandboxWorkspacePathResolver.remapLegacyWorkspacePath("/workspace/x", ROOT));
        assertEquals("/my/workspace/a", SandboxWorkspacePathResolver.remapLegacyWorkspacePath("/my/workspace/a", ROOT));
        String shell = "/workspace/a '/workspace' \"/workspace/b\" a=/workspace:/workspace/c";
        assertEquals(shell.replace("/workspace", ROOT) + protectedText + " ,/workspace",
                SandboxWorkspacePathResolver.remapLegacyWorkspaceInCommand(
                        shell + protectedText + " ,/workspace", ROOT));
        assertEquals(shell, SandboxWorkspacePathResolver.remapLegacyWorkspaceInCommand(shell, "/workspace"));
    }

    private SkillPackage skill(String name, String body, SkillAsset... assets) {
        return new SkillPackage(name, "v1", 1, name, "test", "flow".equals(name) ? "orchestrator" : "capability",
                body, "version", List.of(assets));
    }

    private AgentDefinition definition(SkillPackage... skills) {
        return new AgentDefinition("agent", "agent", "base", "model", 0.0, 10, List.of(skills), List.of());
    }

    private AgentScopeRuntime runtime(SandboxProperties props, McpClientFactory factory) {
        var platform = mock(PlatformProperties.class);
        when(platform.isModelConfigured()).thenReturn(true);
        var materializer = new SkillPackageMaterializer(mapper);
        ReflectionTestUtils.setField(materializer, "workspaceRoot", temp.toString());
        return new AgentScopeRuntime(platform, props, config, materializer, new SessionPinnedSkillRepository(config),
                factory, codec, journal, null, mapper,
                new com.hzbank.risk.newsagent.runtime.async.AsyncServiceJobRegistry(
                        java.util.List.of(), java.util.List.of()));
    }

    @Test
    void rendersDocumentsOnlyAndPreservesChecksum() {
        var asset = new SkillAsset(SCRIPT, "print('/workspace')", "");
        var alpha = skill("alpha", "read /workspace/work", asset);
        var flow = skill("flow", "run /workspace/skills/alpha/" + SCRIPT);
        var materializer = new SkillPackageMaterializer(mapper);
        String checksum = materializer.packageChecksum(alpha);
        when(config.findPinnedSkills("session")).thenReturn(List.of(alpha));
        var repo = new SessionPinnedSkillRepository(config);
        var tool = new LoadPinnedSkillTool(repo, ROOT);
        assertTrue(loadText(tool, "SKILL.md").contains("read /nas/task/work"));
        assertTrue(loadText(tool, SCRIPT).contains("print('/workspace')"));
        assertTrue(loadText(new LoadPinnedSkillTool(repo), "SKILL.md").contains("read /workspace/work"));
        var props = new SandboxProperties();
        props.setWorkspaceRoot(ROOT + "///");
        String prompt = runtime(props, null).buildSystemPrompt(definition(flow, alpha), null, "s", "r", false, true);
        assertTrue(prompt.substring(0, prompt.indexOf("</runtime-context>")).contains(OFFICIAL));
        assertTrue(prompt.contains("run " + OFFICIAL));
        assertEquals("read /workspace/work", alpha.markdown());
        assertEquals(checksum, materializer.packageChecksum(alpha));
    }

    private String loadText(LoadPinnedSkillTool tool, String path) {
        var call = call("load", LoadPinnedSkillTool.TOOL_NAME, Map.of("skillId", "alpha", "path", path));
        return text(tool.callAsync(ToolCallParam.builder().runtimeContext(context)
                .toolUseBlock(call).input(call.getInput()).build()).block());
    }

    @Test
    void checksPackageDiskAndExplicitCrossSkillReferences() throws Exception {
        String body = "scripts/validate_output.py. references/ assets/*.png scripts/<id>.py references/... "
                + "assets/{name} references/template-0x-demo.md [scripts/check_output.py]";
        var alpha = skill("alpha", body, new SkillAsset(SCRIPT, "ok", ""),
                new SkillAsset("scripts/check_output.py", "ok", ""), new SkillAsset("scripts/process.py", "ok", ""),
                new SkillAsset("scripts/ValidateOther.py", "ok", ""), new SkillAsset("assets/validate.py", "ok", ""));
        var flow = skill("flow", "/workspace/skills/alpha/" + SCRIPT + "，" + ROOT + "/skills/alpha/" + SCRIPT);
        var skills = List.of(flow, alpha);
        var materializer = new SkillPackageMaterializer(mapper);
        ReflectionTestUtils.setField(materializer, "workspaceRoot", temp.toString());
        Path dir = materializer.materializeRun("c", "s", null, skills).get(0).getParent();
        SkillAssetIntegrityValidator.validateOrThrow(skills, dir, ROOT);
        assertEquals(List.of("skills/.snapshot.json", "skills/alpha/" + SCRIPT,
                "skills/alpha/scripts/check_output.py", "skills/alpha/scripts/process.py",
                "skills/alpha/scripts/ValidateOther.py"),
                SkillAssetIntegrityValidator.collectContainerProbeFiles(skills));
        var scripts = SkillAssetIntegrityValidator.collectOfficialValidationScripts(skills);
        assertEquals(Map.of("alpha", List.of(SCRIPT, "scripts/check_output.py", "scripts/ValidateOther.py")), scripts);
        assertThrows(UnsupportedOperationException.class, () -> scripts.get("alpha").clear());
        assertThrows(UnsupportedOperationException.class, scripts::clear);
        Files.writeString(dir.resolve("alpha/" + SCRIPT), "");
        assertTrue(SkillAssetIntegrityValidator.validate(skills, dir, ROOT).get(0).contains("宿主机"));
        var errors = assertThrows(IllegalStateException.class, () -> SkillAssetIntegrityValidator.validateOrThrow(
                List.of(flow, skill("alpha", "assets/a.txt " + ROOT + "/skills/other/scripts/demo.sh",
                        new SkillAsset("assets/a.txt", "", ""))), null, ROOT));
        assertTrue(errors.getMessage().contains("alpha -> " + SCRIPT));
        assertTrue(errors.getMessage().contains("alpha -> assets/a.txt"));
        assertTrue(errors.getMessage().contains("other -> scripts/demo.sh"));
    }

    @Test
    void auditsBeforeMcpEvenWhenAuditStoreFails() {
        var props = new SandboxProperties();
        assertTrue(props.isStrictAssetCheck() && props.isEnforceOfficialValidationScript());
        props.setEnabled(true);
        var factory = mock(McpClientFactory.class);
        var binding = mapper.createObjectNode();
        when(config.findPinnedAgent("agent", binding)).thenReturn(definition(skill("flow", SCRIPT)));
        doThrow(new IllegalStateException("audit")).when(journal).persistEvents(any(), any(), any());
        var checkpoint = new RuntimeCheckpoint("session", "run", "agent", "conv", null, "go",
                codec.emptyEnvelope(), null, null, binding, null);
        var failure = assertThrows(IllegalStateException.class,
                () -> runtime(props, factory).registeringExecute(checkpoint, agent -> {}));
        assertTrue(failure.getMessage().contains("flow -> " + SCRIPT));
        verify(journal).persistEvents(eq("session"), eq("run"),
                argThat(events -> events.get(0).type().equals("SKILL_ASSET_CHECK_FAILED")));
        verifyNoInteractions(factory);
    }

    @Test
    void replaysProbeAndRunsQuotedChecksAgainstTemporaryWorkspace() throws Exception {
        var props = new SandboxProperties();
        Path root = temp.resolve("quoted ' directory");
        props.setWorkspaceRoot(root + "///");
        List<String> files = List.of("skills/.snapshot.json", "skills/alpha/" + SCRIPT, "skills/alpha/a'b");
        var options = runtime(props, null).buildSandboxFilesystemSpec(
                temp, "task", "s", "c", null, "agent", files, true).getOptions();
        var client = new OpenSandboxClient();
        var created = (OpenSandboxSandbox) client.create(null, null, options);
        var restored = (OpenSandboxState) client.deserializeState(client.serializeState(created.getSandboxState()));
        assertEquals(files, restored.getRequiredWorkspaceFiles());
        assertTrue(restored.isVerifyMountedWorkspace());
        var legacy = (ObjectNode) mapper.readTree(client.serializeState(created.getSandboxState()));
        legacy.remove(List.of("requiredWorkspaceFiles", "verifyMountedWorkspace"));
        var old = (OpenSandboxState) client.deserializeState(legacy.toString());
        assertFalse(old.isVerifyMountedWorkspace());
        assertTrue(old.getRequiredWorkspaceFiles().isEmpty());
        var sandbox = new OpenSandboxSandbox(restored);
        Sandbox handle = mock(Sandbox.class);
        Commands commands = mock(Commands.class);
        when(handle.commands()).thenReturn(commands);
        ReflectionTestUtils.setField(sandbox, "handle", handle);
        when(commands.run(any(RunCommandRequest.class))).thenAnswer(invocation -> {
            RunCommandRequest request = invocation.getArgument(0);
            assertEquals(root.toString(), request.getWorkingDirectory());
            Process process = new ProcessBuilder("/bin/sh", "-c", request.getCommand())
                    .redirectErrorStream(true).start();
            String stdout = new String(process.getInputStream().readAllBytes());
            var logs = new ExecutionLogs(List.of(new OutputMessage(stdout, 0L, false)), List.of());
            return new Execution("probe", 0L, List.of(), null, null, process.waitFor(), logs);
        });
        var failure = assertThrows(IllegalStateException.class,
                () -> ReflectionTestUtils.invokeMethod(sandbox, "doSetupWorkspace"));
        for (String file : files) {
            assertTrue(failure.getMessage().contains(root.resolve(file).toString()));
            Files.createDirectories(root.resolve(file).getParent());
            Files.writeString(root.resolve(file), "ok");
        }
        ReflectionTestUtils.invokeMethod(sandbox, "doSetupWorkspace");
        assertTrue(Files.isWritable(root.resolve("work")));
        for (String invalid : List.of("/etc/file", "../secret", "bad\0path")) {
            restored.setRequiredWorkspaceFiles(List.of(invalid));
            assertThrows(IllegalArgumentException.class,
                    () -> ReflectionTestUtils.invokeMethod(sandbox, "doSetupWorkspace"));
        }
    }

    @Test
    void remapsActualFileAndCommandRequests() throws Exception {
        var sandboxState = new OpenSandboxState();
        sandboxState.setWorkspaceRoot(ROOT);
        sandboxState.setWorkspaceSpec(new WorkspaceSpec());
        var sandbox = new OpenSandboxSandbox(sandboxState);
        Sandbox handle = mock(Sandbox.class);
        Filesystem files = mock(Filesystem.class);
        Commands commands = mock(Commands.class);
        when(handle.files()).thenReturn(files);
        when(handle.commands()).thenReturn(commands);
        when(commands.run(any(RunCommandRequest.class))).thenReturn(new Execution());
        ReflectionTestUtils.setField(sandbox, "handle", handle);
        sandbox.uploadFile("/workspace/a", new byte[]{1});
        sandbox.downloadFile("/workspace/b");
        ReflectionTestUtils.invokeMethod(sandbox, "execRaw", "cat /workspace/a", 30);
        verify(files).writeFile(argThat(entry -> entry.getPath().equals(ROOT + "/a")));
        verify(files).readByteArray(ROOT + "/b");
        verify(commands).run(argThat((RunCommandRequest request) -> request.getCommand().equals("cat " + ROOT + "/a")));
    }

    private ToolUseBlock call(String id, String name, Map<String, Object> args) {
        return ToolUseBlock.builder().id(id).name(name).input(args)
                .content(mapper.valueToTree(args).toString()).build();
    }

    private ToolUseBlock execute(String id, String command) {
        return call(id, "execute", Map.of("command", command));
    }

    private ToolUseBlock publish(String id, String stage) {
        return call(id, "PublishStageResult", Map.of("stage_code", stage, "stage_name", stage,
                "summary", "summary", "content_markdown", "body"));
    }

    private ToolUseBlock load(String id, String skill) {
        return call(id, LoadPinnedSkillTool.TOOL_NAME, Map.of("skillId", skill, "path", "SKILL.md"));
    }

    private String text(ToolResultBlock result) {
        return ((TextBlock) result.getOutput().get(0)).getText();
    }

    private List<ToolUseBlock> allowed(SandboxScriptGuardMiddleware middleware, ToolUseBlock... calls) {
        var agent = mock(Agent.class);
        when(agent.getName()).thenReturn("fixture");
        var allowed = new ArrayList<ToolUseBlock>();
        var dispatches = new AtomicInteger();
        middleware.onActing(agent, context, new ActingInput(List.of(calls)), input -> {
            assertEquals(1, dispatches.incrementAndGet());
            allowed.addAll(input.toolCalls());
            return Flux.empty();
        }).blockLast();
        return allowed;
    }

    private Map<String, ToolResultBlock> results(AgentState saved) {
        return saved.getContext().stream().flatMap(msg -> msg.getContentBlocks(ToolResultBlock.class).stream())
                .collect(Collectors.toMap(ToolResultBlock::getId, Function.identity()));
    }

    private void assertDenied(ToolResultBlock result, String code) throws Exception {
        assertEquals(ToolResultState.DENIED, result.getState());
        var json = mapper.readTree(text(result));
        assertFalse(json.path("accepted").asBoolean(true));
        assertTrue(json.path("blocked_by_script_guard").asBoolean());
        assertEquals(code, json.path("code").asText());
        assertTrue(json.path("official_scripts").isArray());
        assertFalse(json.path("action_required").asText().isBlank());
    }

    @ParameterizedTest
    @ValueSource(strings = {"echo bad > skills/alpha/a", "cat a >> '/workspace/skills/a'",
            "tee /nas/task/skills/a", "rm -rf work/../skills", "mv skills/a work/a", "cp a skills/a",
            "sed -i 's/x/y/' skills/a", "chmod +x ./skills/a", "python3 -c \"open('skills/a', 'w')\"",
            "cp work/file skills/a > work/log", "cd skills && rm alpha/a",
            "python3 - <<'PY'\nopen('/workspace/skills/a','wb')\nPY"})
    void rejectsSkillMutation(String command) throws Exception {
        assertTrue(allowed(guard, execute("bad", command)).isEmpty());
        assertDenied(results(state).get("bad"), "skill_directory_read_only");
    }

    @Test
    void protectsSkillsEvenWithoutValidatorsAndAllowsNormalReads() throws Exception {
        var free = new SandboxScriptGuardMiddleware(ROOT, Map.of());
        var process = call("process", "write_file", Map.of("path", "work/process_data.py"));
        var selfCheck = call("check", "edit_file", Map.of("path", "/tmp/check_output.py"));
        var run = execute("run", "python3 /tmp/check_output.py");
        var read = execute("read", "cat skills/alpha/" + SCRIPT);
        var copy = execute("copy", "cp skills/alpha/" + SCRIPT + " work/process_data.py");
        var normal = execute("processCmd", "python3 work/process_data.py");
        var inspect = execute("inspect", "python3 -c \"print(open('skills/alpha/" + SCRIPT + "').read())\"");
        assertEquals(List.of(inspect), allowed(guard, inspect));
        var write = call("write", "write_file", Map.of("path", "/workspace/work/../skills/alpha/" + SCRIPT));
        var edit = call("edit", "edit_file", Map.of("path", "work/../skills/a"));
        assertEquals(List.of(process, selfCheck, run), allowed(free, write, edit, process, selfCheck, run));
        assertDenied(results(state).get("write"), "skill_directory_read_only");
        assertDenied(results(state).get("edit"), "skill_directory_read_only");
        assertEquals(List.of(read, copy, process, normal), allowed(guard, read, copy, selfCheck, process, normal));
        assertDenied(results(state).get("check"), "substitute_validation_script_forbidden");
    }

    @ParameterizedTest
    @ValueSource(strings = {"python3 work/validate*.py", "python /tmp/check_output.py", "./work/verify_output.py",
            "python3 -c 'import jsonschema'", "python3 - <<'PY'\nvalidate(output)\nPY", "cat > work/schema_check.py"})
    void deniesSubstitutionOnlyWhenOfficialValidatorsExist(String command) throws Exception {
        var call = execute("bad", command);
        assertEquals(List.of(call), allowed(new SandboxScriptGuardMiddleware(ROOT, Map.of()), call));
        assertTrue(allowed(guard, call).isEmpty());
        var result = results(state).get("bad");
        assertDenied(result, "substitute_validation_script_forbidden");
        assertTrue(text(result).contains(OFFICIAL));
    }

    private void receipt(ToolUseBlock call, String output) {
        state.contextMutable().add(Msg.builder().role(MsgRole.ASSISTANT).name("fixture").content(call).build());
        success(call, output);
    }

    private void success(ToolUseBlock call, String output) {
        var result = ToolResultBlock.text(output).withIdAndName(call.getId(), call.getName())
                .withState(ToolResultState.SUCCESS);
        state.contextMutable().add(Msg.builder().role(MsgRole.TOOL).name("fixture").content(result).build());
    }

    @Test
    void scopesEvidenceToStageAndPairsLoadAcrossTransitionBoundary() throws Exception {
        receipt(execute("old", "python3 " + OFFICIAL), "Exit code: 0");
        var load = load("parallel", "alpha_database:v1");
        var update = call("update", "UpdateStage", Map.of("stage_code", "last", "stage_name", "last"));
        state.contextMutable().add(Msg.builder().role(MsgRole.ASSISTANT).name("fixture")
                .content(List.of(update, load)).build());
        workflow.recordStageOutput("first");
        workflow.transition("last", state);
        success(update, "ok");
        success(load, "ok");
        receipt(execute("echo", "echo python3 " + OFFICIAL), "Exit code: 0");
        receipt(execute("error", "python3 " + OFFICIAL), "Error: failed\nExit code: 0");
        receipt(execute("masked", "python3 " + OFFICIAL + " || true"), "Exit code: 0");
        receipt(execute("fail", "python3 " + OFFICIAL), "Exit code: 10\nExit code: 0");
        assertTrue(allowed(guard, publish("denied", "last")).isEmpty());
        assertDenied(results(state).get("denied"), "official_validation_script_required");
        receipt(execute("ok", "python3 skills/alpha/" + SCRIPT + " 2>&1"), "Exit code: 0\nOK");
        var publish = publish("accepted", "last");
        assertEquals(List.of(publish), allowed(guard, publish));
        var write = call("write", "edit_file", Map.of("path", "work/dir/x.json"));
        assertEquals(List.of(write), allowed(guard, write, publish));
    }

    @Test
    void requiresAllLoadedScriptsAndAllowsStagesWithoutThem() {
        var multiple = new SandboxScriptGuardMiddleware(ROOT, Map.of("alpha", List.of(SCRIPT, "scripts/validate2.py")));
        var publish = publish("p", "first");
        receipt(load("plain", "plain"), "loaded");
        assertEquals(List.of(publish), allowed(multiple, publish));
        receipt(load("load", "alpha"), "loaded");
        receipt(execute("one", "python3 " + OFFICIAL), "Exit code: 0");
        assertTrue(allowed(multiple, publish).isEmpty());
        receipt(execute("two", "python3 /workspace/skills/alpha/scripts/validate2.py"), "Exit code: 0");
        assertEquals(List.of(publish), allowed(multiple, publish));
    }

    @Test
    void decodesJsonWrappedSdkOutputsAndPreservesErrorAndNonJsonStrings() throws Exception {
        assertEquals("\"a\" b \"c\"", ToolBatchSupport.unwrapJsonString("\"a\" b \"c\""));
        assertEquals("{\"k\":\"v\"}", ToolBatchSupport.unwrapJsonString("{\"k\":\"v\"}"));
        assertEquals("Exit code: 0\n\nOK", ToolBatchSupport.unwrapJsonString("\"Exit code: 0\\n\\nOK\""));
        receipt(load("loadJson", "alpha"), "loaded");
        receipt(execute("wrappedFail", "python3 " + OFFICIAL + " work/event_analyze_output.json"),
                "\"Exit code: 1\\nExit code: 0\"");
        receipt(execute("wrappedErr", "python3 " + OFFICIAL + " work/event_analyze_output.json"),
                "\"Error: failed\\nExit code: 0\"");
        assertTrue(allowed(guard, publish("blocked", "first")).isEmpty());
        assertDenied(results(state).get("blocked"), "official_validation_script_required");

        String target = "work/event_analyze_output.json";
        receipt(execute("wrappedOk", "python3 " + OFFICIAL + " " + target),
                "\"Exit code: 0\\n\\nOK: /workspace/" + target + "\"");
        var publish = call("okPublish", "PublishStageResult", Map.of(
                "stage_code", "first", "stage_name", "first", "summary", "summary",
                "content_markdown", "body", "artifact_file_ref", target));
        assertEquals(List.of(publish), allowed(guard, publish));

        // 写入失败回执（被 SDK JSON 包装）不得误使既有校验过期。
        receipt(call("failedWrite", "write_file", Map.of("path", target)),
                "\"Error: permission denied\"");
        assertEquals(List.of(publish), allowed(guard, publish));

        // 写入成功回执（被 SDK JSON 包装）应正确使既有校验过期。
        receipt(call("okWrite", "write_file", Map.of("path", target)),
                "\"Written to " + target + "\"");
        assertTrue(allowed(guard, publish("stalePublish", "first")).isEmpty());
        assertDenied(results(state).get("stalePublish"), "official_validation_script_required");
    }

    @Test
    void harnessDispatchesOnceAndRequiresRevalidationAfterJsonEdit() throws Exception {
        when(config.findPinnedSkills("session")).thenReturn(List.of(skill("alpha", "run " + SCRIPT)));
        var toolkit = new Toolkit();
        toolkit.registerAgentTool(new LoadPinnedSkillTool(new SessionPinnedSkillRepository(config), ROOT));
        toolkit.registerAgentTool(new PublishStageResultTool());
        toolkit.registerAgentTool(new UpdateStageTool());
        for (String name : List.of("execute", "edit_file", "write_file")) {
            toolkit.registerAgentTool(new StubTool(name));
        }
        String run = "python3 /workspace/skills/alpha/" + SCRIPT + " work/a.json";
        List<List<ContentBlock>> batches = List.of(
                List.of(load("loaded", "alpha")),
                List.of(call("readonly", "edit_file", Map.of("path", OFFICIAL)),
                        call("fake", "write_file", Map.of("path", "work/validate.py")),
                        execute("sub", "python3 work/validate.py"),
                        call("normal", "write_file", Map.of("path", "work/process_data.py"))),
                List.of(publish("early", "first")),
                List.of(call("premature", "UpdateStage", Map.of("stage_code", "last", "stage_name", "last"))),
                List.of(execute("unrelated", "python3 work/process_data.py"),
                        execute("compound", run + " && echo more"), execute("nonzero", run)),
                List.of(execute("success", run), publish("parallel", "first")),
                List.of(publish("published", "first")),
                List.of(call("changed", "edit_file", Map.of("path", "/workspace/work/a.json"))),
                List.of(publish("stale", "first")),
                List.of(execute("again", "python3 " + OFFICIAL + " work/a.json")),
                List.of(publish("republished", "first")),
                List.of(TextBlock.builder().text("done").build()));
        List<AgentEvent> events;
        AgentState saved;
        try (var agent = HarnessAgent.builder().name("fixture").agentId("fixture").sysPrompt("rules")
                .model(new ScriptedModel(batches)).maxIters(15).toolkit(toolkit)
                .stateStore(AgentScopeRuntime.workflowStore(state))
                .enablePendingToolRecovery(false).disableDynamicSkills().disableDefaultWorkspaceSkills()
                .disableMemoryTools().disableMemoryHooks().disableTranscript().disableSessionPersistence()
                .disableWorkspaceContext().disableAtPathExpansion().disableToolsConfig().disableFilesystemTools()
                .disableShellTool().disableSubagents().disableDynamicSubagents().disableCompaction()
                .disableToolResultEviction().middleware(new WorkflowGateMiddleware(guard)).middleware(guard)
                .middleware(new StageContextMiddleware(500)).build()) {
            events = agent.streamEvents(List.of(Msg.builder().role(MsgRole.USER).name("user").textContent("go")
                    .build()), context).collectList().block();
            saved = agent.getDelegate().getAgentState(context);
        }
        var results = results(saved);
        assertEquals(17, results.size(), results.keySet().toString());
        assertEquals(ToolResultState.ERROR, results.get("premature").getState());
        assertEquals(ToolResultState.DENIED, results.get("unrelated").getState());
        assertEquals(ToolResultState.DENIED, results.get("compound").getState());
        assertEquals("Exit code: 1", text(results.get("nonzero")));
        for (String id : List.of("normal", "loaded", "success", "published", "again", "republished", "changed")) {
            assertEquals(ToolResultState.SUCCESS, results.get(id).getState(), text(results.get(id)));
        }
        assertDenied(results.get("readonly"), "skill_directory_read_only");
        assertDenied(results.get("fake"), "substitute_validation_script_forbidden");
        assertDenied(results.get("sub"), "substitute_validation_script_forbidden");
        for (String id : List.of("early", "parallel", "stale")) {
            assertDenied(results.get(id), "official_validation_script_required");
            assertTrue(text(results.get(id)).contains("python3 " + OFFICIAL));
            assertEquals(1, events.stream().filter(e -> e instanceof ToolResultStartEvent start
                    && id.equals(start.getToolCallId())).count());
            assertEquals(1, events.stream().filter(e -> e instanceof ToolResultTextDeltaEvent delta
                    && id.equals(delta.getToolCallId()) && delta.getDelta().contains("action_required")).count());
            assertEquals(1, events.stream().filter(e -> e instanceof ToolResultEndEvent end
                    && id.equals(end.getToolCallId()) && end.getState() == ToolResultState.DENIED).count());
        }
        verify(journal, atLeastOnce()).persistEvents(eq("session"), eq("run"),
                argThat(list -> list.get(0).type().equals("SANDBOX_SCRIPT_GUARD_BLOCKED")));
    }

    private static final class StubTool extends ToolBase {
        StubTool(String name) {
            super(ToolBase.builder().name(name).description("fixture").readOnly(true)
                    .inputSchema(Map.of("type", "object", "properties", Map.of())));
        }

        @Override
        public Mono<ToolResultBlock> callAsync(ToolCallParam parameter) {
            String id = parameter.getToolUseBlock().getId();
            String text = "nonzero".equals(id) ? "Exit code: 1" : "Exit code: 0";
            return Mono.just(ToolResultBlock.text(text).withIdAndName(id, getName())
                    .withState(ToolResultState.SUCCESS));
        }
    }

    private static final class ScriptedModel implements Model {
        private final List<List<ContentBlock>> batches;
        private int index;

        ScriptedModel(List<List<ContentBlock>> batches) {
            this.batches = batches;
        }

        @Override
        public String getModelName() {
            return "scripted";
        }

        @Override
        public Flux<ChatResponse> stream(List<Msg> messages, List<ToolSchema> tools, GenerateOptions options) {
            return Flux.just(ChatResponse.builder().id("answer-" + index).content(batches.get(index++)).build());
        }
    }
}
