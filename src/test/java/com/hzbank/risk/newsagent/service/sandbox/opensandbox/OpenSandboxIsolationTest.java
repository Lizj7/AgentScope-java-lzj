package com.hzbank.risk.newsagent.service.sandbox.opensandbox;

import com.alibaba.opensandbox.sandbox.domain.models.sandboxes.Volume;
import io.agentscope.harness.agent.sandbox.ExecResult;
import io.agentscope.harness.agent.sandbox.SandboxState;
import io.agentscope.harness.agent.sandbox.WorkspaceSpec;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfSystemProperty;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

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
        assertNull(restored.getApiKey());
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
    void resumeRebindsApiKeyAndLifecycleCallbacksFromRuntimeOptionsWithoutPersistingSecrets() {
        OpenSandboxClientOptions options = new OpenSandboxClientOptions();
        options.setDomain("http://127.0.0.1:8099");
        options.setProtocol("http");
        options.setImage("opensandbox/code-interpreter:v1.0.2");
        options.setApiKey("runtime-only-sandbox-key");
        options.setWorkspaceRoot("/workspace");
        options.setOnSandboxCreated(id -> {});
        options.setOnSandboxDestroyed(id -> {});
        options.setOnSandboxReady(sandbox -> {});

        OpenSandboxClient client =
                assertInstanceOf(OpenSandboxClient.class, options.createClient());
        OpenSandboxSandbox created =
                (OpenSandboxSandbox) client.create(new WorkspaceSpec(), null, options);
        OpenSandboxState initialState = created.getSandboxState();
        initialState.setSandboxId("sbx-existing-001");

        String serialized = client.serializeState(initialState);
        assertFalse(serialized.contains("runtime-only-sandbox-key"));
        assertFalse(serialized.contains("onSandboxCreated"));
        assertFalse(serialized.contains("onSandboxDestroyed"));
        assertFalse(serialized.contains("onSandboxReady"));

        SandboxState deserialized = client.deserializeState(serialized, null);
        OpenSandboxState rawRestored = assertInstanceOf(OpenSandboxState.class, deserialized);
        assertNull(rawRestored.getApiKey());
        assertNull(rawRestored.getOnSandboxCreated());
        assertNull(rawRestored.getOnSandboxDestroyed());
        assertNull(rawRestored.getOnSandboxReady());

        OpenSandboxSandbox resumed =
                assertInstanceOf(OpenSandboxSandbox.class, client.resume(rawRestored));
        OpenSandboxState resumedState = resumed.getSandboxState();
        assertEquals("sbx-existing-001", resumedState.getSandboxId());
        assertEquals("runtime-only-sandbox-key", resumedState.getApiKey());
        assertNotNull(resumedState.getOnSandboxCreated());
        assertNotNull(resumedState.getOnSandboxDestroyed());
        assertNotNull(resumedState.getOnSandboxReady());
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
