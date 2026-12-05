package com.hzbank.risk.newsagent.service.skillbuilder;

import com.hzbank.risk.newsagent.common.platform.constant.ErrorMessages;

import org.springframework.http.MediaTypeFactory;

import java.nio.ByteBuffer;
import java.nio.charset.CharacterCodingException;
import java.nio.charset.CodingErrorAction;
import java.nio.charset.StandardCharsets;
import java.util.Locale;
import java.util.Set;

/** SkillResourceSupport 类型，封装当前模块的数据与行为。 */
public final class SkillResourceSupport {

    public static final int MAX_FILE_BYTES = 20 * 1024 * 1024;
    public static final int MAX_ZIP_BYTES = 120 * 1024 * 1024;
    public static final int MAX_PACKAGE_BYTES = 100 * 1024 * 1024;
    public static final int MAX_ENTRIES = 1000;

    private static final Set<String> TEXT_EXTENSIONS =
            Set.of(
                    "css",
                    "csv",
                    "html",
                    "js",
                    "json",
                    "md",
                    "py",
                    "sh",
                    "sql",
                    "svg",
                    "toml",
                    "ts",
                    "tsx",
                    "txt",
                    "xml",
                    "yaml",
                    "yml",
                    "ini",
                    "properties",
                    "rst",
                    "r",
                    "ipynb");

    /** 创建业务对象并返回处理结果。 */
    private SkillResourceSupport() {}

    /** 处理 safePath 对应的业务逻辑。 */
    public static String safePath(String path) {
        if (path == null
                || path.isBlank()
                || path.length() > 500
                || path.startsWith("/")
                || path.contains("\\")
                || path.contains(":")) {
            throw new IllegalArgumentException(
                    ErrorMessages.RESOURCE_PATH_MUST_BE_A_SAFE_RELATIVE_PATH);
        }
        for (String part : path.split("/", -1)) {
            if (part.isBlank()
                    || part.equals(".")
                    || part.equals("..")
                    || part.equalsIgnoreCase(".package-checksum")
                    || part.equalsIgnoreCase(".snapshot.json")
                    || part.endsWith(".")
                    || part.endsWith(" ")
                    || part.chars().anyMatch(value -> value < 32 || value == 127)) {
                throw new IllegalArgumentException(ErrorMessages.INVALID_RESOURCE_PATH + path);
            }
        }
        return path;
    }

    /** 处理 resourcePath 对应的业务逻辑。 */
    public static String resourcePath(String type, String path) {
        String value = safePath(path);
        String root =
                switch (type) {
                    case "script" -> "scripts/";
                    case "reference" -> "references/";
                    case "asset" -> "assets/";
                    default ->
                            throw new IllegalArgumentException(
                                    ErrorMessages.UNSUPPORTED_RESOURCE_TYPE);
                };
        if (!value.startsWith(root)) {
            throw new IllegalArgumentException(ErrorMessages.RESOURCE_MUST_BE_UNDER + root);
        }
        return value;
    }

    /** 处理 resourceType 对应的业务逻辑。 */
    public static String resourceType(String path) {

        if (path.equals("SKILL.md")) {
            return "skill";
        }

        return path.startsWith("scripts/")
                ? "script"
                : path.startsWith("references/") ? "reference" : "asset";
    }

    /** 处理 mediaType 对应的业务逻辑。 */
    public static String mediaType(String path) {
        if (isText(path, "")) {
            return path.endsWith(".svg") ? "image/svg+xml" : "text/plain";
        }
        return MediaTypeFactory.getMediaType(path)
                .map(Object::toString)
                .orElse("application/octet-stream");
    }

    /** 判断当前对象是否满足指定业务条件。 */
    public static boolean isText(String path, String mediaType) {
        int dot = path.lastIndexOf('.');
        String extension =
                dot > path.lastIndexOf('/') ? path.substring(dot + 1).toLowerCase(Locale.ROOT) : "";
        return TEXT_EXTENSIONS.contains(extension)
                || mediaType.startsWith("text/")
                || mediaType.equals("application/json")
                || mediaType.equals("application/xml");
    }

    /** 处理 utf8 对应的业务逻辑。 */
    public static String utf8(byte[] bytes) {
        try {
            return StandardCharsets.UTF_8
                    .newDecoder()
                    .onMalformedInput(CodingErrorAction.REPORT)
                    .onUnmappableCharacter(CodingErrorAction.REPORT)
                    .decode(ByteBuffer.wrap(bytes))
                    .toString();
        } catch (CharacterCodingException exception) {
            throw new IllegalArgumentException(ErrorMessages.TEXT_CONTENT_MUST_BE_VALID_UTF_8);
        }
    }

    /** 处理 preview 对应的业务逻辑。 */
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

    /** 处理 binaryNotice 对应的业务逻辑。 */
    public static String binaryNotice(String path, String mediaType, int size) {
        return "[File resource: "
                + path
                + "; "
                + mediaType
                + "; "
                + size
                + " bytes. Download the attachment or use its materialized file; content is not"
                + " shown as text.]";
    }
}
