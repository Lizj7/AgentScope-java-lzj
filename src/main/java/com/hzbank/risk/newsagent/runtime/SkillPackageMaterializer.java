package com.hzbank.risk.newsagent.runtime;

import com.hzbank.risk.newsagent.common.platform.constant.ErrorMessages;
import com.hzbank.risk.newsagent.common.platform.constant.ResourceLimits;
import com.hzbank.risk.newsagent.runtime.RuntimeModels.SkillAsset;
import com.hzbank.risk.newsagent.runtime.RuntimeModels.SkillPackage;
import com.hzbank.risk.newsagent.service.sandbox.opensandbox.VolumeMount;
import com.fasterxml.jackson.databind.ObjectMapper;

import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.AtomicMoveNotSupportedException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HexFormat;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/** SkillPackageMaterializer 类型，封装当前模块的数据与行为。 */
@Slf4j
@Component
@lombok.RequiredArgsConstructor
public class SkillPackageMaterializer {

    private final ObjectMapper objectMapper;

    /** NAS 工作区根目录，直接复用 nas.readWirte（不再维护独立 skill-cache / runtime-runs 目录）。 */
    @Value("${nas.readWirte}")
    private String workspaceRoot;

    /** SKILL.md 由 markdown 字段单独物化/校验，资产表中冗余的 SKILL.md 行不参与摘要与校验。 */
    private static boolean isReservedSkillAsset(String relativePath) {
        return "SKILL.md".equals(relativePath);
    }

    /** 计算单个技能包（SKILL.md + 全部资源附件）的 SHA-256 摘要。 */
    public String packageChecksum(SkillPackage skill) {
        MessageDigest digest = sha256();
        update(digest, "SKILL.md");
        update(digest, skill.markdown());
        skill.assets().stream()
                .filter(asset -> !isReservedSkillAsset(asset.relativePath()))
                .sorted(Comparator.comparing(SkillAsset::relativePath))
                .forEach(
                        asset -> {
                            update(digest, asset.relativePath());
                            update(digest, asset.bytes());
                        });
        return HexFormat.of().formatHex(digest.digest());
    }

    /**
     * 解析并预建当前任务根目录 {@code {nas.readWirte}/{operNo}/{conversationId}/tasks/{sessionId}}，
     * 供子智能体 OpenSandbox 最小子树挂载（严格隔离在当前任务目录下，无法访问兄弟任务与归档区）。
     */
    public Path resolveTaskRootDir(String conversationId, String sessionId, String operNo) {
        String safeSession = safeComponent(sessionId, "session id");
        Path root = Path.of(workspaceRoot).toAbsolutePath().normalize();
        Path target = root;
        String safeOperNo = safeComponentOrNull(operNo, "operator id");
        if (safeOperNo != null) {
            target = target.resolve(safeOperNo);
        }
        String safeConversation = safeComponentOrNull(conversationId, "conversation id");
        if (safeConversation != null) {
            target = target.resolve(safeConversation);
        }
        Path taskRoot = target.resolve("tasks").resolve(safeSession).normalize();
        ensureContained(root, taskRoot);
        ensureDirectoryQuietly(root, taskRoot);
        ensureDirectoryQuietly(root, taskRoot.resolve("input").normalize());
        ensureDirectoryQuietly(root, taskRoot.resolve("work").normalize());
        ensureDirectoryQuietly(root, taskRoot.resolve("work").resolve("tool_results").normalize());
        ensureDirectoryQuietly(root, taskRoot.resolve("work").resolve("ledgers").normalize());
        ensureDirectoryQuietly(root, taskRoot.resolve("output").normalize());
        return taskRoot;
    }

    /**
     * 计算当前任务根目录相对于 {@code nas.readWirte} 的规范子路径（如 {@code operNo/convId/tasks/sessionId}），
     * 供内网 K8s PVC {@code subPath} 最小挂载使用。
     */
    public String resolveTaskRelativeSubPath(String conversationId, String sessionId, String operNo) {
        Path root = Path.of(workspaceRoot).toAbsolutePath().normalize();
        Path taskRoot = resolveTaskRootDir(conversationId, sessionId, operNo);
        return root.relativize(taskRoot).toString().replace('\\', '/');
    }

    /**
     * 解析并预建当前任务隔离工作目录 {@code {nas.readWirte}/{operNo}/{conversationId}/tasks/{sessionId}/work/}，
     * 供大工具结果落盘中间件与受控分页/台账工具使用（与归档给用户的 {@code output/} 同级隔离）。
     */
    public Path resolveTaskWorkDir(String conversationId, String sessionId, String operNo) {
        Path taskRoot = resolveTaskRootDir(conversationId, sessionId, operNo);
        return taskRoot.resolve("work").normalize();
    }

    /**
     * 为非只读动态存储卷在宿主机安全预建挂载源目录，防止 K8s PVC {@code subPath} 或 Docker {@code hostPath} 挂载因目录不存在而失败。
     *
     * <p>安全边界：绝不对容器内部路径（如 {@code /workspace}）盲目建目录；PVC 卷仅将落在 {@code nas.readWirte} 对应的
     * {@code workspaces/...} 子路径映射到宿主机真实 NAS 目录并校验防穿越。
     */
    public void ensureHostDirectoryForVolume(VolumeMount mount) {
        if (mount == null || mount.isReadOnly()) {
            return;
        }
        String hostPath = mount.getHostPath();
        if (hostPath != null && !hostPath.isBlank()) {
            String trimmed = hostPath.trim();
            if (trimmed.contains("..") || trimmed.contains("\0")) {
                log.warn("跳过非法宿主机挂载路径目录预建: {}", hostPath);
                return;
            }
            try {
                Path target = Path.of(trimmed).toAbsolutePath().normalize();
                Files.createDirectories(target);
                log.debug("Ensured host mount directory exists: {}", target);
            } catch (Exception e) {
                log.warn("预建宿主机挂载目录失败 {}: {}", trimmed, e.getMessage());
            }
            return;
        }

        String claimName = mount.getClaimName();
        if (claimName == null || claimName.isBlank()) {
            return;
        }
        Path wsRoot = Path.of(workspaceRoot).toAbsolutePath().normalize();
        String wsDirName = wsRoot.getFileName() != null ? wsRoot.getFileName().toString() : "";
        Path targetDir = null;

        String subPath = mount.getSubPath();
        if (subPath != null && !subPath.isBlank()) {
            String normalizedSub = subPath.trim().replace('\\', '/');
            if (normalizedSub.contains("..") || normalizedSub.contains("\0") || normalizedSub.startsWith("/")) {
                log.warn("跳过非法 PVC subPath 目录预建: {}", subPath);
                return;
            }
            if (!wsDirName.isEmpty() && normalizedSub.equals(wsDirName)) {
                targetDir = wsRoot;
            } else if (!wsDirName.isEmpty() && normalizedSub.startsWith(wsDirName + "/")) {
                String rel = normalizedSub.substring(wsDirName.length() + 1);
                Path candidate = wsRoot.resolve(rel).normalize();
                if (candidate.startsWith(wsRoot)) {
                    targetDir = candidate;
                }
            }
        }

        // 兼容 origin/sit 同构路径写法（mountPath 本身位于 nas.readWirte 之下）
        if (targetDir == null && mount.getMountPath() != null && !mount.getMountPath().isBlank()) {
            String trimmedMount = mount.getMountPath().trim();
            if (!trimmedMount.contains("..") && !trimmedMount.contains("\0")) {
                Path candidate = Path.of(trimmedMount).toAbsolutePath().normalize();
                if (candidate.startsWith(wsRoot)) {
                    targetDir = candidate;
                }
            }
        }

        if (targetDir != null) {
            try {
                ensureContained(wsRoot, targetDir);
                Files.createDirectories(targetDir);
                log.info("Ensured NAS mount directory exists: {}", targetDir);
            } catch (Exception e) {
                log.warn("预建 NAS 挂载目录失败 {}: {}", targetDir, e.getMessage());
            }
        }
    }

    /**
     * 为单次 agent run 直接物化隔离的 Skill 快照（含 SKILL.md 与 .py 等资源附件），
     * 原子落位到 {@code {nas.readWirte}/{operNo}/{conversationId}/tasks/{sessionId}/skills/}，
     * 供 OpenSandbox 挂载执行；同时预建四级目录 {@code supervisor/}、{@code input/}、{@code work/}、{@code output/}。
     *
     * <p>不再经过全局 {@code skill-cache} 中间缓存层，直接由内存中的 {@link SkillPackage} 一次性原子写盘并校验。
     *
     * @param conversationId chat 会话标识，可为 null（debug run / 直接 API 场景）
     * @param sessionId      agent 会话标识
     * @param operNo         当前操作员编号，可为 null
     * @param skills         本次会话固定的技能包列表
     * @return 各技能在快照内的目录路径列表（顺序与输入一致）
     */
    public List<Path> materializeRun(
            String conversationId, String sessionId, String operNo, List<SkillPackage> skills) {
        String safeSession = safeComponent(sessionId, "session id");
        Path root = Path.of(workspaceRoot).toAbsolutePath().normalize();
        // 对齐四级 NAS 隔离目录规范：
        // workspaces/{operNo}/{conversationId}/supervisor/
        // workspaces/{operNo}/{conversationId}/tasks/{sessionId}/{skills,input,work,output}/
        Path target = root;
        String safeOperNo = safeComponentOrNull(operNo, "operator id");
        if (safeOperNo != null) {
            target = target.resolve(safeOperNo);
        }
        String safeConversation = safeComponentOrNull(conversationId, "conversation id");
        if (safeConversation != null) {
            target = target.resolve(safeConversation);
            ensureDirectoryQuietly(root, target.resolve("supervisor").normalize());
        }
        Path taskRoot = target.resolve("tasks").resolve(safeSession).normalize();
        ensureDirectoryQuietly(root, taskRoot.resolve("input").normalize());
        ensureDirectoryQuietly(root, taskRoot.resolve("work").normalize());
        ensureDirectoryQuietly(root, taskRoot.resolve("output").normalize());
        target = taskRoot.resolve("skills").normalize();
        ensureContained(root, target);

        List<Map<String, Object>> entries = new ArrayList<>();
        Map<String, SkillPackage> skillByName = new LinkedHashMap<>();
        Map<String, String> checksumByName = new LinkedHashMap<>();
        for (SkillPackage skill : skills) {
            String name = safeComponent(skill.name(), "SKILL name");
            if (skillByName.containsKey(name)) {
                throw new IllegalStateException(
                        ErrorMessages.DUPLICATE_SKILL_NAME_IN_RUNTIME_SNAPSHOT + name);
            }
            String checksum = packageChecksum(skill);
            skillByName.put(name, skill);
            checksumByName.put(name, checksum);
            entries.add(
                    Map.of(
                            "name", name,
                            "skill_id", skill.skillId(),
                            "skill_version_id", skill.versionId(),
                            "version_no", skill.versionNo(),
                            "binding_role", skill.role(),
                            "package_checksum", checksum));
        }
        Map<String, Object> manifest = Map.of("version", 1, "skills", entries);
        if (Files.isDirectory(target)) {
            verifyRunSnapshot(target, manifest, skills);
            return skillByName.keySet().stream().map(target::resolve).toList();
        }
        Path staging = target.getParent().resolve(".skills." + UUID.randomUUID()).normalize();
        ensureContained(root, staging);
        try {
            Files.createDirectories(staging);
            for (Map.Entry<String, SkillPackage> entry : skillByName.entrySet()) {
                String name = entry.getKey();
                SkillPackage skill = entry.getValue();
                writeSkillPackage(staging.resolve(name), skill, checksumByName.get(name));
            }
            objectMapper
                    .writerWithDefaultPrettyPrinter()
                    .writeValue(staging.resolve(".snapshot.json").toFile(), manifest);
            move(staging, target);
            verifyRunSnapshot(target, manifest, skills);
            return skillByName.keySet().stream().map(target::resolve).toList();
        } catch (IOException exception) {
            deleteTree(staging);
            if (Files.isDirectory(target)) {
                verifyRunSnapshot(target, manifest, skills);
                return skillByName.keySet().stream().map(target::resolve).toList();
            }
            throw new IllegalStateException(
                    ErrorMessages.UNABLE_TO_MATERIALIZE_RUNTIME_SKILL_SNAPSHOT, exception);
        }
    }

    /** 将单个 SKILL 包（SKILL.md + 全部 .py/资源附件 + .package-checksum）写入目标目录。 */
    private void writeSkillPackage(Path skillDir, SkillPackage skill, String checksum) throws IOException {
        Files.createDirectories(skillDir);
        write(skillDir.resolve("SKILL.md"), skill.markdown());
        for (SkillAsset asset : skill.assets()) {
            if (isReservedSkillAsset(asset.relativePath())) {
                continue;
            }
            Path assetPath = safeRelative(skillDir, asset.relativePath());
            Files.createDirectories(assetPath.getParent());
            Files.write(assetPath, asset.bytes());
        }
        write(skillDir.resolve(".package-checksum"), checksum);
    }

    /** 处理 verifyPackage 对应的业务逻辑。 */
    private void verifyPackage(Path target, SkillPackage skill, String checksum) {
        log.info("Reading materialized skill package from disk for verification: {}", target);
        try {
            String stored =
                    Files.readString(target.resolve(".package-checksum"), StandardCharsets.UTF_8);
            log.info("Read .package-checksum from disk: {} (expected {})", stored, checksum);
            if (!checksum.equals(stored)
                    || !skill.markdown().equals(Files.readString(target.resolve("SKILL.md")))) {
                throw new IllegalStateException(
                        ErrorMessages.CACHED_SKILL_PACKAGE_CHECKSUM_MISMATCH + target);
            }
            for (SkillAsset asset : skill.assets()) {
                if (isReservedSkillAsset(asset.relativePath())) {
                    continue;
                }
                Path assetFile = safeRelative(target, asset.relativePath());
                log.info(
                        "Reading skill asset file from disk: {} ({} bytes expected)",
                        assetFile,
                        asset.bytes().length);
                byte[] content = Files.readAllBytes(assetFile);
                if (!java.util.Arrays.equals(asset.bytes(), content)) {
                    throw new IllegalStateException(
                            ErrorMessages.CACHED_SKILL_RESOURCE_MISMATCH + asset.relativePath());
                }
            }
        } catch (IOException exception) {
            throw new IllegalStateException(
                    ErrorMessages.INCOMPLETE_CACHED_SKILL_PACKAGE + target, exception);
        }
    }

    /** 处理 verifyRunSnapshot 对应的业务逻辑。 */
    private void verifyRunSnapshot(
            Path target, Map<String, Object> manifest, List<SkillPackage> skills) {
        verifyManifest(target.resolve(".snapshot.json"), manifest);
        // A valid manifest alone does not prove that a prior worker left the copied files intact.
        for (SkillPackage skill : skills) {
            verifyPackage(target.resolve(skill.name()), skill, packageChecksum(skill));
        }
    }

    /** 处理 verifyManifest 对应的业务逻辑。 */
    private void verifyManifest(Path path, Map<String, Object> expected) {
        try {
            @SuppressWarnings("unchecked")
            Map<String, Object> actual = objectMapper.readValue(path.toFile(), Map.class);
            if (!expected.equals(actual)) {
                throw new IllegalStateException(
                        ErrorMessages.RUNTIME_SKILL_SNAPSHOT_IS_IMMUTABLE + path.getParent());
            }
        } catch (IOException exception) {
            throw new IllegalStateException(
                    ErrorMessages.INVALID_RUNTIME_SKILL_SNAPSHOT + path.getParent(), exception);
        }
    }

    /** 处理 safeRelative 对应的业务逻辑。 */
    private Path safeRelative(Path root, String relative) {
        Path value = Path.of(relative);
        if (value.isAbsolute() || relative.isBlank()) {
            throw new IllegalArgumentException(ErrorMessages.SKILL_RESOURCE_PATH_MUST_BE_RELATIVE);
        }
        if (List.of("SKILL.md", ".package-checksum", ".snapshot.json").contains(relative)) {
            throw new IllegalArgumentException(
                    ErrorMessages.SKILL_RESOURCE_PATH_IS_RESERVED + relative);
        }
        Path resolved = root.resolve(value).normalize();
        ensureContained(root, resolved);
        return resolved;
    }

    /** 处理 safeComponent 对应的业务逻辑。 */
    private String safeComponent(String value, String label) {
        if (value == null || !value.matches("[A-Za-z0-9][A-Za-z0-9._-]{0,127}")) {
            throw new IllegalArgumentException(ErrorMessages.INVALID + label);
        }
        return value;
    }

    /** 校验可选路径段：null/空白返回 null（降级省略该目录层级），非空时复用 {@link #safeComponent} 防止注入。 */
    private String safeComponentOrNull(String value, String label) {
        if (value == null || value.isBlank()) {
            return null;
        }
        return safeComponent(value, label);
    }

    /** 处理 ensureContained 对应的业务逻辑。 */
    private void ensureContained(Path root, Path value) {
        if (!value.normalize().startsWith(root.normalize())) {
            throw new IllegalArgumentException(ErrorMessages.PATH_ESCAPES_CONFIGURED_RUNTIME_ROOT);
        }
    }

    /** 写入目标数据内容。 */
    private void write(Path path, String content) throws IOException {
        Files.createDirectories(path.getParent());
        Files.writeString(path, content, StandardCharsets.UTF_8);
    }

    /** 处理 move 对应的业务逻辑。 */
    private void move(Path source, Path target) throws IOException {
        Files.createDirectories(target.getParent());
        try {
            Files.move(source, target, StandardCopyOption.ATOMIC_MOVE);
        } catch (AtomicMoveNotSupportedException exception) {
            Files.move(source, target);
        }
    }

    /** 按业务约束删除目标资源。 */
    private void deleteTree(Path root) {
        if (root == null || !Files.exists(root)) {
            return;
        }
        try (var paths = Files.walk(root)) {
            paths.sorted(Comparator.reverseOrder())
                    .forEach(
                            path -> {
                                try {
                                    Files.deleteIfExists(path);
                                } catch (IOException ignored) {
                                    // Cleanup failure does not replace the original materialization
                                    // error.
                                }
                            });
        } catch (IOException ignored) {
            // Cleanup failure does not replace the original materialization error.
        }
    }

    /** 在安全根目录下静默预创建四级工作区标准子目录（supervisor / input / work / output）。 */
    private void ensureDirectoryQuietly(Path root, Path dir) {
        ensureContained(root, dir);
        try {
            Files.createDirectories(dir);
        } catch (IOException e) {
            log.warn("预创建工作区目录失败: {} ({})", dir, e.getMessage());
        }
    }

    /** 处理 sha256 对应的业务逻辑。 */
    private MessageDigest sha256() {
        try {
            return MessageDigest.getInstance("SHA-256");
        } catch (NoSuchAlgorithmException exception) {
            throw new IllegalStateException(ErrorMessages.SHA_256_IS_UNAVAILABLE, exception);
        }
    }

    /** 更新目标记录的业务状态。 */
    private void update(MessageDigest digest, String value) {
        update(digest, value.getBytes(StandardCharsets.UTF_8));
    }

    /** 更新目标记录的业务状态。 */
    private void update(MessageDigest digest, byte[] bytes) {
        digest.update((byte) (bytes.length >>> ResourceLimits.CHECKSUM_PREFIX_LENGTH));
        digest.update((byte) (bytes.length >>> ResourceLimits.CACHE_CHECKSUM_OFFSET));
        digest.update((byte) (bytes.length >>> ResourceLimits.CACHE_ID_PREFIX_LENGTH));
        digest.update((byte) bytes.length);
        digest.update(bytes);
    }
}
