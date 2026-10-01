package com.agentscope.platform.skillbuilder;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.HexFormat;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

public final class SkillMarkdownSupport {

    public static final int MAX_ASSET_BYTES = 1024 * 1024;

    private static final Pattern FRONTMATTER = Pattern.compile(
            "^---\\s*\\R(.*?)\\R---\\s*(?:\\R|$)(.*)$",
            Pattern.DOTALL);

    private static final Pattern RESERVED_FRONTMATTER = Pattern.compile(
            "^\\s*(name|description)\\s*:.*$");

    private static final Set<String> TEXT_EXTENSIONS = Set.of(
            ".css", ".csv", ".html", ".js", ".json", ".md", ".py", ".sh", ".sql",
            ".svg", ".toml", ".ts", ".tsx", ".txt", ".xml", ".yaml", ".yml");

    private SkillMarkdownSupport() {
    }

    public static String canonicalMarkdown(
            String name,
            String description,
            String markdown,
            ObjectMapper objectMapper) {
        String value = markdown.strip();
        String body = value;
        StringBuilder extras = new StringBuilder();
        Matcher matcher = FRONTMATTER.matcher(value);
        if (matcher.matches()) {
            body = matcher.group(2).strip();
            for (String line : matcher.group(1).split("\\R")) {
                if (!RESERVED_FRONTMATTER.matcher(line).matches() && !line.isBlank()) {
                    extras.append(line).append('\n');
                }
            }
        }
        String encodedDescription;
        try {
            encodedDescription = objectMapper.writeValueAsString(description);
        } catch (JsonProcessingException exception) {
            throw new IllegalArgumentException("SKILL description cannot be encoded", exception);
        }
        return "---\nname: " + name + "\ndescription: " + encodedDescription + "\n"
                + extras + "---\n\n" + body + "\n";
    }

    public static String validateResourcePath(String resourceType, String rawPath) {
        String root = switch (resourceType) {
            case "script" -> "scripts";
            case "reference" -> "references";
            case "asset" -> "assets";
            default -> throw new IllegalArgumentException("Unsupported resource type");
        };
        String normalized = rawPath.strip().replace('\\', '/');
        String[] parts = normalized.split("/", -1);
        String extension = extension(normalized);
        boolean invalidPart = java.util.Arrays.stream(parts)
                .anyMatch(part -> part.isBlank() || ".".equals(part) || "..".equals(part));
        if (normalized.isBlank()
                || normalized.startsWith("/")
                || invalidPart
                || parts.length < 2
                || !root.equals(parts[0])
                || !TEXT_EXTENSIONS.contains(extension)) {
            throw new IllegalArgumentException(
                    "resource path must be a safe text file under " + root + "/");
        }
        return String.join("/", parts);
    }

    public static String sha256(String value) {
        return sha256(value.getBytes(StandardCharsets.UTF_8));
    }

    public static String sha256(byte[] value) {
        try {
            return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(value));
        } catch (NoSuchAlgorithmException exception) {
            throw new IllegalStateException("SHA-256 is unavailable", exception);
        }
    }

    private static String extension(String value) {
        int slash = value.lastIndexOf('/');
        int dot = value.lastIndexOf('.');
        return dot > slash ? value.substring(dot).toLowerCase(java.util.Locale.ROOT) : "";
    }
}
