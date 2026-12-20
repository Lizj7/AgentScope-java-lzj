package com.hzbank.risk.newsagent.service.sandbox.opensandbox;

import com.alibaba.opensandbox.sandbox.Sandbox;
import com.alibaba.opensandbox.sandbox.domain.exceptions.SandboxApiException;
import com.alibaba.opensandbox.sandbox.domain.exceptions.SandboxError;
import com.alibaba.opensandbox.sandbox.domain.models.sandboxes.Volume;
import io.agentscope.harness.agent.sandbox.ExecResult;
import io.agentscope.harness.agent.sandbox.SandboxState;
import io.agentscope.harness.agent.sandbox.WorkspaceSpec;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfSystemProperty;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.atomic.AtomicReference;
import java.util.regex.Pattern;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.doReturn;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.spy;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * 验证子智能体 OpenSandbox BatchSandbox 声明式多卷挂载、路径穿越拦截、
 * {@code poolRef} 互斥过滤、状态 JSON 往返（密钥不落快照）及宿主机工作区防误删保护。
 */
class OpenSandboxIsolationTest {

    @Test
    void buildsHostAndPvcBatchVolumesSkipsIncompleteAndRejectsTraversal() {
        OpenSandboxClient client = new OpenSandboxClient();

        // 1. 本地 Docker hostPath 模式：严格挂载当前任务根目录至 /workspace
        VolumeMount hostMount = new VolumeMount();
        hostMount.setName("task-workspace");
        hostMount.setHostPath("/nas/workspaces/local-dev/conv-1/tasks/session-1");
        hostMount.setMountPath("/workspace");
        hostMount.setReadOnly(false);

        OpenSandboxClientOptions hostOpts = new OpenSandboxClientOptions();
        hostOpts.setDomain("http://127.0.0.1:8099");
        hostOpts.setImage("opensandbox/code-interpreter:v1.0.2");
        hostOpts.setApiKey("local-dev-sandbox-key");
        hostOpts.setWorkspaceRoot("/workspace");
        hostOpts.setVolumes(List.of(hostMount));
        hostOpts.setMetadata(Map.of("session_id", "session-1", "agent_name", "ext-news-analyst"));

        OpenSandboxSandbox hostSandbox = (OpenSandboxSandbox) client.create(null, null, hostOpts);
        OpenSandboxState hostState = (OpenSandboxState) hostSandbox.getState();
        assertTrue(hostState.hasMountedWorkspace());
        List<Volume> hostVols = OpenSandboxSandbox.buildVolumes(hostState.getVolumes());
        assertEquals(1, hostVols.size());
        Volume hostVol = hostVols.get(0);
        assertEquals("task-workspace", hostVol.getName());
        assertEquals("/workspace", hostVol.getMountPath());
        assertNotNull(hostVol.getHost());
        assertEquals("/nas/workspaces/local-dev/conv-1/tasks/session-1", hostVol.getHost().getPath());
        assertFalse(hostVol.getReadOnly());

        // 验证 @JsonIgnore 与完整 JSON 往返：序列化状态中绝不包含明文 API Key，且 volumes/metadata/timeout 完整还原
        String serialized = client.serializeState(hostState);
        assertFalse(serialized.contains("local-dev-sandbox-key"));
        assertTrue(serialized.contains("session-1"));
        assertTrue(serialized.contains("task-workspace"));
        SandboxState deserialized = client.deserializeState(serialized);
        OpenSandboxState restored = assertInstanceOf(OpenSandboxState.class, deserialized);
        assertEquals("session-1", restored.getMetadata().get("session_id"));
        assertEquals(1, restored.getVolumes().size());
        assertEquals("/nas/workspaces/local-dev/conv-1/tasks/session-1", restored.getVolumes().get(0).getHostPath());

        // 2. 内网 BatchSandbox PVC 模式：多卷声明（只读卷 + 读写任务子树卷），且跳过不完整条目
        VolumeMount roArchive = new VolumeMount();
        roArchive.setName("public-dict");
        roArchive.setClaimName("pvc-agentrisksandbox-nas");
        roArchive.setSubPath("archives/public-dict");
        roArchive.setMountPath("/home/app/nas-data/public-dict");
        roArchive.setReadOnly(true);

        VolumeMount rwTask = new VolumeMount();
        rwTask.setName("task-workspace");
        rwTask.setClaimName("pvc-agentrisksandbox-nas");
        rwTask.setSubPath("workspaces/oper01/conv-1/tasks/session-1");
        rwTask.setMountPath("/workspace");
        rwTask.setReadOnly(false);

        VolumeMount incomplete = new VolumeMount();
        incomplete.setName("empty-claim");
        incomplete.setMountPath("/tmp/unused");

        OpenSandboxClientOptions pvcOpts = new OpenSandboxClientOptions();
        pvcOpts.setWorkspaceRoot("/workspace");
        pvcOpts.setVolumes(List.of(roArchive, rwTask, incomplete));

        OpenSandboxSandbox pvcSandbox = (OpenSandboxSandbox) client.create(null, null, pvcOpts);
        List<Volume> pvcVols = OpenSandboxSandbox.buildVolumes(((OpenSandboxState) pvcSandbox.getState()).getVolumes());
        assertEquals(2, pvcVols.size());
        assertEquals("public-dict", pvcVols.get(0).getName());
        assertEquals("pvc-agentrisksandbox-nas", pvcVols.get(0).getPvc().getClaimName());
        assertEquals("archives/public-dict", pvcVols.get(0).getSubPath());
        assertTrue(pvcVols.get(0).getReadOnly());
        assertEquals("task-workspace", pvcVols.get(1).getName());
        assertEquals("workspaces/oper01/conv-1/tasks/session-1", pvcVols.get(1).getSubPath());
        assertEquals("/workspace", pvcVols.get(1).getMountPath());
        assertFalse(pvcVols.get(1).getReadOnly());

        // 3. 空卷列表：不挂载宿主机卷
        OpenSandboxClientOptions noneOpts = new OpenSandboxClientOptions();
        OpenSandboxSandbox noneSandbox = (OpenSandboxSandbox) client.create(null, null, noneOpts);
        assertFalse(((OpenSandboxState) noneSandbox.getState()).hasMountedWorkspace());
        assertTrue(OpenSandboxSandbox.buildVolumes(((OpenSandboxState) noneSandbox.getState()).getVolumes()).isEmpty());

        // 4. 同时配置 claimName 与 hostPath 必须被拒绝
        VolumeMount ambiguous = new VolumeMount();
        ambiguous.setName("ambiguous");
        ambiguous.setClaimName("pvc-a");
        ambiguous.setHostPath("/tmp/host-a");
        ambiguous.setMountPath("/workspace");
        assertThrows(IllegalArgumentException.class, () -> OpenSandboxSandbox.buildVolumes(List.of(ambiguous)));

        // 5. 路径穿越必须被拒绝
        VolumeMount badHost = new VolumeMount();
        badHost.setName("bad-host");
        badHost.setHostPath("/nas/workspaces/../archives");
        badHost.setMountPath("/workspace");
        assertThrows(IllegalArgumentException.class, () -> OpenSandboxSandbox.buildVolumes(List.of(badHost)));

        VolumeMount badPvc = new VolumeMount();
        badPvc.setName("bad-pvc");
        badPvc.setClaimName("pvc-agentrisksandbox-nas");
        badPvc.setSubPath("../archives/secret");
        badPvc.setMountPath("/workspace");
        assertThrows(IllegalArgumentException.class, () -> OpenSandboxSandbox.buildVolumes(List.of(badPvc)));

        VolumeMount leadingSlashSub = new VolumeMount();
        leadingSlashSub.setName("bad-sub");
        leadingSlashSub.setClaimName("pvc-agentrisksandbox-nas");
        leadingSlashSub.setSubPath("/workspaces/oper01");
        leadingSlashSub.setMountPath("/workspace");
        assertThrows(IllegalArgumentException.class, () -> OpenSandboxSandbox.buildVolumes(List.of(leadingSlashSub)));
    }

    @Test
    void filtersPoolRefExtensionWhenVolumesPresent() {
        Map<String, String> input = Map.of("poolRef", "opsb-riskpool-pool", "customKey", "customVal");

        Map<String, String> withVolumes = OpenSandboxSandbox.filterExtensionsForVolumes(input, true);
        assertFalse(withVolumes.containsKey("poolRef"));
        assertEquals("customVal", withVolumes.get("customKey"));

        Map<String, String> withoutVolumes = OpenSandboxSandbox.filterExtensionsForVolumes(input, false);
        assertEquals("opsb-riskpool-pool", withoutVolumes.get("poolRef"));
        assertEquals("customVal", withoutVolumes.get("customKey"));
    }

    @Test
    void resumeUsesCurrentCredentialsAndCallbacksWithoutPersistingThem() throws Exception {
        OpenSandboxClientOptions options = new OpenSandboxClientOptions();
        options.setDomain("http://127.0.0.1:8099");
        options.setProtocol("http");
        options.setImage("opensandbox/code-interpreter:v1.0.2");
        options.setApiKey("runtime-only-sandbox-key");
        options.setWorkspaceRoot("/workspace");

        OpenSandboxClient client =
                assertInstanceOf(OpenSandboxClient.class, options.createClient());
        OpenSandboxSandbox created =
                (OpenSandboxSandbox) client.create(new WorkspaceSpec(), null, options);
        OpenSandboxState initialState = created.getSandboxState();
        initialState.setSandboxId("sbx-existing-001");

        String serialized = client.serializeState(initialState);
        assertFalse(serialized.contains("apiKey"));
        assertFalse(serialized.contains("runtime-only-sandbox-key"));
        assertEquals("runtime-only-sandbox-key", created.buildConnectionConfig().getApiKey());
        assertFalse(serialized.contains("onSandboxCreated"));
        assertFalse(serialized.contains("onSandboxDestroyed"));
        assertFalse(serialized.contains("onSandboxReady"));

        SandboxState deserialized = client.deserializeState(serialized, null);
        AtomicReference<String> reattachedId = new AtomicReference<>();
        AtomicReference<String> destroyedId = new AtomicReference<>();
        AtomicReference<OpenSandboxSandbox> readySandbox = new AtomicReference<>();
        OpenSandboxClientOptions resumeOptions = new OpenSandboxClientOptions();
        resumeOptions.setApiKey("current-runtime-key");
        resumeOptions.setOnSandboxCreated(reattachedId::set);
        resumeOptions.setOnSandboxDestroyed(destroyedId::set);
        resumeOptions.setOnSandboxReady(readySandbox::set);
        OpenSandboxClient resumeClient = new OpenSandboxClient(resumeOptions);
        OpenSandboxSandbox resumed =
                spy(assertInstanceOf(OpenSandboxSandbox.class, resumeClient.resume(deserialized)));
        doReturn(mock(Sandbox.class)).when(resumed).connect("sbx-existing-001");

        assertEquals("current-runtime-key", resumed.buildConnectionConfig().getApiKey());
        resumed.ensureSandboxRunning();
        assertEquals("sbx-existing-001", reattachedId.get());
        assertEquals(resumed, readySandbox.get());
        resumed.shutdown();
        assertEquals("sbx-existing-001", destroyedId.get());
        assertEquals(serialized, resumeClient.serializeState(resumed.getSandboxState()));
    }

    @Test
    void reconnectReusesExistingSandbox() {
        OpenSandboxState state = new OpenSandboxState();
        state.setWorkspaceSpec(new WorkspaceSpec());
        state.setSandboxId("existing");
        state.setWorkspaceRootReady(true);
        OpenSandboxSandbox sandbox = spy(new OpenSandboxSandbox(state));
        Sandbox existing = mock(Sandbox.class);
        doReturn(existing).when(sandbox).connect("existing");

        sandbox.ensureSandboxRunning();

        assertEquals(existing, sandbox.getHandle());
        assertEquals("existing", state.getSandboxId());
        assertTrue(state.isWorkspaceRootReady());
        verify(sandbox, never()).createSandbox();
    }

    @Test
    void reconnectDoesNotReplaceSandboxOnAuthenticationTimeoutOrEndpointFailure() {
        for (RuntimeException failure : List.of(
                new SandboxApiException("Unauthorized", null, 401, mock(SandboxError.class)),
                new IllegalStateException("Connection timed out"),
                new SandboxApiException("Endpoint not found", null, 404, mock(SandboxError.class)))) {
            OpenSandboxState state = new OpenSandboxState();
            state.setWorkspaceSpec(new WorkspaceSpec());
            state.setSandboxId("existing");
            OpenSandboxSandbox sandbox = spy(new OpenSandboxSandbox(state));
            doThrow(failure).when(sandbox).connect("existing");
            doReturn(false).when(sandbox).isSandboxMissing("existing");

            assertEquals(failure, assertThrows(RuntimeException.class, sandbox::ensureSandboxRunning));
            assertEquals("existing", state.getSandboxId());
            verify(sandbox, never()).createSandbox();
        }
    }

    @Test
    void reconnectReplacesConfirmedMissingSandboxOnlyAfterCreationSucceeds() {
        OpenSandboxState state = new OpenSandboxState();
        state.setWorkspaceSpec(new WorkspaceSpec());
        state.setSandboxId("existing");
        state.setWorkspaceRootReady(true);
        OpenSandboxSandbox sandbox = spy(new OpenSandboxSandbox(state));
        Sandbox replacement = mock(Sandbox.class);
        when(replacement.getId()).thenReturn("replacement");
        doThrow(new SandboxApiException("Not found", null, 404, mock(SandboxError.class)))
                .when(sandbox).connect("existing");
        doReturn(true).when(sandbox).isSandboxMissing("existing");
        doThrow(new IllegalStateException("Create failed"))
                .doReturn(replacement).when(sandbox).createSandbox();

        assertThrows(IllegalStateException.class, sandbox::ensureSandboxRunning);
        assertEquals("existing", state.getSandboxId());
        assertTrue(state.isWorkspaceRootReady());

        sandbox.ensureSandboxRunning();

        assertEquals("replacement", state.getSandboxId());
        assertFalse(state.isWorkspaceRootReady());
    }

    @Test
    void skipsDestructiveRmRfWhenWorkspaceIsMountedToHostOrPvc() throws Exception {
        VolumeMount mount = new VolumeMount();
        mount.setName("task-workspace");
        mount.setHostPath("/nas/workspaces/local-dev/conv-1/tasks/session-1");
        mount.setMountPath("/workspace");

        OpenSandboxState mountedState = new OpenSandboxState();
        mountedState.setWorkspaceSpec(new WorkspaceSpec());
        mountedState.setWorkspaceRoot("/workspace");
        mountedState.setVolumes(List.of(mount));
        OpenSandboxSandbox sandbox = new OpenSandboxSandbox(mountedState);
        // handle 为 null 时若尝试 execRaw("rm -rf ...") 会抛 IllegalStateException；
        // 返回正常即证明 doDestroyWorkspace 已安全跳过 rm -rf，保护宿主机/NAS 产物。
        sandbox.doDestroyWorkspace();
    }

    @Test
    void sanitizesMetadataLabelsForNonAsciiEdgeCharsAndLengthLimits() {
        Pattern labelPattern = Pattern.compile("^[A-Za-z0-9]([-A-Za-z0-9_.]{0,61}[A-Za-z0-9])?$");

        // 1. 纯合规 ASCII 原值保持不变
        assertEquals(
                "session-20261220-1bf80bc9f7db",
                OpenSandboxSandbox.sanitizeMetadataLabelValue("session-20261220-1bf80bc9f7db"));
        assertEquals(
                "agent-risk-patrol-analyst-v2",
                OpenSandboxSandbox.sanitizeMetadataLabelValue("agent-risk-patrol-analyst-v2"));
        assertEquals("a", OpenSandboxSandbox.sanitizeMetadataLabelValue("a"));
        assertNull(OpenSandboxSandbox.sanitizeMetadataLabelValue("   "));
        assertNull(OpenSandboxSandbox.sanitizeMetadataLabelValue(null));

        // 2. 纯中文与纯符号降级为确定性短哈希
        String pureChinese1 = OpenSandboxSandbox.sanitizeMetadataLabelValue("舆情风险排查");
        String pureChinese2 = OpenSandboxSandbox.sanitizeMetadataLabelValue("舆情风险排查");
        String pureChineseOther = OpenSandboxSandbox.sanitizeMetadataLabelValue("另类风险分析");
        assertNotNull(pureChinese1);
        assertTrue(pureChinese1.startsWith("h-"));
        assertEquals(pureChinese1, pureChinese2);
        assertNotEquals(pureChinese1, pureChineseOther);
        assertTrue(labelPattern.matcher(pureChinese1).matches());

        String onlySymbols = OpenSandboxSandbox.sanitizeMetadataLabelValue("---___...（）");
        assertNotNull(onlySymbols);
        assertTrue(onlySymbols.startsWith("h-"));
        assertTrue(labelPattern.matcher(onlySymbols).matches());

        // 3. 中英混合、全角括号/空格、首尾特殊符号均清洗合规
        String stage4Name = OpenSandboxSandbox.sanitizeMetadataLabelValue("舆情风险排查（阶段四Service化）");
        assertEquals("Service", stage4Name);
        assertTrue(labelPattern.matcher(stage4Name).matches());

        String mixedWithSpaces = OpenSandboxSandbox.sanitizeMetadataLabelValue("阶段四 Service 化（v2.0）");
        assertEquals("Service-v2.0", mixedWithSpaces);
        assertTrue(labelPattern.matcher(mixedWithSpaces).matches());

        String edgeSpecials = OpenSandboxSandbox.sanitizeMetadataLabelValue("-_abc.def_-");
        assertEquals("abc.def", edgeSpecials);
        assertTrue(labelPattern.matcher(edgeSpecials).matches());

        // 4. 超过 63 字符截断并附唯一短哈希，且以字母数字结尾
        String longA = "agent-" + "x".repeat(65) + "-alpha";
        String longB = "agent-" + "x".repeat(65) + "-beta";
        String sanitizedLongA = OpenSandboxSandbox.sanitizeMetadataLabelValue(longA);
        String sanitizedLongB = OpenSandboxSandbox.sanitizeMetadataLabelValue(longB);
        assertNotNull(sanitizedLongA);
        assertNotNull(sanitizedLongB);
        assertTrue(sanitizedLongA.length() <= 63);
        assertTrue(sanitizedLongB.length() <= 63);
        assertNotEquals(sanitizedLongA, sanitizedLongB);
        assertTrue(labelPattern.matcher(sanitizedLongA).matches());
        assertTrue(labelPattern.matcher(sanitizedLongB).matches());

        // 5. Map 级清洗：过滤空白键值，并确保所有输出值合规
        Map<String, String> raw = new LinkedHashMap<>();
        raw.put("session_id", "session-20261220-1bf80bc9f7db");
        raw.put("agent_id", "agent-risk-patrol-analyst-v2");
        raw.put("agent_name", "舆情风险排查（阶段四Service化）");
        raw.put("pure_cn", "纯中文展示名");
        raw.put(" ", "ignored-blank-key");
        raw.put("blank_val", "   ");
        Map<String, String> sanitizedMap = OpenSandboxSandbox.sanitizeMetadataLabels(raw);
        assertEquals(4, sanitizedMap.size());
        assertEquals("session-20261220-1bf80bc9f7db", sanitizedMap.get("session_id"));
        assertEquals("agent-risk-patrol-analyst-v2", sanitizedMap.get("agent_id"));
        sanitizedMap.values().forEach(v -> assertTrue(labelPattern.matcher(v).matches(), "Invalid label: " + v));
    }

    /**
     * 可选本地 Docker OpenSandbox 实测（通过 {@code -DrunOpenSandboxLive=true} 触发）：
     * 验证带中文 {@code agent_name} 等非 ASCII 元数据标签经清洗后可成功创建并销毁真实容器。
     */
    @Test
    @EnabledIfSystemProperty(named = "runOpenSandboxLive", matches = "true")
    void liveDockerSandboxAcceptsNonAsciiMetadataLabelsAndCleansUp() throws Exception {
        String wsBaseStr =
                System.getProperty(
                        "opensandbox.test.workspacesRoot",
                        "/Users/lizj/Desktop/Code/code/opensandbox-local/nas-data/workspaces");
        Path baseWs = Path.of(wsBaseStr, "local-dev", "conv-sandbox-label-smoke");
        Path taskDir = baseWs.resolve("tasks").resolve("session-sandbox-label-smoke");
        Files.createDirectories(taskDir.resolve("work"));

        VolumeMount taskMount = new VolumeMount();
        taskMount.setName("task-workspace");
        taskMount.setHostPath(taskDir.toAbsolutePath().toString());
        taskMount.setMountPath("/workspace");
        taskMount.setReadOnly(false);

        OpenSandboxClientOptions opts = new OpenSandboxClientOptions();
        opts.setDomain(System.getProperty("opensandbox.test.domain", "http://127.0.0.1:8099"));
        opts.setProtocol("http");
        opts.setUseServerProxy(true);
        opts.setImage(System.getProperty("opensandbox.test.image", "opensandbox/code-interpreter:v1.0.2"));
        opts.setApiKey(System.getProperty("opensandbox.test.apiKey", "local-dev-sandbox-key"));
        opts.setWorkspaceRoot("/workspace");
        opts.setVolumes(List.of(taskMount));
        opts.setMetadata(
                Map.of(
                        "session_id", "session-sandbox-label-smoke",
                        "agent_id", "agent-risk-patrol-analyst-v2",
                        "agent_name", "舆情风险排查（阶段四Service化）",
                        "custom_cn", "纯中文标签测试"));

        OpenSandboxClient client = new OpenSandboxClient();
        OpenSandboxSandbox sb = (OpenSandboxSandbox) client.create(new WorkspaceSpec(), null, opts);
        try {
            sb.start();
            assertNotNull(sb.getSandboxState().getSandboxId());
            ExecResult check = sb.exec(null, "echo LABEL_SANITIZED_OK", 30);
            assertEquals(0, check.exitCode(), "stderr: " + check.stderr());
            assertTrue(check.stdout().contains("LABEL_SANITIZED_OK"));
        } finally {
            try {
                if (sb.getHandle() != null) {
                    sb.getHandle().kill();
                }
            } finally {
                try {
                    sb.close();
                } finally {
                    try (Stream<Path> walk = Files.walk(baseWs)) {
                        walk.sorted(Comparator.reverseOrder()).forEach(p -> {
                            try {
                                Files.deleteIfExists(p);
                            } catch (Exception ignored) {
                                // ignore cleanup errors
                            }
                        });
                    }
                }
            }
        }
    }

    /**
     * 可选本地 Docker OpenSandbox 实测（通过 {@code -DrunOpenSandboxLive=true} 触发）：
     * 验证真实容器最小挂载隔离、Python 读 work JSON / 写 output 产物、关闭后容器释放且宿主机产物不被误删。
     */
    @Test
    @EnabledIfSystemProperty(named = "runOpenSandboxLive", matches = "true")
    void liveDockerSandboxIsolationPythonAndCleanup() throws Exception {
        String wsBaseStr =
                System.getProperty(
                        "opensandbox.test.workspacesRoot",
                        "/Users/lizj/Desktop/Code/code/opensandbox-local/nas-data/workspaces");
        Path baseWs = Path.of(wsBaseStr, "local-dev", "conv-sandbox-smoke");
        Path taskDir = baseWs.resolve("tasks").resolve("session-sandbox-smoke");
        Path siblingDir = baseWs.resolve("tasks").resolve("session-sibling-secret");
        Files.createDirectories(taskDir.resolve("work/tool_results"));
        Files.createDirectories(taskDir.resolve("output"));
        Files.createDirectories(siblingDir);
        Files.writeString(
                taskDir.resolve("work/tool_results/sample.json"),
                "{\"items\":[{\"custNo\":\"C001\"},{\"custNo\":\"C002\"}]}");
        Files.writeString(siblingDir.resolve("secret.txt"), "SIBLING_SECRET");

        VolumeMount taskMount = new VolumeMount();
        taskMount.setName("task-workspace");
        taskMount.setHostPath(taskDir.toAbsolutePath().toString());
        taskMount.setMountPath("/workspace");
        taskMount.setReadOnly(false);

        OpenSandboxClientOptions opts = new OpenSandboxClientOptions();
        opts.setDomain(System.getProperty("opensandbox.test.domain", "http://127.0.0.1:8099"));
        opts.setProtocol("http");
        opts.setUseServerProxy(true);
        opts.setImage(System.getProperty("opensandbox.test.image", "opensandbox/code-interpreter:v1.0.2"));
        opts.setApiKey(System.getProperty("opensandbox.test.apiKey", "local-dev-sandbox-key"));
        opts.setWorkspaceRoot("/workspace");
        opts.setVolumes(List.of(taskMount));
        opts.setMetadata(Map.of("session_id", "session-sandbox-smoke", "agent_name", "live-smoke"));

        OpenSandboxClient client = new OpenSandboxClient();
        OpenSandboxSandbox sb = (OpenSandboxSandbox) client.create(new WorkspaceSpec(), null, opts);
        try {
            sb.start();
            ExecResult py =
                    sb.exec(
                            null,
                            "python3 -c \"import json; d=json.load(open('/workspace/work/tool_results/sample.json')); "
                                    + "open('/workspace/output/py_out.txt','w').write('count='+str(len(d['items']))); "
                                    + "print('PY_OK count=' + str(len(d['items'])))\"",
                            30);
            assertEquals(0, py.exitCode(), "Python execution stderr: " + py.stderr());
            assertTrue(py.stdout().contains("PY_OK count=2"));

            // 隔离校验：容器内不能看到兄弟任务目录与归档区
            ExecResult iso =
                    sb.exec(
                            null,
                            "ls /workspace/.. | grep -E 'sibling|archives' || echo ISOLATED_OK",
                            30);
            assertEquals(0, iso.exitCode());
            assertTrue(iso.stdout().contains("ISOLATED_OK"));
        } finally {
            try {
                sb.close();
            } finally {
                // 校验宿主机文件在沙箱销毁后完好保留（未被 rm -rf）
                assertEquals("count=2", Files.readString(taskDir.resolve("output/py_out.txt")));
                assertTrue(Files.exists(taskDir.resolve("work/tool_results/sample.json")));
                // 清理本次测试创建的临时目录
                try (Stream<Path> walk = Files.walk(baseWs)) {
                    walk.sorted(Comparator.reverseOrder()).forEach(p -> {
                        try {
                            Files.deleteIfExists(p);
                        } catch (Exception ignored) {
                            // ignore cleanup errors
                        }
                    });
                }
            }
        }
    }
}
