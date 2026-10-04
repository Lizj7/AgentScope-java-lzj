package com.agentscope.platform.skillbuilder;

import java.nio.ByteBuffer;
import java.nio.charset.CharacterCodingException;
import java.nio.charset.CodingErrorAction;
import java.nio.charset.StandardCharsets;
import java.util.Locale;
import java.util.Set;
import org.springframework.http.MediaTypeFactory;

public final class SkillResourceSupport {

    public static final int MAX_FILE_BYTES = 20 * 1024 * 1024;
    public static final int MAX_ZIP_BYTES = 120 * 1024 * 1024;
    public static final int MAX_PACKAGE_BYTES = 100 * 1024 * 1024;
    public static final int MAX_ENTRIES = 1000;

    private static final Set<String> TEXT_EXTENSIONS = Set.of(
            "css", "csv", "html", "js", "json", "md", "py", "sh", "sql", "svg", "toml",
            "ts", "tsx", "txt", "xml", "yaml", "yml", "ini", "properties", "rst", "r", "ipynb");

    private SkillResourceSupport() {
    }

    public static String safePath(String path) {
        if (path == null || path.isBlank() || path.length() > 500 || path.startsWith("/")
                || path.contains("\\") || path.contains(":")) {
            throw new IllegalArgumentException("Resource path must be a safe relative path");
        }
        for (String part : path.split("/", -1)) {
            if (part.isBlank() || part.equals(".") || part.equals("..")
                    || part.equalsIgnoreCase(".package-checksum") || part.equalsIgnoreCase(".snapshot.json")
                    || part.endsWith(".") || part.endsWith(" ")
                    || part.chars().anyMatch(value -> value < 32 || value == 127)) {
                throw new IllegalArgumentException("Invalid resource path: " + path);
            }
        }
        return path;
    }

    public static String resourcePath(String type, String path) {
        String value = safePath(path);
        String root = switch (type) {
            case "script" -> "scripts/";
            case "reference" -> "references/";
            case "asset" -> "assets/";
            default -> throw new IllegalArgumentException("Unsupported resource type");
        };
        if (!value.startsWith(root)) {
            throw new IllegalArgumentException("Resource must be under " + root);
        }
        return value;
    }

    public static String resourceType(String path) {
        return path.startsWith("scripts/") ? "script" : path.startsWith("references/") ? "reference" : "asset";
    }

    public static String mediaType(String path) {
        if (isText(path, "")) {
            return path.endsWith(".svg") ? "image/svg+xml" : "text/plain";
        }
        return MediaTypeFactory.getMediaType(path).map(Object::toString).orElse("application/octet-stream");
    }

    public static boolean isText(String path, String mediaType) {
        int dot = path.lastIndexOf('.');
        String extension = dot > path.lastIndexOf('/') ? path.substring(dot + 1).toLowerCase(Locale.ROOT) : "";
        return TEXT_EXTENSIONS.contains(extension) || mediaType.startsWith("text/")
                || mediaType.equals("application/json") || mediaType.equals("application/xml");
    }

    public static String utf8(byte[] bytes) {
        try {
            return StandardCharsets.UTF_8.newDecoder().onMalformedInput(CodingErrorAction.REPORT)
                    .onUnmappableCharacter(CodingErrorAction.REPORT).decode(ByteBuffer.wrap(bytes)).toString();
        } catch (CharacterCodingException exception) {
            throw new IllegalArgumentException("Text content must be valid UTF-8");
        }
    }

    public static String preview(String path, String mediaType, byte[] bytes) {
        if (bytes.length <= SkillMarkdownSupport.MAX_ASSET_BYTES && isText(path, mediaType)) {
            try {
                String text = utf8(bytes);
                if (text.indexOf('\0') < 0) {
                    return text;
                }
            } catch (IllegalArgumentException ignored) {
                // Binary resources remain available as original bytes, never as decoded text.
            }
        }
        return binaryNotice(path, mediaType, bytes.length);
    }

    public static String binaryNotice(String path, String mediaType, int size) {
        return "[File resource: " + path + "; " + mediaType + "; " + size
                + " bytes. Download the attachment or use its materialized file; content is not shown as text.]";
    }
}
