package com.hzbank.risk.newsagent.service.skillbuilder;

import com.hzbank.risk.newsagent.common.platform.constant.ErrorMessages;
import com.hzbank.risk.newsagent.common.platform.constant.ResourceLimits;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.HexFormat;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** SkillMarkdownSupport 类型，封装当前模块的数据与行为。 */
public final class SkillMarkdownSupport {

    public static final int MAX_ASSET_BYTES =
            ResourceLimits.BYTES_PER_KIBIBYTE * ResourceLimits.BYTES_PER_KIBIBYTE;

    private static final Pattern FRONTMATTER =
            Pattern.compile("^---\\s*\\R(.*?)\\R---\\s*(?:\\R|$)(.*)$", Pattern.DOTALL);

    private static final Set<String> TEXT_EXTENSIONS =
            Set.of(
                    ".css", ".csv", ".html", ".js", ".json", ".md", ".py", ".sh", ".sql", ".svg",
                    ".toml", ".ts", ".tsx", ".txt", ".xml", ".yaml", ".yml");

    /** 创建业务对象并返回处理结果。 */
    private SkillMarkdownSupport() {}

    /** 处理 canonicalMarkdown 对应的业务逻辑。 */
    public static String canonicalMarkdown(
            String name, String description, String markdown, ObjectMapper objectMapper) {
        String value = markdown.strip();
        String body = value;
        StringBuilder extras = new StringBuilder();
        Matcher matcher = FRONTMATTER.matcher(value);
        if (matcher.matches()) {
            body = matcher.group(2).strip();
            try {
                org.yaml.snakeyaml.LoaderOptions options = new org.yaml.snakeyaml.LoaderOptions();
                options.setAllowDuplicateKeys(false);
                Object parsed =
                        new org.yaml.snakeyaml.Yaml(
                                        new org.yaml.snakeyaml.constructor.SafeConstructor(options))
                                .load(matcher.group(1));
                if (!(parsed instanceof java.util.Map<?, ?> metadata)) {
                    throw new IllegalArgumentException(
                            ErrorMessages.SKILL_FRONTMATTER_MUST_BE_A_MAPPING);
                }
                java.util.Map<String, Object> extraMetadata = new java.util.LinkedHashMap<>();
                metadata.forEach(
                        (key, entry) -> {
                            if (!"name".equals(key) && !"description".equals(key)) {
                                extraMetadata.put(String.valueOf(key), entry);
                            }
                        });
                if (!extraMetadata.isEmpty()) {
                    org.yaml.snakeyaml.DumperOptions dump = new org.yaml.snakeyaml.DumperOptions();
                    dump.setDefaultFlowStyle(org.yaml.snakeyaml.DumperOptions.FlowStyle.BLOCK);
                    extras.append(new org.yaml.snakeyaml.Yaml(dump).dump(extraMetadata));
                }
            } catch (org.yaml.snakeyaml.error.YAMLException exception) {
                throw new IllegalArgumentException(
                        ErrorMessages.INVALID_SKILL_FRONTMATTER, exception);
            }
        }
        String encodedDescription;
        try {
            encodedDescription = objectMapper.writeValueAsString(description);
        } catch (JsonProcessingException exception) {
            throw new IllegalArgumentException(
                    ErrorMessages.SKILL_DESCRIPTION_CANNOT_BE_ENCODED, exception);
        }
        return "---\nname: "
                + name
                + "\ndescription: "
                + encodedDescription
                + "\n"
                + extras
                + "---\n\n"
                + body
                + "\n";
    }

    /** 校验输入内容与业务约束。 */
    public static String validateResourcePath(String resourceType, String rawPath) {
        String root =
                switch (resourceType) {
                    case "script" -> "scripts";
                    case "reference" -> "references";
                    case "asset" -> "assets";
                    default ->
                            throw new IllegalArgumentException(
                                    ErrorMessages.UNSUPPORTED_RESOURCE_TYPE);
                };
        String normalized = rawPath.strip().replace('\\', '/');
        String[] parts = normalized.split("/", -1);
        String extension = extension(normalized);
        boolean invalidPart =
                java.util.Arrays.stream(parts)
                        .anyMatch(part -> part.isBlank() || ".".equals(part) || "..".equals(part));
        if (normalized.isBlank()
                || normalized.startsWith("/")
                || invalidPart
                || parts.length < 2
                || !root.equals(parts[0])
                || !TEXT_EXTENSIONS.contains(extension)) {
            throw new IllegalArgumentException(
                    ErrorMessages.RESOURCE_PATH_MUST_BE_A_SAFE_TEXT_FILE_UNDER + root + "/");
        }
        return String.join("/", parts);
    }

    /** 处理 sha256 对应的业务逻辑。 */
    public static String sha256(String value) {
        return sha256(value.getBytes(StandardCharsets.UTF_8));
    }

    /** 处理 sha256 对应的业务逻辑。 */
    public static String sha256(byte[] value) {
        try {
            return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(value));
        } catch (NoSuchAlgorithmException exception) {
            throw new IllegalStateException(ErrorMessages.SHA_256_IS_UNAVAILABLE, exception);
        }
    }

    /** 处理 extension 对应的业务逻辑。 */
    private static String extension(String value) {
        int slash = value.lastIndexOf('/');
        int dot = value.lastIndexOf('.');
        return dot > slash ? value.substring(dot).toLowerCase(java.util.Locale.ROOT) : "";
    }
}
