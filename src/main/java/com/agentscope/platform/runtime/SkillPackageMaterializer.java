package com.agentscope.platform.runtime;

import com.agentscope.platform.common.constant.ErrorMessages;
import com.agentscope.platform.common.constant.ResourceLimits;
import com.agentscope.platform.config.PlatformProperties;
import com.agentscope.platform.runtime.RuntimeModels.SkillAsset;
import com.agentscope.platform.runtime.RuntimeModels.SkillPackage;
import com.fasterxml.jackson.databind.ObjectMapper;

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
@Component
@lombok.RequiredArgsConstructor
public class SkillPackageMaterializer {

    private final PlatformProperties properties;

    private final ObjectMapper objectMapper;

    /** 处理 packageChecksum 对应的业务逻辑。 */
    public String packageChecksum(SkillPackage skill) {
        MessageDigest digest = sha256();
        update(digest, "SKILL.md");
        update(digest, skill.markdown());
        skill.assets().stream()
                .sorted(Comparator.comparing(SkillAsset::relativePath))
                .forEach(
                        asset -> {
                            update(digest, asset.relativePath());
                            update(digest, asset.bytes());
                        });
        return HexFormat.of().formatHex(digest.digest());
    }

    /** 处理 ensureCache 对应的业务逻辑。 */
    public Path ensureCache(SkillPackage skill) {
        String checksum = packageChecksum(skill);
        Path root = Path.of(properties.getSkillCacheRoot()).toAbsolutePath().normalize();
        Path target = root.resolve(checksum).normalize();
        ensureContained(root, target);
        if (Files.isDirectory(target)) {
            verifyPackage(target, skill, checksum);
            return target;
        }
        Path staging = root.resolve("." + checksum + "." + UUID.randomUUID()).normalize();
        ensureContained(root, staging);
        try {
            Files.createDirectories(staging);
            write(staging.resolve("SKILL.md"), skill.markdown());
            for (SkillAsset asset : skill.assets()) {
                Path assetPath = safeRelative(staging, asset.relativePath());
                Files.createDirectories(assetPath.getParent());
                Files.write(assetPath, asset.bytes());
            }
            write(staging.resolve(".package-checksum"), checksum);
            Files.createDirectories(root);
            move(staging, target);
            verifyPackage(target, skill, checksum);
            return target;
        } catch (IOException exception) {
            deleteTree(staging);
            if (Files.isDirectory(target)) {
                verifyPackage(target, skill, checksum);
                return target;
            }
            throw new IllegalStateException(
                    ErrorMessages.UNABLE_TO_MATERIALIZE_SKILL_CACHE, exception);
        }
    }

    /** 处理 materializeRun 对应的业务逻辑。 */
    public List<Path> materializeRun(String sessionId, String runId, List<SkillPackage> skills) {
        String safeSession = safeComponent(sessionId, "session id");
        String safeRun = safeComponent(runId, "run id");
        Path root = Path.of(properties.getRuntimeRunRoot()).toAbsolutePath().normalize();
        Path target = root.resolve(safeSession).resolve(safeRun).resolve("skills").normalize();
        ensureContained(root, target);
        List<Map<String, Object>> entries = new ArrayList<>();
        Map<String, Path> cachePaths = new LinkedHashMap<>();
        for (SkillPackage skill : skills) {
            String name = safeComponent(skill.name(), "SKILL name");
            if (cachePaths.containsKey(name)) {
                throw new IllegalStateException(
                        ErrorMessages.DUPLICATE_SKILL_NAME_IN_RUNTIME_SNAPSHOT + name);
            }
            String checksum = packageChecksum(skill);
            cachePaths.put(name, ensureCache(skill));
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
            return cachePaths.keySet().stream().map(target::resolve).toList();
        }
        Path staging = target.getParent().resolve(".skills." + UUID.randomUUID()).normalize();
        ensureContained(root, staging);
        try {
            Files.createDirectories(staging);
            for (Map.Entry<String, Path> entry : cachePaths.entrySet()) {
                copyTree(entry.getValue(), staging.resolve(entry.getKey()));
            }
            objectMapper
                    .writerWithDefaultPrettyPrinter()
                    .writeValue(staging.resolve(".snapshot.json").toFile(), manifest);
            move(staging, target);
            verifyRunSnapshot(target, manifest, skills);
            return cachePaths.keySet().stream().map(target::resolve).toList();
        } catch (IOException exception) {
            deleteTree(staging);
            if (Files.isDirectory(target)) {
                verifyRunSnapshot(target, manifest, skills);
                return cachePaths.keySet().stream().map(target::resolve).toList();
            }
            throw new IllegalStateException(
                    ErrorMessages.UNABLE_TO_MATERIALIZE_RUNTIME_SKILL_SNAPSHOT, exception);
        }
    }

    /** 处理 verifyPackage 对应的业务逻辑。 */
    private void verifyPackage(Path target, SkillPackage skill, String checksum) {
        try {
            String stored =
                    Files.readString(target.resolve(".package-checksum"), StandardCharsets.UTF_8);
            if (!checksum.equals(stored)
                    || !skill.markdown().equals(Files.readString(target.resolve("SKILL.md")))) {
                throw new IllegalStateException(
                        ErrorMessages.CACHED_SKILL_PACKAGE_CHECKSUM_MISMATCH + target);
            }
            for (SkillAsset asset : skill.assets()) {
                byte[] content = Files.readAllBytes(safeRelative(target, asset.relativePath()));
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

    /** 处理 copyTree 对应的业务逻辑。 */
    private void copyTree(Path source, Path target) throws IOException {
        try (var paths = Files.walk(source)) {
            for (Path path : paths.toList()) {
                Path destination = target.resolve(source.relativize(path));
                if (Files.isDirectory(path)) {
                    Files.createDirectories(destination);
                } else {
                    Files.copy(path, destination);
                }
            }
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
