package com.hzbank.risk.newsagent.service.sandbox.opensandbox;

import java.io.FilterInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.time.Duration;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.stream.Collectors;

import com.alibaba.opensandbox.sandbox.Sandbox;
import com.alibaba.opensandbox.sandbox.config.ConnectionConfig;
import com.alibaba.opensandbox.sandbox.domain.models.execd.executions.Execution;
import com.alibaba.opensandbox.sandbox.domain.models.execd.executions.OutputMessage;
import com.alibaba.opensandbox.sandbox.domain.models.execd.executions.RunCommandRequest;
import com.alibaba.opensandbox.sandbox.domain.models.execd.filesystem.WriteEntry;

import io.agentscope.core.agent.RuntimeContext;
import io.agentscope.harness.agent.sandbox.AbstractBaseSandbox;
import io.agentscope.harness.agent.sandbox.ExecResult;
import io.agentscope.harness.agent.sandbox.SandboxException;
import io.agentscope.harness.agent.sandbox.SandboxFileTransfer;
import lombok.extern.slf4j.Slf4j;

/**
 * 由 OpenSandbox 沙箱支撑的 {@link io.agentscope.harness.agent.sandbox.Sandbox} 实现。
 *
 * <p>这里只实现后端特有的操作；工作区的 4 分支启动逻辑、快照处理与生命周期时序均由
 * {@link AbstractBaseSandbox} 提供。
 *
 * <p>关于命名：{@code com.alibaba.opensandbox.sandbox.Sandbox}（本文件中按 {@code Sandbox} 导入）
 * 是 OpenSandbox 的客户端句柄；AgentScope 侧同名的接口由 {@link AbstractBaseSandbox} 满足，
 * 本文件不会以简单名引用它。
 *
 * <h2>归档文件处理</h2>
 *
 * 工作区快照以 tar 归档形式传输。由于 {@code Execution.logs} 承载的是文本
 * （{@code OutputMessage.text}），二进制数据无法经由命令 stdout 传输而不被破坏 ——
 * 因此两个方向都改为：先在沙箱内落地一个 tar 文件，再用二进制安全的 {@code files()} API 搬运。
 */
@Slf4j
public class OpenSandboxSandbox extends AbstractBaseSandbox implements SandboxFileTransfer {

    /** 存放 tar 归档的沙箱内临时路径前缀；关闭时会清理。 */
    private static final String TMP_ARCHIVE_PREFIX = "/tmp/agentscope-ws-";

    /** tar 打包/解包的超时时间，单位秒。 */
    private static final int TAR_TIMEOUT_SECONDS = 120;

    /** 沙箱状态；真正的沙箱连接在 {@link #start()} 时建立。 */
    private final OpenSandboxState sandboxState;

    /** 活跃的 OpenSandbox 句柄；在 {@link #start()} 完成连接或创建之前为 {@code null}。 */
    private volatile Sandbox handle;

    /** 基于给定状态构造；须同时传给基类，故此处不能用 {@code @RequiredArgsConstructor} 替代。 */
    public OpenSandboxSandbox(OpenSandboxState state) {
        super(state);
        this.sandboxState = state;
    }

    // ------------------------------------------------------------------
    // 生命周期
    // ------------------------------------------------------------------

    /**
     * 连接既有的 OpenSandbox 沙箱；若未记录沙箱或记录的沙箱已不存在，则新建一个 ——
     * 随后执行标准的 4 分支工作区启动逻辑。
     */
    @Override
    public void start() throws Exception {
        ensureSandboxRunning();
        super.start();
    }

    /**
     * 若沙箱归本适配层所有则销毁，然后释放客户端句柄。
     *
     * <p>由外部注入的沙箱（{@code sandboxOwned == false}）只做断开处理，不会被销毁。
     */
    @Override
    public void shutdown() throws Exception {
        Sandbox current = this.handle;
        if (current == null) {
            return;
        }
        try {
            if (sandboxState.isSandboxOwned()) {
                // 本适配层创建的沙箱：直接销毁。
                current.kill();
                log.debug("[sandbox-opensandbox] Sandbox killed: {}", sandboxState.getSandboxId());
            } else {
                // 外部注入的沙箱：仅暂停，保留给调用方复用。
                current.pause();
                log.debug(
                        "[sandbox-opensandbox] Sandbox paused (externally owned): {}",
                        sandboxState.getSandboxId());
            }
        } catch (Exception e) {
            // 释放失败不应阻断关闭流程，记日志后继续释放句柄。
            log.warn(
                    "[sandbox-opensandbox] Failed to release sandbox {}: {}",
                    sandboxState.getSandboxId(),
                    e.getMessage());
        } finally {
            try {
                current.close();
            } catch (Exception e) {
                log.warn("[sandbox-opensandbox] Failed to close handle: {}", e.getMessage());
            }
            this.handle = null;
        }
    }

    /**
     * 确保存在一个可用的沙箱句柄：优先重连既有沙箱，失败则新建。
     *
     * <p>重连失败通常意味着沙箱已被服务端回收，此时清空状态里的 {@code sandboxId}，
     * 让后续逻辑走新建分支，并由基类从快照恢复工作区。
     */
    private void ensureSandboxRunning() throws Exception {
        String existingId = sandboxState.getSandboxId();

        if (existingId != null && !existingId.isBlank()) {
            try {
                this.handle = connect(existingId);
                log.debug("[sandbox-opensandbox] Reattached to sandbox: {}", existingId);
                return;
            } catch (Exception e) {
                log.warn(
                        "[sandbox-opensandbox] Could not reattach to sandbox {} ({}); creating a"
                                + " replacement",
                        existingId,
                        e.getMessage());
                // 沙箱已不存在，清掉 id 以便下方走新建流程。
                sandboxState.setSandboxId(null);
            }
        }

        Sandbox created = createSandbox();
        this.handle = created;
        sandboxState.setSandboxId(created.getId());
        log.debug("[sandbox-opensandbox] Created sandbox: {}", created.getId());
    }

    /** 按沙箱 id 重连既有沙箱。 */
    private Sandbox connect(String sandboxId) {
        return Sandbox.connector()
                .sandboxId(sandboxId)
                .connectionConfig(buildConnectionConfig())
                .connect();
    }

    /** 新建沙箱；状态中已固化的镜像、环境变量、资源、入口命令与扩展参数在此重放。 */
    private Sandbox createSandbox() {
        Sandbox.Builder builder = Sandbox.builder().connectionConfig(buildConnectionConfig());

        if (notBlank(sandboxState.getImage())) {
            builder.image(sandboxState.getImage());
        }
        if (sandboxState.getEnvironment() != null && !sandboxState.getEnvironment().isEmpty()) {
            builder.env(sandboxState.getEnvironment());
        }
        if (sandboxState.getResource() != null && !sandboxState.getResource().isEmpty()) {
            builder.resource(sandboxState.getResource());
        }
        if (sandboxState.getEntrypoint() != null && !sandboxState.getEntrypoint().isEmpty()) {
            builder.entrypoint(sandboxState.getEntrypoint());
        }
        if (sandboxState.getExtensions() != null && !sandboxState.getExtensions().isEmpty()) {
            builder.extensions(sandboxState.getExtensions());
        }
        return builder.build();
    }

    /** 构建连接配置；API Key 从 state 读取（@JsonIgnore，不随快照持久化）。 */
    private ConnectionConfig buildConnectionConfig() {
        if (log.isDebugEnabled()) {
            log.debug("=== SandboxState ConnectionConfig ===");
            log.debug("Domain: {}", sandboxState.getDomain());
            log.debug("Protocol: {}", sandboxState.getProtocol());
            log.debug("API Key: {}", sandboxState.getApiKey() != null ?
                sandboxState.getApiKey().substring(0, 4) + "****" : "null");
            log.debug("UseServerProxy: {}", sandboxState.isUseServerProxy());
        }
        
        ConnectionConfig.Builder builder = ConnectionConfig.builder();
        if (notBlank(sandboxState.getDomain())) {
            builder.domain(sandboxState.getDomain());
        }
        if (notBlank(sandboxState.getProtocol())) {
            builder.protocol(sandboxState.getProtocol());
        }
        if (notBlank(sandboxState.getApiKey())) {
            builder.apiKey(sandboxState.getApiKey());
            if (log.isDebugEnabled()) {
                log.debug("API Key 已设置到 ConnectionConfig: {}", 
                    sandboxState.getApiKey().substring(0, 4) + "****");
            }
        } else {
            if (log.isDebugEnabled()) {
                log.debug("警告：API Key 为空，未设置到 ConnectionConfig！");
            }
        }
        if (sandboxState.isUseServerProxy()) {
            builder.useServerProxy(true);
        }
        return builder.build();
    }

    // ------------------------------------------------------------------
    // 后端操作
    // ------------------------------------------------------------------

    /** 执行命令；非零退出码会被转换为 {@link SandboxException.ExecException}。 */
    @Override
    protected ExecResult doExec(RuntimeContext runtimeContext, String command, int timeoutSeconds)
            throws Exception {
        ExecResult result = execRaw(command, timeoutSeconds);
        if (!result.ok()) {
            throw new SandboxException.ExecException(
                    result.exitCode(), result.stdout(), result.stderr());
        }
        return result;
    }

    /** 执行命令，但保留非零退出码而不抛异常，供内部调用方自行判断。 */
    private ExecResult execRaw(String command, int timeoutSeconds) throws Exception {
        requireHandle();
        Execution execution =
                handle.commands()
                        .run(
                                RunCommandRequest.builder()
                                        .command(command)
                                        .workingDirectory(sandboxState.getWorkspaceRoot())
                                        .timeout(Duration.ofSeconds(timeoutSeconds))
                                        .build());

        // logs 是文本通道，逐条拼接 stdout / stderr。
        String stdout = collectOutput(execution.getLogs().getStdout());
        String stderr = collectOutput(execution.getLogs().getStderr());

        Integer exitCode = execution.getExitCode();
        if (exitCode == null) {
            // 服务端未返回终态 —— 视为失败，而不是静默当作成功。
            String detail = execution.getError() != null ? execution.getError().getValue() : "";
            return new ExecResult(-1, stdout, stderr.isBlank() ? detail : stderr, false);
        }
        return new ExecResult(exitCode, stdout, stderr, false);
    }

    /** 把服务端返回的多段输出消息拼接为单个字符串；无内容时返回空串。 */
    private static String collectOutput(List<OutputMessage> messages) {
        if (messages == null || messages.isEmpty()) {
            return "";
        }
        return messages.stream()
                .map(OutputMessage::getText)
                .filter(t -> t != null && !t.isEmpty())
                .collect(Collectors.joining());
    }

    /**
     * 导出工作区快照。
     *
     * <p>先在沙箱内把工作区打成 tar.gz，再通过二进制安全的 {@code files().readStream()} 取回；
     * 归档文件会在调用方关闭返回的流时删除。
     */
    @Override
    protected InputStream doPersistWorkspace() throws Exception {
        requireHandle();
        String archivePath = TMP_ARCHIVE_PREFIX + UUID.randomUUID() + ".tar.gz";
        execOrThrow(
                "tar -czf " + shellQuote(archivePath) + " -C "
                        + shellQuote(sandboxState.getWorkspaceRoot()) + " .",
                TAR_TIMEOUT_SECONDS);

        final InputStream raw = handle.files().readStream(archivePath);
        // 调用方读完流之后，顺带删除沙箱内的临时归档。
        return new FilterInputStream(raw) {
            @Override
            public void close() throws IOException {
                try {
                    super.close();
                } finally {
                    deleteQuietly(archivePath);
                }
            }
        };
    }

    /**
     * 从快照恢复工作区。
     *
     * <p>与导出相反：先把归档字节直接写入沙箱（{@code WriteEntry.data} 声明为 {@code Object}，
     * 直接传 {@code byte[]} 即可保证二进制不被破坏），再在沙箱内解包。
     */
    @Override
    protected void doHydrateWorkspace(InputStream archive) throws Exception {
        requireHandle();
        byte[] bytes = archive.readAllBytes();
        String archivePath = TMP_ARCHIVE_PREFIX + UUID.randomUUID() + ".tar.gz";

        try {
            handle.files()
                    .writeFile(
                            WriteEntry.builder()
                                    .path(archivePath)
                                    // data 声明为 Object，可直接接收 byte[]，SDK 原生按二进制处理。
                                    // 注意：不要用 encoding("base64") —— 该字段是字符集名，
                                    // 服务端会执行 Charset.forName(encoding)，传 "base64" 将抛
                                    // UnsupportedCharsetException。
                                    .data(bytes)
                                    .build());
            execOrThrow(
                    "mkdir -p "
                            + shellQuote(sandboxState.getWorkspaceRoot())
                            + " && tar -xzf "
                            + shellQuote(archivePath)
                            + " -C "
                            + shellQuote(sandboxState.getWorkspaceRoot()),
                    TAR_TIMEOUT_SECONDS);
        } finally {
            // 无论解包成功与否，都清理沙箱内的临时归档。
            deleteQuietly(archivePath);
        }
    }

    /** 初始化工作区目录（幂等，已存在时不报错）。 */
    @Override
    protected void doSetupWorkspace() throws Exception {
        execOrThrow("mkdir -p " + shellQuote(sandboxState.getWorkspaceRoot()), 30);
    }

    /** 销毁工作区；失败仅记日志，不向上抛出，避免阻断整体关闭流程。 */
    @Override
    protected void doDestroyWorkspace() throws Exception {
        try {
            execOrThrow("rm -rf " + shellQuote(sandboxState.getWorkspaceRoot()), 30);
        } catch (Exception e) {
            log.warn(
                    "[sandbox-opensandbox] Failed to destroy workspace {}: {}",
                    sandboxState.getWorkspaceRoot(),
                    e.getMessage());
        }
    }

    /** 返回沙箱内的工作区根路径。 */
    @Override
    protected String getWorkspaceRoot() {
        return sandboxState.getWorkspaceRoot();
    }

    // ------------------------------------------------------------------
    // SandboxFileTransfer —— 单文件走 files() API 的快路径
    // ------------------------------------------------------------------

    /** 仅支持绝对路径的单文件传输；相对路径交给基类的通用实现。 */
    @Override
    public boolean supportsFileTransfer(String path) {
        return notBlank(path) && path.startsWith("/");
    }

    /** 上传单个文件；内容以 base64 写入，保证二进制安全。 */
    @Override
    public void uploadFile(String path, byte[] content) throws Exception {
        requireHandle();
        handle.files()
                .writeFile(
                        WriteEntry.builder()
                                .path(path)
                                // 同上：data 直接接收 byte[]，无需 base64 编码。
                                .data(content)
                                .build());
    }

    /** 下载单个文件，直接返回字节数组。 */
    @Override
    public byte[] downloadFile(String path) throws Exception {
        requireHandle();
        return handle.files().readByteArray(path);
    }

    // ------------------------------------------------------------------
    // 工具方法
    // ------------------------------------------------------------------

    /** 执行命令，并在退出码非零时抛出 {@link SandboxException.ExecException}。 */
    private void execOrThrow(String command, int timeoutSeconds) throws Exception {
        ExecResult result = execRaw(command, timeoutSeconds);
        if (!result.ok()) {
            throw new SandboxException.ExecException(
                    result.exitCode(), result.stdout(), result.stderr());
        }
    }

    /** 校验句柄可用；未调用 {@code start()} 就使用沙箱时快速失败。 */
    private void requireHandle() {
        Sandbox current = this.handle;
        if (current == null) {
            throw new IllegalStateException(
                    "OpenSandbox handle is not available; call start() before using the sandbox");
        }
    }

    /** 尽力删除沙箱内的临时文件；任何失败都只记 debug 日志，不影响主流程。 */
    private void deleteQuietly(String path) {
        Sandbox current = this.handle;
        if (current == null) {
            return;
        }
        try {
            current.files().deleteFiles(List.of(path));
        } catch (Exception e) {
            log.debug("[sandbox-opensandbox] Failed to delete staging archive {}: {}", path, e.getMessage());
        }
    }

    /** 以单引号包裹并转义，防止路径中的特殊字符影响 shell 解析。 */
    private static String shellQuote(String value) {
        return "'" + value.replace("'", "'\\''") + "'";
    }

    /** 判断字符串非 null 且非空白。 */
    private static boolean notBlank(String value) {
        return value != null && !value.isBlank();
    }

    /** 暴露给测试与诊断使用的环境变量快照。 */
    Map<String, String> environmentSnapshot() {
        return Map.copyOf(sandboxState.getEnvironment());
    }
}
