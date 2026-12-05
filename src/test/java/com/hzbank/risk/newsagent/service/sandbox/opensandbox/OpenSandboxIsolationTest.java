package com.hzbank.risk.newsagent.service.sandbox.opensandbox;

import com.alibaba.opensandbox.sandbox.domain.models.sandboxes.Volume;
import io.agentscope.harness.agent.sandbox.ExecResult;
import io.agentscope.harness.agent.sandbox.WorkspaceSpec;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfSystemProperty;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Comparator;
import java.util.Map;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** 验证子智能体 OpenSandbox 最小任务子树挂载、路径穿越拦截、密钥不落快照及宿主机工作区防误删保护。 */
class OpenSandboxIsolationTest {

    @Test
    void buildsHostAndPvcTaskSubtreeVolumesAndRejectsTraversal() {
        OpenSandboxClient client = new OpenSandboxClient();

        // 1. host 模式：严格挂载当前任务根目录至 /workspace
        OpenSandboxClientOptions hostOpts = new OpenSandboxClientOptions();
        hostOpts.setDomain("http://127.0.0.1:8099");
        hostOpts.setImage("opensandbox/code-interpreter:v1.0.2");
        hostOpts.setApiKey("local-dev-sandbox-key");
        hostOpts.setWorkspaceRoot("/workspace");
        hostOpts.setVolumeMountMode("host");
        hostOpts.setHostMountPath("/nas/workspaces/local-dev/conv-1/tasks/session-1");
        hostOpts.setTimeoutSeconds(1800);
        hostOpts.setMetadata(Map.of("session_id", "session-1", "agent_name", "ext-news-analyst"));

        OpenSandboxSandbox hostSandbox = (OpenSandboxSandbox) client.create(null, null, hostOpts);
        OpenSandboxState hostState = (OpenSandboxState) hostSandbox.getState();
        assertTrue(hostState.hasMountedWorkspace());
        Volume hostVol = hostSandbox.buildTaskVolume();
        assertNotNull(hostVol);
        assertEquals("task-workspace", hostVol.getName());
        assertEquals("/workspace", hostVol.getMountPath());
        assertNotNull(hostVol.getHost());
        assertEquals("/nas/workspaces/local-dev/conv-1/tasks/session-1", hostVol.getHost().getPath());

        // 验证 @JsonIgnore 生效：序列化状态中绝不包含明文 API Key
        String serialized = client.serializeState(hostState);
        assertFalse(serialized.contains("local-dev-sandbox-key"));
        assertTrue(serialized.contains("session-1"));

        // 2. pvc 模式：通过 subPath 锁定到当前任务子树
        OpenSandboxClientOptions pvcOpts = new OpenSandboxClientOptions();
        pvcOpts.setWorkspaceRoot("/workspace");
        pvcOpts.setVolumeMountMode("pvc");
        pvcOpts.setPvcClaimName("nas-workspaces-pvc");
        pvcOpts.setPvcSubPath("oper01/conv-1/tasks/session-1");

        OpenSandboxSandbox pvcSandbox = (OpenSandboxSandbox) client.create(null, null, pvcOpts);
        Volume pvcVol = pvcSandbox.buildTaskVolume();
        assertNotNull(pvcVol);
        assertNotNull(pvcVol.getPvc());
        assertEquals("nas-workspaces-pvc", pvcVol.getPvc().getClaimName());
        assertEquals("oper01/conv-1/tasks/session-1", pvcVol.getSubPath());

        // 3. none 模式：不挂载宿主机卷
        OpenSandboxClientOptions noneOpts = new OpenSandboxClientOptions();
        noneOpts.setVolumeMountMode("none");
        OpenSandboxSandbox noneSandbox = (OpenSandboxSandbox) client.create(null, null, noneOpts);
        assertFalse(((OpenSandboxState) noneSandbox.getState()).hasMountedWorkspace());
        assertNull(noneSandbox.buildTaskVolume());

        // 4. 路径穿越必须被拒绝
        OpenSandboxState badHost = new OpenSandboxState();
        badHost.setWorkspaceSpec(new WorkspaceSpec());
        badHost.setVolumeMountMode("host");
        badHost.setHostMountPath("/nas/workspaces/../archives");
        assertThrows(IllegalArgumentException.class, () -> new OpenSandboxSandbox(badHost).buildTaskVolume());

        OpenSandboxState badPvc = new OpenSandboxState();
        badPvc.setWorkspaceSpec(new WorkspaceSpec());
        badPvc.setVolumeMountMode("pvc");
        badPvc.setPvcClaimName("nas-pvc");
        badPvc.setPvcSubPath("../archives/secret");
        assertThrows(IllegalArgumentException.class, () -> new OpenSandboxSandbox(badPvc).buildTaskVolume());
    }

    @Test
    void skipsDestructiveRmRfWhenWorkspaceIsMountedToHostOrPvc() throws Exception {
        OpenSandboxState mountedState = new OpenSandboxState();
        mountedState.setWorkspaceSpec(new WorkspaceSpec());
        mountedState.setWorkspaceRoot("/workspace");
        mountedState.setVolumeMountMode("host");
        mountedState.setHostMountPath("/nas/workspaces/local-dev/conv-1/tasks/session-1");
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

        OpenSandboxClientOptions opts = new OpenSandboxClientOptions();
        opts.setDomain(System.getProperty("opensandbox.test.domain", "http://127.0.0.1:8099"));
        opts.setProtocol("http");
        opts.setUseServerProxy(true);
        opts.setImage(System.getProperty("opensandbox.test.image", "opensandbox/code-interpreter:v1.0.2"));
        opts.setApiKey(System.getProperty("opensandbox.test.apiKey", "local-dev-sandbox-key"));
        opts.setWorkspaceRoot("/workspace");
        opts.setVolumeMountMode("host");
        opts.setHostMountPath(taskDir.toAbsolutePath().toString());
        opts.setTimeoutSeconds(300);
        opts.setResource(Map.of("cpu", "1", "memory", "1Gi"));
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
