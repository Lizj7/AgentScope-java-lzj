package com.hzbank.risk.newsagent.runtime;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.hzbank.risk.newsagent.common.platform.constant.SkillTypes;
import com.hzbank.risk.newsagent.config.platform.SandboxProperties;
import com.hzbank.risk.newsagent.runtime.RuntimeModels.AgentDefinition;
import com.hzbank.risk.newsagent.runtime.RuntimeModels.SkillPackage;
import com.hzbank.risk.newsagent.service.sandbox.opensandbox.OpenSandboxFilesystemSpec;
import com.hzbank.risk.newsagent.service.sandbox.opensandbox.VolumeMount;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.springframework.test.util.ReflectionTestUtils;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;
import java.util.regex.Pattern;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * 验证 {@link AgentScopeRuntime#buildSandboxFilesystemSpec} 的 BatchSandbox 动态占位符替换、
 * 宿主机真实 NAS 目录预建（不误建容器路径）以及 {@code poolRef} 互斥自动剔除。
 */
class AgentScopeRuntimeSandboxSpecTest {

    @TempDir
    Path tempDir;

    private AgentScopeRuntime createRuntime(SandboxProperties sandboxProperties, Path workspacesRoot) {
        SkillPackageMaterializer materializer = new SkillPackageMaterializer(new ObjectMapper());
        ReflectionTestUtils.setField(materializer, "workspaceRoot", workspacesRoot.toString());
        return new AgentScopeRuntime(
                null,
                sandboxProperties,
                null,
                materializer,
                null,
                null,
                null,
                null,
                null,
                new ObjectMapper(),
                new com.hzbank.risk.newsagent.runtime.async.AsyncServiceJobRegistry(
                        java.util.List.of(), java.util.List.of()));
    }

    @Test
    void resolvesBatchPvcSubPathCreatesRealNasDirAndStripsPoolRef() {
        Path workspacesRoot = tempDir.resolve("workspaces");

        VolumeMount pvcTask = new VolumeMount();
        pvcTask.setName("task-workspace");
        pvcTask.setClaimName("pvc-agentrisksandbox-nas");
        pvcTask.setSubPath("workspaces/{taskSubPath}");
        pvcTask.setMountPath("/workspace");
        pvcTask.setReadOnly(false);

        SandboxProperties props = new SandboxProperties();
        props.setEnabled(true);
        props.setDomain("http://aigw.agent.hzbsit:8099/sbse/server");
        props.setProtocol("http");
        props.setImage("harbor.example/opsb-riskpool-pool:2026.11.12");
        props.setWorkspaceRoot("/workspace");
        props.setUseServerProxy(true);
        props.setExtensions(Map.of("poolRef", "opsb-riskpool-pool", "traceTag", "sit"));
        props.setVolumes(List.of(pvcTask));

        AgentScopeRuntime runtime = createRuntime(props, workspacesRoot);
        Path taskRootDir = workspacesRoot.resolve("oper01/conv-100/tasks/sess-200");
        OpenSandboxFilesystemSpec spec =
                runtime.buildSandboxFilesystemSpec(
                        taskRootDir,
                        "oper01/conv-100/tasks/sess-200",
                        "sess-200",
                        "conv-100",
                        "oper01",
                        "news-analyst");

        // 校验 PVC subPath 正确展开且前缀带 workspaces/
        List<VolumeMount> resolved = spec.getOptions().getVolumes();
        assertEquals(1, resolved.size());
        assertEquals("pvc-agentrisksandbox-nas", resolved.get(0).getClaimName());
        assertEquals("workspaces/oper01/conv-100/tasks/sess-200", resolved.get(0).getSubPath());
        assertEquals("/workspace", resolved.get(0).getMountPath());

        // 校验宿主机真实 NAS 目录已被预建（而非容器内 /workspace）
        assertTrue(Files.isDirectory(taskRootDir));

        // 校验 poolRef 被自动剔除，其他自定义扩展键保留
        assertFalse(spec.getOptions().getExtensions().containsKey("poolRef"));
        assertEquals("sit", spec.getOptions().getExtensions().get("traceTag"));
    }

    @Test
    void resolvesLocalDockerHostPathPlaceholder() {
        Path workspacesRoot = tempDir.resolve("workspaces");
        Path taskRootDir = workspacesRoot.resolve("local-dev/conv-1/tasks/sess-1");

        VolumeMount hostTask = new VolumeMount();
        hostTask.setName("task-workspace");
        hostTask.setHostPath("{taskRootDir}");
        hostTask.setMountPath("/workspace");
        hostTask.setReadOnly(false);

        SandboxProperties props = new SandboxProperties();
        props.setEnabled(true);
        props.setDomain("http://127.0.0.1:8099");
        props.setWorkspaceRoot("/workspace");
        props.setVolumes(List.of(hostTask));

        AgentScopeRuntime runtime = createRuntime(props, workspacesRoot);
        OpenSandboxFilesystemSpec spec =
                runtime.buildSandboxFilesystemSpec(
                        taskRootDir,
                        "local-dev/conv-1/tasks/sess-1",
                        "sess-1",
                        "conv-1",
                        "local-dev",
                        "python-sandbox-runner");

        List<VolumeMount> resolved = spec.getOptions().getVolumes();
        assertEquals(1, resolved.size());
        assertEquals(taskRootDir.toAbsolutePath().normalize().toString(), resolved.get(0).getHostPath());
        assertEquals("/workspace", resolved.get(0).getMountPath());
        assertTrue(Files.isDirectory(taskRootDir));
    }

    @Test
    void supportsOriginSitConversationPlaceholderAndSkipsUnresolvedPlaceholders() {
        Path workspacesRoot = tempDir.resolve("workspaces");

        VolumeMount sitConvVol = new VolumeMount();
        sitConvVol.setName("workspaces");
        sitConvVol.setClaimName("pvc-agentrisksandbox-nas");
        sitConvVol.setSubPath("workspaces/{conversationId}");
        sitConvVol.setMountPath(workspacesRoot.toAbsolutePath().normalize() + "/{conversationId}");
        sitConvVol.setReadOnly(false);

        VolumeMount missingOperVol = new VolumeMount();
        missingOperVol.setName("need-oper");
        missingOperVol.setClaimName("pvc-agentrisksandbox-nas");
        missingOperVol.setSubPath("workspaces/{operNo}/{conversationId}");
        missingOperVol.setMountPath("/workspace/extra");
        missingOperVol.setReadOnly(false);

        SandboxProperties props = new SandboxProperties();
        props.setEnabled(true);
        props.setWorkspaceRoot(workspacesRoot.resolve("debug-run-1").toString());
        props.setVolumes(List.of(sitConvVol, missingOperVol));

        AgentScopeRuntime runtime = createRuntime(props, workspacesRoot);
        OpenSandboxFilesystemSpec spec =
                runtime.buildSandboxFilesystemSpec(
                        null, null, "debug-run-1", "debug-run-1", null, "debug-agent");

        // sitConvVol 正常展开并预建宿主机目录；missingOperVol 因 operNo=null 残留 {operNo} 被跳过
        List<VolumeMount> resolved = spec.getOptions().getVolumes();
        assertEquals(1, resolved.size());
        assertEquals("workspaces/debug-run-1", resolved.get(0).getSubPath());
        assertTrue(Files.isDirectory(workspacesRoot.resolve("debug-run-1")));
    }

    @Test
    void sandboxPromptRestrictsOutputWritesUnlessExplicitlyRequested() {
        SandboxProperties props = new SandboxProperties();
        props.setEnabled(true);
        props.setWorkspaceRoot("/workspace");

        AgentScopeRuntime runtime = createRuntime(props, tempDir.resolve("workspaces"));
        SkillPackage orchestrator =
                new SkillPackage(
                        "sk-1",
                        "ver-1",
                        1,
                        "test-orchestrator",
                        "test",
                        SkillTypes.ORCHESTRATOR,
                        "# Orchestrator",
                        "chk",
                        List.of());
        AgentDefinition definition =
                new AgentDefinition(
                        "agent-1",
                        "ext-news-analyst",
                        "base prompt",
                        "deepseek-chat",
                        0.2,
                        10,
                        List.of(orchestrator),
                        List.of());

        String prompt = runtime.buildSystemPrompt(definition, null, "sess-1", "run-1", false, true);
        assertTrue(prompt.contains("single direct execute command"));
        assertTrue(prompt.contains("without trailing \"; echo ...\", pipes \"|\" or \"||\""));
        assertTrue(prompt.contains("Omit working_directory or use \".\" only"));
        assertTrue(prompt.contains("Never pass an absolute path like \"/workspace\""));
        assertFalse(prompt.contains("rooted directly at work/"));
        String resume = runtime.buildSystemPrompt(definition, null, "s", "r", false, false, true);
        assertTrue(resume.contains("read_file / list_files / grep_files / glob_files are rooted directly at work/"));
        assertTrue(resume.contains("Use \"screening_result.json\" instead of \"work/screening_result.json\""));
        assertTrue(resume.contains("\"work/<file>.json\" for SavePatrolReport and PublishStageResult."));
        assertFalse(resume.contains("task_read_json_page"));
        assertFalse(prompt.contains("task_read_json_page"));
        assertFalse(resume.contains("single direct execute command"));
        String offloaded = runtime.buildSystemPrompt(definition, null, "s", "r", true, false);
        assertTrue(offloaded.contains("rooted directly at work/"));
        String pagePath = "For task_read_json_page, pass file_ref relative to work/ without the work/ prefix.";
        assertTrue(offloaded.contains(pagePath));
        assertTrue(runtime.buildSystemPrompt(definition, null, "s", "r", true, true).contains(pagePath));
        assertTrue(runtime.buildSystemPrompt(definition, null, "s", "r", true, false, true).contains(pagePath));
        assertTrue(prompt.contains("Place ALL intermediate scripts, temporary data, "
                + "and working files under /workspace/work/"));
        assertTrue(prompt.contains("Do NOT write extra files into /workspace/output/ "
                + "unless the active SKILL or the user explicitly instructs"));
    }

    @Test
    void sanitizesNonAsciiAgentNameAndRetainsAgentIdInSandboxMetadata() {
        Pattern labelPattern = Pattern.compile("^[A-Za-z0-9]([-A-Za-z0-9_.]{0,61}[A-Za-z0-9])?$");
        Path workspacesRoot = tempDir.resolve("workspaces");
        Path taskRootDir = workspacesRoot.resolve("local-dev/conv-v2/tasks/sess-v2");

        VolumeMount hostTask = new VolumeMount();
        hostTask.setName("task-workspace");
        hostTask.setHostPath("{taskRootDir}");
        hostTask.setMountPath("/workspace");
        hostTask.setReadOnly(false);

        SandboxProperties props = new SandboxProperties();
        props.setEnabled(true);
        props.setDomain("http://127.0.0.1:8099");
        props.setWorkspaceRoot("/workspace");
        props.setVolumes(List.of(hostTask));

        AgentScopeRuntime runtime = createRuntime(props, workspacesRoot);
        OpenSandboxFilesystemSpec v2Spec =
                runtime.buildSandboxFilesystemSpec(
                        taskRootDir,
                        "local-dev/conv-v2/tasks/sess-v2",
                        "session-20261220-1bf80bc9f7db",
                        "conv-20261220-f4b116eb52b7",
                        "local-dev",
                        "agent-risk-patrol-analyst-v2",
                        "舆情风险排查（阶段四Service化）",
                        List.of(),
                        false);

        Map<String, String> v2Meta = v2Spec.getOptions().getMetadata();
        assertEquals("session-20261220-1bf80bc9f7db", v2Meta.get("session_id"));
        assertEquals("conv-20261220-f4b116eb52b7", v2Meta.get("conversation_id"));
        assertEquals("local-dev", v2Meta.get("oper_no"));
        assertEquals("agent-risk-patrol-analyst-v2", v2Meta.get("agent_id"));
        assertEquals("agent-risk-patrol-analyst-v2", v2Meta.get("agent_name"));
        v2Meta.values().forEach(v -> assertTrue(labelPattern.matcher(v).matches(), "Invalid label: " + v));

        // 合规 ASCII 展示名保持原样，且同步保留 agent_id
        OpenSandboxFilesystemSpec v1Spec =
                runtime.buildSandboxFilesystemSpec(
                        taskRootDir,
                        "local-dev/conv-v2/tasks/sess-v2",
                        "session-20261220-906845bff456",
                        "conv-20261220-c6f63e5f964f",
                        "local-dev",
                        "agent-risk-patrol-analyst",
                        "risk-patrol-analyst",
                        List.of(),
                        false);
        Map<String, String> v1Meta = v1Spec.getOptions().getMetadata();
        assertEquals("agent-risk-patrol-analyst", v1Meta.get("agent_id"));
        assertEquals("risk-patrol-analyst", v1Meta.get("agent_name"));

        // 无 agentId 的旧重载传入纯中文展示名也必须产出合规 label
        OpenSandboxFilesystemSpec legacyCnSpec =
                runtime.buildSandboxFilesystemSpec(
                        taskRootDir,
                        "local-dev/conv-v2/tasks/sess-v2",
                        "session-cn-only",
                        "conv-cn-only",
                        "local-dev",
                        "纯中文舆情智能体");
        Map<String, String> legacyMeta = legacyCnSpec.getOptions().getMetadata();
        assertTrue(legacyMeta.get("agent_name").startsWith("h-"));
        legacyMeta.values().forEach(v -> assertTrue(labelPattern.matcher(v).matches(), "Invalid label: " + v));
    }
}
