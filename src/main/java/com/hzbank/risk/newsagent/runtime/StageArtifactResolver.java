package com.hzbank.risk.newsagent.runtime;

import com.fasterxml.jackson.databind.DeserializationFeature;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ObjectNode;
import com.hzbank.risk.newsagent.service.sandbox.opensandbox.SandboxWorkspacePathResolver;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.LinkOption;
import java.nio.file.Path;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.HexFormat;
import java.util.Map;
import java.util.regex.Pattern;

/** 统一校验阶段文件引用，发布和回查均由同一份原始字节构造正文与结构化数据。 */
public final class StageArtifactResolver {
    private static final Pattern JSON_FENCE = Pattern.compile("```json", Pattern.CASE_INSENSITIVE);

    /** MEDIUMTEXT 上限 16MB，预留足够余量，仅在极端大产物时降级为引用说明。 */
    static final int MAX_HYDRATED_MARKDOWN_UTF8_BYTES = 8 * 1024 * 1024;

    /** 仅提供无状态的解析和水合方法。 */
    private StageArtifactResolver() {}

    /** 单次读取的文件快照，宿主机路径仅供内部使用。 */
    public record ResolvedArtifact(String relativeRef, String containerPath, Path hostPath, JsonNode json,
            String prettyJson, String sha256, long bytes) {}

    /** 仅携带可公开的诊断，避免泄露宿主机路径和解析异常中的文件内容。 */
    public static final class StageArtifactException extends RuntimeException {
        /** 创建可直接返回给模型的产物错误。 */
        public StageArtifactException(String message) {
            super(message);
        }
    }

    /** 先排除越界路径，再统一裸文件名、工作根相对路径及新旧容器绝对路径。 */
    static String normalizeRef(String workspaceRoot, String rawRef) {
        if (rawRef == null || rawRef.isBlank() || rawRef.contains("\0") || rawRef.contains("\\")) {
            return null;
        }
        String mapped = SandboxWorkspacePathResolver.remapLegacyWorkspacePath(rawRef, workspaceRoot);
        if (!mapped.endsWith(".json") || mapped.contains("..")) {
            return null;
        }
        Path path = Path.of(mapped).normalize();
        if (path.isAbsolute()) {
            Path root = Path.of(SandboxWorkspacePathResolver.normalizeWorkspaceRoot(workspaceRoot)).normalize();
            if (!path.startsWith(root.resolve("work"))) {
                return null;
            }
            path = root.relativize(path);
        } else if (path.getNameCount() == 1) {
            path = Path.of("work").resolve(path);
        }
        return path.startsWith("work") ? path.toString() : null;
    }

    /** 只读取工作目录内的普通文件，所有子目录及最终文件均禁止符号链接。 */
    public static ResolvedArtifact resolveAndRead(Path taskWorkDir, String sandboxWorkspaceRoot,
            String rawRef, ObjectMapper mapper) {
        String ref = normalizeRef(sandboxWorkspaceRoot, rawRef);
        if (ref == null) {
            throw new StageArtifactException("产物引用必须指向 work/ 下的 .json 文件，禁止路径穿越。");
        }
        if (taskWorkDir == null || !Files.isDirectory(taskWorkDir, LinkOption.NOFOLLOW_LINKS)) {
            throw new StageArtifactException("当前任务的 work/ 目录不可用。");
        }
        Path work = taskWorkDir.toAbsolutePath().normalize();
        Path file = work.resolve(ref.substring("work/".length())).normalize();
        if (!file.startsWith(work)) {
            throw new StageArtifactException("产物路径超出当前任务的 work/ 目录。");
        }
        for (Path current = file; !current.equals(work); current = current.getParent()) {
            if (Files.isSymbolicLink(current)) {
                throw new StageArtifactException("产物路径不能包含符号链接。");
            }
        }
        if (!Files.isRegularFile(file, LinkOption.NOFOLLOW_LINKS) || !Files.isReadable(file)) {
            throw new StageArtifactException("产物文件不存在或不可读。");
        }
        byte[] bytes;
        try (var stream = Files.newInputStream(file, LinkOption.NOFOLLOW_LINKS)) {
            bytes = stream.readAllBytes();
        } catch (IOException exception) {
            throw new StageArtifactException("读取产物文件失败。");
        }
        try {
            // 仅对本次读取启用严格尾部检查，不改变共享的 ObjectMapper 配置。
            JsonNode json = mapper.reader().with(DeserializationFeature.FAIL_ON_TRAILING_TOKENS).readTree(bytes);
            if (bytes.length == 0 || json == null || json.isMissingNode()) {
                throw new StageArtifactException("产物文件为空。");
            }
            String pretty = mapper.writerWithDefaultPrettyPrinter().writeValueAsString(json);
            String root = SandboxWorkspacePathResolver.normalizeWorkspaceRoot(sandboxWorkspaceRoot);
            String digest = HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(bytes));
            return new ResolvedArtifact(ref, Path.of(root).resolve(ref).toString(), file, json,
                    pretty, digest, bytes.length);
        } catch (IOException exception) {
            throw new StageArtifactException("产物必须是单个完整的合法 JSON 值。");
        } catch (NoSuchAlgorithmException exception) {
            throw new IllegalStateException(exception);
        }
    }

    /** 重新读取原文件，仅在字节摘要与发布时完全一致时返回。 */
    public static ResolvedArtifact verifyAndReadBySha256(Path taskWorkDir, String sandboxWorkspaceRoot,
            String relativeRef, String expectedSha256, ObjectMapper mapper) {
        var artifact = resolveAndRead(taskWorkDir, sandboxWorkspaceRoot, relativeRef, mapper);
        if (!artifact.sha256().equals(expectedSha256)) {
            throw new StageArtifactException("产物文件已变更，SHA-256 与发布回执不一致。");
        }
        return artifact;
    }

    /** 文件内容与平台元数据优先，模型只可补充未占用的非空字段。 */
    public static ObjectNode hydrateData(Object modelData, ResolvedArtifact artifact, ObjectMapper mapper) {
        ObjectNode data = mapper.createObjectNode();
        if (artifact.json() instanceof ObjectNode fields) {
            data.setAll(fields);
        } else {
            data.set("artifact_payload", artifact.json());
        }
        data.put("artifact_file_ref", artifact.relativeRef()).put("artifact_sha256", artifact.sha256())
                .put("artifact_bytes", artifact.bytes());
        if (modelData instanceof Map<?, ?> extra) {
            extra.forEach((key, value) -> {
                if (key instanceof String name && !name.isBlank() && !data.has(name) && value != null) {
                    JsonNode node = mapper.valueToTree(value);
                    if (!(node.isTextual() && node.asText().isBlank()) && !(node.isContainerNode() && node.isEmpty())) {
                        data.set(name, node);
                    }
                }
            });
        }
        return data;
    }

    /** 发布降级与正文追加共用同一 JSON 围栏判定。 */
    static boolean containsJson(String markdown) {
        return JSON_FENCE.matcher(markdown).find();
    }

    /** 保留原有 JSON 正文，轻量解读后仅追加一次文件快照；超极端阈值时降级为引用说明以保护 MEDIUMTEXT 列。 */
    public static String hydrateMarkdown(String originalMarkdown, ResolvedArtifact artifact) {
        if (containsJson(originalMarkdown)) {
            return originalMarkdown;
        }
        String appended = originalMarkdown + "\n\n### 详细数据（复用已校验产物 `" + artifact.relativeRef()
                + "`）\n\n```json\n" + artifact.prettyJson() + "\n```";
        if (appended.getBytes(StandardCharsets.UTF_8).length > MAX_HYDRATED_MARKDOWN_UTF8_BYTES) {
            return originalMarkdown + "\n\n### 详细数据（已校验产物过大，仅保留引用）\n\n- 文件：`"
                    + artifact.relativeRef() + "`\n- SHA-256：`" + artifact.sha256()
                    + "`\n- 大小：" + artifact.bytes() + " bytes";
        }
        return appended;
    }
}
