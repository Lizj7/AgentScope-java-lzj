package com.hzbank.risk.newsagent.service.sandbox.opensandbox;

import com.hzbank.risk.newsagent.util.LogSupport;

import java.io.FilterInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Path;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.time.Duration;
import java.time.Instant;
import java.time.OffsetDateTime;
import java.util.ArrayList;
import java.util.HexFormat;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.function.Consumer;
import java.util.regex.Pattern;
import java.util.stream.Collectors;

import com.alibaba.opensandbox.sandbox.Sandbox;
import com.alibaba.opensandbox.sandbox.SandboxManager;
import com.alibaba.opensandbox.sandbox.config.ConnectionConfig;
import com.alibaba.opensandbox.sandbox.domain.exceptions.SandboxApiException;
import com.alibaba.opensandbox.sandbox.domain.models.execd.executions.Execution;
import com.alibaba.opensandbox.sandbox.domain.models.execd.executions.OutputMessage;
import com.alibaba.opensandbox.sandbox.domain.models.execd.executions.RunCommandRequest;
import com.alibaba.opensandbox.sandbox.domain.models.execd.filesystem.WriteEntry;
import com.alibaba.opensandbox.sandbox.domain.models.sandboxes.Host;
import com.alibaba.opensandbox.sandbox.domain.models.sandboxes.PVC;
import com.alibaba.opensandbox.sandbox.domain.models.sandboxes.SandboxRenewResponse;
import com.alibaba.opensandbox.sandbox.domain.models.sandboxes.Volume;

import io.agentscope.core.agent.RuntimeContext;
import io.agentscope.harness.agent.sandbox.AbstractBaseSandbox;
import io.agentscope.harness.agent.sandbox.ExecResult;
import io.agentscope.harness.agent.sandbox.SandboxException;
import io.agentscope.harness.agent.sandbox.SandboxFileTransfer;
import lombok.AccessLevel;
import lombok.Data;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.RequiredArgsConstructor;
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
@Getter
public class OpenSandboxSandbox extends AbstractBaseSandbox implements SandboxFileTransfer {

    /** 存放 tar 归档的沙箱内临时路径前缀；关闭时会清理。 */
    private static final String TMP_ARCHIVE_PREFIX = "/tmp/agentscope-ws-";

    /** tar 打包/解包的超时时间，单位秒。 */
    private static final int TAR_TIMEOUT_SECONDS = 120;

    /** OpenSandbox / Kubernetes metadata label 值最大长度。 */
    private static final int MAX_METADATA_LABEL_LENGTH = 63;

    /** metadata label 降级或截断时附加的短哈希长度（hex 字符数）。 */
    private static final int METADATA_LABEL_HASH_LENGTH = 12;

    /** OpenSandbox / Kubernetes metadata label 值严格合规正则。 */
    private static final Pattern VALID_METADATA_LABEL_VALUE =
            Pattern.compile("^[A-Za-z0-9]([-A-Za-z0-9_.]{0,61}[A-Za-z0-9])?$");

    /** 非法 metadata label 字符匹配（除 ASCII 字母、数字及 '-', '_', '.' 外）。 */
    private static final Pattern INVALID_METADATA_LABEL_CHARS = Pattern.compile("[^A-Za-z0-9._-]+");

    /** 连续横杠折叠匹配。 */
    private static final Pattern CONSECUTIVE_DASHES = Pattern.compile("-{2,}");

    /** 去除首尾非 ASCII 字母数字字符匹配。 */
    private static final Pattern EDGE_NON_ALNUM = Pattern.compile("^[^A-Za-z0-9]+|[^A-Za-z0-9]+$");

    /** 沙箱状态；真正的沙箱连接在 {@link #start()} 时建立。 */
    private final OpenSandboxState sandboxState;

    /** 仅供当前句柄使用的连接凭据与生命周期回调。 */
    @Getter(AccessLevel.NONE)
    private final OpenSandboxClientOptions runtimeOptions;

    /** 活跃的 OpenSandbox 句柄；在 {@link #start()} 完成连接或创建之前为 {@code null}。 */
    private volatile Sandbox handle;

    /** 基于给定状态构造；须同时传给基类，故此处不能用 {@code @RequiredArgsConstructor} 替代。 */
    public OpenSandboxSandbox(OpenSandboxState state) {
        this(state, null);
    }

    /** 使用持久化状态和当前运行时配置创建句柄。 */
    OpenSandboxSandbox(OpenSandboxState state, OpenSandboxClientOptions runtimeOptions) {
        super(state);
        this.sandboxState = state;
        this.runtimeOptions = runtimeOptions != null ? runtimeOptions : new OpenSandboxClientOptions();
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
        long startNanos = System.nanoTime();
        ensureSandboxRunning();
        super.start();
        log.info("[沙箱] 沙箱工作区启动完成 sandboxId={} owned={} costMs={}",
                sandboxState.getSandboxId(), sandboxState.isSandboxOwned(), LogSupport.costMs(startNanos));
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
        String currentSandboxId = sandboxState.getSandboxId();
        long startNanos = System.nanoTime();
        try {
            if (sandboxState.isSandboxOwned()) {
                // 本适配层创建的沙箱：当前实现不在此处 kill/pause，仅释放句柄；
                // 容器由异步挂起释放、用户取消、僵尸回收或 TTL 到期等其他路径销毁。
                log.info("[沙箱] 运行收尾释放沙箱句柄 sandboxId={} owned=true action=仅释放句柄未主动销毁"
                        + " reason=SDK沙箱生命周期结束", currentSandboxId);
//                log.info(
//                        "[sandbox-opensandbox] Killing sandbox: {}. Stack trace:",
//                        currentSandboxId,
//                        new Exception("Shutdown call stack"));
//                current.pause();
//                log.info("[sandbox-opensandbox] Sandbox paused 1: {}", currentSandboxId);
            } else {
                // 外部注入的沙箱：仅暂停，保留给调用方复用。
                current.pause();
                log.info(
                        "[沙箱] 已暂停外部注入沙箱 sandboxId={} owned=false reason=SDK沙箱生命周期结束 costMs={}",
                        currentSandboxId, LogSupport.costMs(startNanos));
            }
        } catch (Exception e) {
            // 释放失败不应阻断关闭流程，记日志后继续释放句柄。
            log.warn(
                    "[沙箱] 释放沙箱失败，继续释放句柄 sandboxId={} costMs={} error={}",
                    currentSandboxId,
                    LogSupport.costMs(startNanos),
                    LogSupport.error(e));
        } finally {
            try {
//                log.warn("[sandbox-opensandbox] will close: {}");
//                current.close();
            } catch (Exception e) {
                log.warn("[沙箱] 关闭沙箱句柄失败 sandboxId={} error={}", currentSandboxId, LogSupport.error(e));
            }
            this.handle = null;
            if (sandboxState.isSandboxOwned()) {
                notifySandboxDestroyed(currentSandboxId);
            }
        }
    }

    /** 优先重连既有沙箱，仅在服务端确认沙箱不存在时创建替代实例。 */
    void ensureSandboxRunning() {
        String existingId = sandboxState.getSandboxId();
        long startNanos = System.nanoTime();

        if (notBlank(existingId)) {
            Sandbox existing = null;
            try {
                existing = connect(existingId);
            } catch (SandboxApiException exception) {
                if (!Integer.valueOf(404).equals(exception.getStatusCode())
                        || !isSandboxMissing(existingId)) {
                    log.error("[沙箱] 重连已有沙箱失败 sandboxId={} status={} costMs={}",
                            existingId, exception.getStatusCode(), LogSupport.costMs(startNanos), exception);
                    throw exception;
                }
                log.warn("[沙箱] 已有沙箱在服务端不存在，降级重建 sandboxId={} costMs={}",
                        existingId, LogSupport.costMs(startNanos));
            }
            if (existing != null) {
                this.handle = existing;
                log.info("[沙箱] 重连已有沙箱成功 sandboxId={} expiresAt={} costMs={}",
                        existingId, sandboxState.getExpiresAt(), LogSupport.costMs(startNanos));
                notifySandboxCreated(existingId);
                notifySandboxReady();
                return;
            }
        }

        log.info("[沙箱] 开始创建沙箱 image={} workspaceRoot={} volumesCount={}",
                sandboxState.getImage(),
                sandboxState.getWorkspaceRoot(),
                sandboxState.getVolumes() == null ? 0 : sandboxState.getVolumes().size());
        Sandbox created;
        try {
            created = createSandbox();
        } catch (RuntimeException exception) {
            log.error("[沙箱] 创建沙箱失败 image={} costMs={}", sandboxState.getImage(),
                    LogSupport.costMs(startNanos), exception);
            throw exception;
        }
        this.handle = created;
        sandboxState.setSandboxId(created.getId());
        sandboxState.setWorkspaceRootReady(false);
        notifySandboxCreated(created.getId());
        notifySandboxReady();
        log.info(
                "[沙箱] 沙箱创建成功 sandboxId={} expiresAt={} costMs={}",
                created.getId(),
                sandboxState.getExpiresAt(),
                LogSupport.costMs(startNanos));
    }

    // ------------------------------------------------------------------
    // 续期
    // ------------------------------------------------------------------

    /**
     * 调用 OpenSandbox SDK 续期当前沙箱 TTL。
     *
     * @param extension 续期时长，例如 {@code Duration.ofHours(1)}
     * @return 续期后服务端返回的到期时间
     */
    public OffsetDateTime renew(Duration extension) {
        Sandbox current = this.handle;
        if (current == null) {
            throw new IllegalStateException(
                    "Sandbox not started, cannot renew: " + sandboxState.getSandboxId());
        }
        long startNanos = System.nanoTime();
        SandboxRenewResponse response = current.renew(extension);
        sandboxState.setExpiresAt(response.getExpiresAt());
        sandboxState.setLastRenewalAt(Instant.now());
        sandboxState.setRenewalFailures(0);
        log.info(
                "[沙箱续期] 续期成功 sandboxId={} newExpiresAt={} extension={} costMs={}",
                sandboxState.getSandboxId(),
                response.getExpiresAt(),
                extension,
                LogSupport.costMs(startNanos));
        return response.getExpiresAt();
    }

    /**
     * 检查到期时间，如果即将到期则续期。
     *
     * @param renewBeforeMinutes 提前多少分钟续期（例如 5 表示到期前 5 分钟触发续期）
     * @param extension          续期时长
     * @return 是否执行了续期
     */
    public boolean renewIfDue(int renewBeforeMinutes, Duration extension) {
        OffsetDateTime expiresAt = sandboxState.getExpiresAt();
        if (expiresAt == null) {
            log.warn(
                    "[沙箱续期] 沙箱缺少到期时间，跳过续期检查 sandboxId={}",
                    sandboxState.getSandboxId());
            return false;
        }
        OffsetDateTime threshold = expiresAt.minusMinutes(renewBeforeMinutes);
        if (OffsetDateTime.now().isBefore(threshold)) {
            return false;
        }
        renew(extension);
        return true;
    }

    /** 安全触发沙箱创建/重连成功回调，异常仅记告警不阻断沙箱启动。 */
    private void notifySandboxCreated(String sandboxId) {
        Consumer<String> callback = runtimeOptions.getOnSandboxCreated();
        if (!notBlank(sandboxId) || callback == null) {
            return;
        }
        try {
            callback.accept(sandboxId);
        } catch (RuntimeException e) {
            log.warn(
                    "[沙箱] 沙箱创建/重连回调执行失败 sandboxId={} error={}",
                    sandboxId,
                    LogSupport.error(e));
        }
    }

    /** 安全触发沙箱就绪回调，异常仅记告警不阻断沙箱启动。 */
    private void notifySandboxReady() {
        Consumer<OpenSandboxSandbox> callback = runtimeOptions.getOnSandboxReady();
        if (callback == null) {
            return;
        }
        try {
            callback.accept(this);
        } catch (RuntimeException e) {
            log.warn(
                    "[沙箱] 沙箱就绪回调执行失败 sandboxId={} error={}",
                    sandboxState.getSandboxId(),
                    LogSupport.error(e));
        }
    }

    /** 安全触发沙箱销毁回调，异常仅记告警不阻断关闭流程。 */
    private void notifySandboxDestroyed(String sandboxId) {
        Consumer<String> callback = runtimeOptions.getOnSandboxDestroyed();
        if (callback == null) {
            return;
        }
        try {
            callback.accept(sandboxId);
        } catch (RuntimeException e) {
            log.warn(
                    "[沙箱] 沙箱销毁回调执行失败 sandboxId={} error={}",
                    sandboxId,
                    LogSupport.error(e));
        }
    }

    /** 用沙箱详情接口确认实例不存在，排除重连过程中其他端点返回的 404。 */
    boolean isSandboxMissing(String sandboxId) {
        try (SandboxManager manager = SandboxManager.builder()
                .connectionConfig(buildConnectionConfig()).build()) {
            try {
                manager.getSandboxInfo(sandboxId);
                return false;
            } catch (SandboxApiException exception) {
                if (Integer.valueOf(404).equals(exception.getStatusCode())) {
                    return true;
                }
                throw exception;
            }
        }
    }

    /** 按沙箱 id 重连既有沙箱。 */
    Sandbox connect(String sandboxId) {
        Sandbox existing = Sandbox.connector()
                .sandboxId(sandboxId)
                .connectionConfig(buildConnectionConfig())
                .connect();
        sandboxState.setExpiresAt(existing.getInfo().getExpiresAt());
        sandboxState.setLastRenewalAt(Instant.now());
        return existing;
    }

    /** 新建沙箱；状态中已固化的镜像、最小挂载卷、TTL、元数据、资源与扩展参数在此重放。 */
    Sandbox createSandbox() {
        Sandbox.Builder builder = Sandbox.builder().connectionConfig(buildConnectionConfig());

        if (notBlank(sandboxState.getImage())) {
            builder.image(sandboxState.getImage());
        }
        if (sandboxState.getEnvironment() != null && !sandboxState.getEnvironment().isEmpty()) {
            builder.env(sandboxState.getEnvironment());
        }
        List<Volume> volumes = buildVolumes(sandboxState.getVolumes());
        Map<String, String> effectiveExtensions =
                filterExtensionsForVolumes(sandboxState.getExtensions(), !volumes.isEmpty());
        if (!effectiveExtensions.isEmpty()) {
            builder.extensions(effectiveExtensions);
        }
        Map<String, String> effectiveMetadata = sanitizeMetadataLabels(sandboxState.getMetadata());
        if (!effectiveMetadata.isEmpty()) {
            builder.metadata(effectiveMetadata);
        }
        if (!volumes.isEmpty()) {
            builder.volumes(volumes);
        }
        Sandbox created = builder.build();
        sandboxState.setExpiresAt(created.getInfo().getExpiresAt());
        sandboxState.setLastRenewalAt(Instant.now());
        log.info(
                "[沙箱] 沙箱实例已由服务端创建 sandboxId={} image={} workspaceRoot={} volumesCount={}"
                        + " extensionKeys={} expiresAt={}",
                created.getId(),
                sandboxState.getImage(),
                sandboxState.getWorkspaceRoot(),
                volumes.size(),
                effectiveExtensions.keySet(),
                created.getInfo().getExpiresAt());
        return created;
    }

    /**
     * 过滤沙箱扩展参数：当存在 {@code volumes} 挂载时强制剔除池化参数 {@code poolRef}，
     * 避免内网 OpenSandbox BatchSandbox 服务端因 poolRef 与 volumes 互斥拒绝创建。
     */
    static Map<String, String> filterExtensionsForVolumes(
            Map<String, String> extensions, boolean hasVolumes) {
        if (extensions == null || extensions.isEmpty()) {
            return Map.of();
        }
        Map<String, String> filtered = new LinkedHashMap<>();
        extensions.forEach(
                (key, value) -> {
                    if (!notBlank(key) || !notBlank(value)) {
                        return;
                    }
                    if (hasVolumes && "poolRef".equalsIgnoreCase(key.trim())) {
                        log.warn(
                                "[沙箱] 存在存储卷挂载，忽略互斥的池化参数 poolRef={}",
                                value.trim());
                        return;
                    }
                    filtered.put(key.trim(), value.trim());
                });
        return filtered;
    }

    /**
     * 清洗沙箱元数据标签，确保所有 value 严格符合 OpenSandbox / Kubernetes Label 规范
     * （最长 63 字符、首尾为 ASCII 字母或数字、仅含 {@code [A-Za-z0-9-_.]}）。
     */
    public static Map<String, String> sanitizeMetadataLabels(Map<String, String> metadata) {
        if (metadata == null || metadata.isEmpty()) {
            return Map.of();
        }
        Map<String, String> sanitized = new LinkedHashMap<>();
        metadata.forEach(
                (key, value) -> {
                    if (!notBlank(key) || !notBlank(value)) {
                        return;
                    }
                    String normalizedKey = key.trim();
                    String normalizedValue = sanitizeMetadataLabelValue(value);
                    if (notBlank(normalizedValue)) {
                        if (!normalizedValue.equals(value.trim())) {
                            log.debug(
                                    "[沙箱] 清洗元数据标签 key={} from={} to={}",
                                    normalizedKey,
                                    LogSupport.summary(value),
                                    normalizedValue);
                        }
                        sanitized.put(normalizedKey, normalizedValue);
                    }
                });
        return sanitized;
    }

    /**
     * 将单个元数据标签值清洗为严格符合 {@code ^[A-Za-z0-9]([-A-Za-z0-9_.]{0,61}[A-Za-z0-9])?$} 的值：
     * 纯合规 ASCII 原值直接保留；非法字符转为横杠并去首尾非字母数字；为空时降级为确定性短哈希；
     * 超过 63 字符时截断并附加短哈希保证唯一且以字母数字结尾。
     */
    public static String sanitizeMetadataLabelValue(String raw) {
        if (!notBlank(raw)) {
            return null;
        }
        String trimmed = raw.trim();
        if (VALID_METADATA_LABEL_VALUE.matcher(trimmed).matches()) {
            return trimmed;
        }
        String cleaned = INVALID_METADATA_LABEL_CHARS.matcher(trimmed).replaceAll("-");
        cleaned = CONSECUTIVE_DASHES.matcher(cleaned).replaceAll("-");
        cleaned = EDGE_NON_ALNUM.matcher(cleaned).replaceAll("");
        if (cleaned.isEmpty()) {
            return "h-" + shortSha256Hex(trimmed);
        }
        if (cleaned.length() > MAX_METADATA_LABEL_LENGTH) {
            String hash = shortSha256Hex(trimmed);
            int maxPrefixLength = MAX_METADATA_LABEL_LENGTH - 1 - METADATA_LABEL_HASH_LENGTH;
            String prefix = cleaned.substring(0, Math.min(cleaned.length(), maxPrefixLength));
            prefix = EDGE_NON_ALNUM.matcher(prefix).replaceAll("");
            if (prefix.isEmpty()) {
                return "h-" + hash;
            }
            return prefix + "-" + hash;
        }
        return cleaned;
    }

    /** 计算原始字符串的确定性 SHA-256 短十六进制摘要，用于非法或超长标签值兜底。 */
    private static String shortSha256Hex(String input) {
        try {
            MessageDigest digest = MessageDigest.getInstance("SHA-256");
            byte[] bytes = digest.digest(input.getBytes(StandardCharsets.UTF_8));
            return HexFormat.of().formatHex(bytes).substring(0, METADATA_LABEL_HASH_LENGTH);
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException("SHA-256 algorithm unavailable", e);
        }
    }

    /**
     * 把状态中的声明式存储卷列表转换为 SDK {@link Volume} 列表（对齐内网 BatchSandbox 规范）。
     *
     * <p>支持两种存储后端（二选一）：
     * <ul>
     *   <li>{@code claimName}（内网 K8s PVC + 可选 {@code subPath}）：锁定当前任务子树，禁止路径穿越；</li>
     *   <li>{@code hostPath}（本地 Docker 绑定挂载）：将宿主机目录挂载到容器 {@code mountPath}，禁止路径穿越。</li>
     * </ul>
     * {@code name}、{@code mountPath} 或存储后端缺失的条目视为未配置完成：跳过并告警，不阻断其他合法卷。
     */
    static List<Volume> buildVolumes(List<VolumeMount> mounts) {
        if (mounts == null || mounts.isEmpty()) {
            return List.of();
        }
        List<Volume> result = new ArrayList<>();
        for (VolumeMount mount : mounts) {
            if (mount == null || !notBlank(mount.getName()) || !notBlank(mount.getMountPath())) {
                log.warn("[沙箱] 跳过配置不完整的存储卷定义 mount={}", LogSupport.summary(mount));
                continue;
            }
            boolean hasClaim = notBlank(mount.getClaimName());
            boolean hasHost = notBlank(mount.getHostPath());
            if (!hasClaim && !hasHost) {
                log.warn("[沙箱] 跳过缺少存储后端的存储卷定义 mount={}", LogSupport.summary(mount));
                continue;
            }
            if (hasClaim && hasHost) {
                throw new IllegalArgumentException(
                        "存储卷不能同时配置 claimName 与 hostPath: " + mount.getName());
            }

            String mountPath = mount.getMountPath().trim();
            if (!mountPath.startsWith("/") || mountPath.contains("..") || mountPath.contains("\0")) {
                throw new IllegalArgumentException("非法沙箱容器挂载路径: " + mount.getMountPath());
            }

            if (hasClaim) {
                String subPath = mount.getSubPath();
                if (notBlank(subPath)) {
                    String trimmedSub = subPath.trim();
                    if (trimmedSub.contains("..")
                            || trimmedSub.startsWith("/")
                            || trimmedSub.contains("\0")) {
                        throw new IllegalArgumentException("非法沙箱 PVC subPath: " + subPath);
                    }
                }
                Volume.Builder vb =
                        Volume.builder()
                                .name(mount.getName().trim())
                                .pvc(PVC.of(mount.getClaimName().trim()))
                                .mountPath(mountPath)
                                .readOnly(mount.isReadOnly());
                if (notBlank(subPath)) {
                    vb.subPath(subPath.trim());
                }
                result.add(vb.build());
            } else {
                String trimmedHost = mount.getHostPath().trim();
                if (trimmedHost.contains("..") || trimmedHost.contains("\0")) {
                    throw new IllegalArgumentException(
                            "非法沙箱宿主机挂载路径: " + mount.getHostPath());
                }
                result.add(
                        Volume.builder()
                                .name(mount.getName().trim())
                                .host(Host.of(trimmedHost))
                                .mountPath(mountPath)
                                .readOnly(mount.isReadOnly())
                                .build());
            }
        }
        return result;
    }

    /** 从持久化状态获取连接地址，从运行时配置获取 API Key。 */
    ConnectionConfig buildConnectionConfig() {
        ConnectionConfig.Builder builder = ConnectionConfig.builder();
        if (notBlank(sandboxState.getDomain())) {
            builder.domain(sandboxState.getDomain());
        }
        if (notBlank(sandboxState.getProtocol())) {
            builder.protocol(sandboxState.getProtocol());
        }
        String apiKey = runtimeOptions.getApiKey();
        if (notBlank(apiKey)) {
            builder.apiKey(apiKey);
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
        long startNanos = System.nanoTime();
        String mapped = SandboxWorkspacePathResolver.remapLegacyWorkspaceInCommand(
                command, sandboxState.getWorkspaceRoot());
        if (!mapped.equals(command)) {
            log.warn("[沙箱] 沙箱命令中的旧工作根已映射 sandboxId={} workspaceRoot={}",
                    sandboxState.getSandboxId(), sandboxState.getWorkspaceRoot());
        }
        Execution execution;
        try {
            execution =
                    handle.commands()
                            .run(
                                    RunCommandRequest.builder()
                                            .command(mapped)
                                            .workingDirectory(sandboxState.getWorkspaceRoot())
                                            .timeout(Duration.ofSeconds(timeoutSeconds))
                                            .build());
        } catch (Exception exception) {
            log.error("[沙箱] 命令执行异常 sandboxId={} cmdSummary={} timeoutSeconds={} costMs={}",
                    sandboxState.getSandboxId(), LogSupport.command(mapped), timeoutSeconds,
                    LogSupport.costMs(startNanos), exception);
            throw exception;
        }

        // logs 是文本通道，逐条拼接 stdout / stderr。
        String stdout = collectOutput(execution.getLogs().getStdout());
        String stderr = collectOutput(execution.getLogs().getStderr());

        Integer exitCode = execution.getExitCode();
        if (exitCode == null) {
            // 服务端未返回终态 —— 视为失败，而不是静默当作成功。
            String detail = execution.getError() != null ? execution.getError().getValue() : "";
            log.warn("[沙箱] 命令未返回退出码，按失败处理 sandboxId={} cmdSummary={} costMs={}",
                    sandboxState.getSandboxId(), LogSupport.command(mapped), LogSupport.costMs(startNanos));
            return new ExecResult(-1, stdout, stderr.isBlank() ? detail : stderr, false);
        }
        if (exitCode == 0) {
            log.info("[沙箱] 命令执行完成 sandboxId={} cmdSummary={} exitCode=0 costMs={}",
                    sandboxState.getSandboxId(), LogSupport.command(mapped), LogSupport.costMs(startNanos));
        } else {
            log.warn("[沙箱] 命令非零退出 sandboxId={} cmdSummary={} exitCode={} stderrLen={} costMs={}",
                    sandboxState.getSandboxId(), LogSupport.command(mapped), exitCode, stderr.length(),
                    LogSupport.costMs(startNanos));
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
        String root = SandboxWorkspacePathResolver.normalizeWorkspaceRoot(sandboxState.getWorkspaceRoot());
        execOrThrow("mkdir -p " + shellQuote(root), 30);
        if (sandboxState.isVerifyMountedWorkspace()) {
            verifyMountedWorkspace(Path.of(root));
        }
    }

    /** 一次往返检查所有挂载文件，逐项收集失败路径，避免首个失败遮蔽其他缺项。 */
    private void verifyMountedWorkspace(Path root) throws Exception {
        String work = shellQuote(root.resolve("work").toString());
        StringBuilder probe = new StringBuilder("failed=0\nmkdir -p ").append(work)
                .append(" && test -d ").append(work).append(" && test -w ").append(work)
                .append(" || { printf '%s\\n' ").append(work).append("; failed=1; }\n");
        for (String relative : sandboxState.getRequiredWorkspaceFiles()) {
            if (relative == null || relative.isBlank() || relative.startsWith("/")
                    || relative.contains("..") || relative.contains("\0")) {
                throw new IllegalArgumentException("非法沙箱挂载探针相对路径：" + relative);
            }
            String file = shellQuote(root.resolve(relative).toString());
            probe.append("test -r ").append(file).append(" && test -f ").append(file)
                    .append(" || { printf '%s\\n' ").append(file).append("; failed=1; }\n");
        }
        ExecResult result = execRaw(probe.append("exit \"$failed\"").toString(), 30);
        if (!result.ok()) {
            throw new IllegalStateException("沙箱挂载检查失败，工作目录不可写或以下文件缺失、不可读：\n"
                    + result.stdout() + result.stderr());
        }
    }

    /** 销毁工作区；挂载外部 NAS/宿主机目录时严禁 rm -rf 以保护任务归档产物与台账。 */
    @Override
    protected void doDestroyWorkspace() throws Exception {
        if (sandboxState.hasMountedWorkspace()) {
            log.debug(
                    "[沙箱] 工作区为外部挂载目录，跳过 rm -rf sandboxId={} workspaceRoot={}",
                    sandboxState.getSandboxId(),
                    sandboxState.getWorkspaceRoot());
            return;
        }
        try {
            execOrThrow("rm -rf " + shellQuote(sandboxState.getWorkspaceRoot()), 30);
        } catch (Exception e) {
            log.warn(
                    "[沙箱] 销毁工作区失败 sandboxId={} workspaceRoot={} error={}",
                    sandboxState.getSandboxId(),
                    sandboxState.getWorkspaceRoot(),
                    LogSupport.error(e));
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
        long startNanos = System.nanoTime();
        String target = remapTransferPath(path);
        int bytes = content == null ? 0 : content.length;
        try {
            handle.files()
                    .writeFile(
                            WriteEntry.builder()
                                    .path(target)
                                    // 同上：data 直接接收 byte[]，无需 base64 编码。
                                    .data(content)
                                    .build());
        } catch (Exception exception) {
            log.error("[沙箱] 上传文件失败 sandboxId={} path={} bytes={} costMs={}",
                    sandboxState.getSandboxId(), LogSupport.summary(target), bytes,
                    LogSupport.costMs(startNanos), exception);
            throw exception;
        }
        log.debug("[沙箱] 上传文件完成 sandboxId={} path={} bytes={} costMs={}",
                sandboxState.getSandboxId(), LogSupport.summary(target), bytes, LogSupport.costMs(startNanos));
    }

    /** 下载单个文件，直接返回字节数组。 */
    @Override
    public byte[] downloadFile(String path) throws Exception {
        requireHandle();
        long startNanos = System.nanoTime();
        String target = remapTransferPath(path);
        try {
            byte[] content = handle.files().readByteArray(target);
            log.debug("[沙箱] 下载文件完成 sandboxId={} path={} bytes={} costMs={}",
                    sandboxState.getSandboxId(), LogSupport.summary(target),
                    content == null ? 0 : content.length, LogSupport.costMs(startNanos));
            return content;
        } catch (Exception exception) {
            log.error("[沙箱] 下载文件失败 sandboxId={} path={} costMs={}",
                    sandboxState.getSandboxId(), LogSupport.summary(target), LogSupport.costMs(startNanos),
                    exception);
            throw exception;
        }
    }

    /** 保留迁移告警，避免记录文件内容和命令参数。 */
    private String remapTransferPath(String path) {
        String mapped = SandboxWorkspacePathResolver.remapLegacyWorkspacePath(path, sandboxState.getWorkspaceRoot());
        if (mapped != null && !mapped.equals(path)) {
            log.warn("[沙箱] 沙箱文件传输的旧工作根已映射 sandboxId={} workspaceRoot={}",
                    sandboxState.getSandboxId(), sandboxState.getWorkspaceRoot());
        }
        return mapped;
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
            log.debug("[沙箱] 删除沙箱临时归档失败 sandboxId={} path={} error={}",
                    sandboxState.getSandboxId(), path, LogSupport.error(e));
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

