package com.agentscope.platform.skillbuilder;

import com.agentscope.platform.common.constant.ErrorMessages;
import com.agentscope.platform.common.constant.ResourceLimits;
import com.agentscope.platform.common.constant.SkillTypes;
import com.agentscope.platform.common.constant.ValidationLimits;
import com.agentscope.platform.common.exception.ApiRequestException;

import org.apache.commons.compress.archivers.zip.ZipArchiveEntry;
import org.apache.commons.compress.archivers.zip.ZipFile;
import org.springframework.http.HttpStatus;
import org.yaml.snakeyaml.LoaderOptions;
import org.yaml.snakeyaml.Yaml;
import org.yaml.snakeyaml.constructor.SafeConstructor;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Enumeration;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.regex.Pattern;
import java.util.zip.CRC32;
import java.util.zip.ZipEntry;
import java.util.zip.ZipOutputStream;

/** Reads packages without extracting untrusted ZIP paths onto the filesystem. */
public final class SkillArchiveCodec {

    private static final Pattern FRONTMATTER =
            Pattern.compile("^---[ \\t]*\\R(.*?)\\R---[ \\t]*(?:\\R|$)", Pattern.DOTALL);

    /** 创建业务对象并返回处理结果。 */
    private SkillArchiveCodec() {}

    /** Resource 类型，封装当前模块的数据与行为。 */
    public record Resource(String path, byte[] bytes, String mediaType) {}

    /** ImportedSkill 类型，封装当前模块的数据与行为。 */
    public record ImportedSkill(
            String name,
            String description,
            String skillType,
            String markdown,
            List<Resource> resources) {}

    /** 读取并校验目标资源内容。 */
    public static ImportedSkill read(byte[] archive) {
        if (archive.length > SkillResourceSupport.MAX_ZIP_BYTES) {
            throw tooLarge(ErrorMessages.ZIP_EXCEEDS_THE_120_MB_LIMIT);
        }
        Path temporary = null;
        try {
            temporary = Files.createTempFile("skill-import-", ".zip");
            Files.write(temporary, archive);
            Map<String, byte[]> files = new LinkedHashMap<>();
            Set<String> names = new HashSet<>();
            long total = 0;
            int count = 0;
            try (ZipFile zip = ZipFile.builder().setPath(temporary).get()) {
                Enumeration<ZipArchiveEntry> entries = zip.getEntries();
                while (entries.hasMoreElements()) {
                    ZipArchiveEntry entry = entries.nextElement();
                    if (++count > SkillResourceSupport.MAX_ENTRIES) {
                        throw tooLarge(ErrorMessages.ZIP_CONTAINS_TOO_MANY_ENTRIES_MAXIMUM_1000);
                    }
                    if (entry.getRawName() != null
                            && new String(
                                            entry.getRawName(),
                                            java.nio.charset.StandardCharsets.ISO_8859_1)
                                    .contains("\\")) {
                        throw invalid(ErrorMessages.ZIP_PATHS_MUST_USE_FORWARD_SLASHES);
                    }
                    String raw = entry.getName();
                    String path =
                            SkillResourceSupport.safePath(
                                    entry.isDirectory() && raw.endsWith("/")
                                            ? raw.substring(0, raw.length() - 1)
                                            : raw);
                    if (!names.add(path.toLowerCase(Locale.ROOT))
                            || entry.isUnixSymlink()
                            || !zip.canReadEntryData(entry)) {
                        throw invalid(
                                ErrorMessages
                                        .ZIP_CONTAINS_DUPLICATE_PATHS_LINKS_OR_UNSUPPORTED_ENTRIES);
                    }
                    if (entry.isDirectory()) {
                        continue;
                    }
                    byte[] bytes;
                    try (var input = zip.getInputStream(entry)) {
                        bytes = input.readNBytes(SkillResourceSupport.MAX_FILE_BYTES + 1);
                    }
                    total += bytes.length;
                    if (bytes.length > SkillResourceSupport.MAX_FILE_BYTES
                            || total > SkillResourceSupport.MAX_PACKAGE_BYTES) {
                        throw tooLarge(
                                ErrorMessages
                                        .ZIP_EXCEEDS_THE_20_MB_PER_FILE_OR_100_MB_UNPACKED_LIMIT);
                    }
                    CRC32 crc = new CRC32();
                    crc.update(bytes);
                    if (bytes.length != entry.getSize() || crc.getValue() != entry.getCrc()) {
                        throw invalid(
                                ErrorMessages.ZIP_ENTRY_IS_TRUNCATED_OR_HAS_AN_INVALID_CHECKSUM);
                    }
                    files.put(path, bytes);
                }
            }
            files.keySet()
                    .removeIf(
                            path ->
                                    path.startsWith("__MACOSX/")
                                            || path.equals(".DS_Store")
                                            || path.endsWith("/.DS_Store"));
            if (files.isEmpty()) {
                throw invalid(ErrorMessages.ZIP_IS_EMPTY);
            }
            String document =
                    files.containsKey("SKILL.md") ? "SKILL.md" : findWrappedDocument(files);
            String prefix = document.substring(0, document.length() - "SKILL.md".length());
            byte[] markdownBytes = files.get(document);
            if (markdownBytes.length > ResourceLimits.MAX_BUILDER_TOTAL_TEXT) {
                throw tooLarge(ErrorMessages.SKILL_MD_IS_TOO_LARGE);
            }
            String markdown = SkillResourceSupport.utf8(markdownBytes);
            if (markdown.startsWith("\uFEFF")) {
                markdown = markdown.substring(1);
            }
            if (markdown.length() > ResourceLimits.MAX_MARKDOWN_CHARACTERS) {
                throw tooLarge(ErrorMessages.SKILL_MD_EXCEEDS_200000_CHARACTERS);
            }
            var matcher = FRONTMATTER.matcher(markdown);
            if (!matcher.find()) {
                throw invalid(
                        ErrorMessages.SKILL_MD_REQUIRES_YAML_FRONTMATTER_WITH_NAME_AND_DESCRIPTION);
            }
            LoaderOptions options = new LoaderOptions();
            options.setAllowDuplicateKeys(false);
            options.setMaxAliasesForCollections(ResourceLimits.MAX_FILE_MEGABYTES);
            Object loaded = new Yaml(new SafeConstructor(options)).load(matcher.group(1));
            if (!(loaded instanceof Map<?, ?> metadata)) {
                throw invalid(ErrorMessages.SKILL_MD_FRONTMATTER_MUST_BE_A_MAPPING);
            }
            String name = metadata.get("name") instanceof String text ? text : "";
            String description = metadata.get("description") instanceof String text ? text : "";
            if (!name.matches("[a-z0-9][a-z0-9-]{1,127}")
                    || description.isBlank()
                    || description.length() > ValidationLimits.MAX_DESCRIPTION_LENGTH) {
                throw invalid(
                        ErrorMessages
                                .SKILL_MD_REQUIRES_A_VALID_NAME_AND_A_DESCRIPTION_OF_AT_MOST_2000_CHARACTERS);
            }
            String type =
                    metadata.get("skill_type") instanceof String text
                            ? text
                            : metadata.containsKey("workflow")
                                    ? SkillTypes.ORCHESTRATOR
                                    : SkillTypes.CAPABILITY;
            if (!Set.of(SkillTypes.ORCHESTRATOR, SkillTypes.CAPABILITY).contains(type)) {
                throw invalid(ErrorMessages.INVALID_SKILL_TYPE_IN_SKILL_MD);
            }
            List<Resource> resources = new ArrayList<>();
            for (var entry : files.entrySet()) {
                if (!entry.getKey().startsWith(prefix)) {
                    throw invalid(ErrorMessages.ZIP_MUST_CONTAIN_A_SINGLE_SKILL_PACKAGE);
                }
                String path = entry.getKey().substring(prefix.length());
                if (path.equals("SKILL.md")) {
                    continue;
                }
                SkillResourceSupport.safePath(path);
                if (path.equalsIgnoreCase("SKILL.md")) {
                    throw invalid(ErrorMessages.CONFLICTING_SKILL_MD_PATH);
                }
                resources.add(
                        new Resource(path, entry.getValue(), SkillResourceSupport.mediaType(path)));
            }
            validateFileHierarchy(files.keySet());
            return new ImportedSkill(name, description, type, markdown, List.copyOf(resources));
        } catch (ApiRequestException exception) {
            throw exception;
        } catch (Exception exception) {
            throw invalid(ErrorMessages.INVALID_SKILL_ZIP_MALFORMED_ARCHIVE_PATH_OR_FRONTMATTER);
        } finally {
            if (temporary != null) {
                try {
                    Files.deleteIfExists(temporary);
                } catch (IOException ignored) {
                    // The package has already been read; cleanup does not change its validity.
                }
            }
        }
    }

    /** 校验输入内容与业务约束。 */
    private static void validateFileHierarchy(Set<String> paths) {
        // Use the same case-insensitive policy as duplicate entry validation on macOS/Windows.
        Set<String> filePaths = new HashSet<>();
        paths.forEach(path -> filePaths.add(path.toLowerCase(Locale.ROOT)));
        for (String path : filePaths) {
            int slash = path.indexOf('/');
            while (slash >= 0) {
                if (filePaths.contains(path.substring(0, slash))) {
                    throw invalid(ErrorMessages.ZIP_HAS_CONFLICTING_FILE_AND_DIRECTORY_PATHS);
                }
                slash = path.indexOf('/', slash + 1);
            }
        }
    }

    /** 查询并返回匹配的业务数据。 */
    private static String findWrappedDocument(Map<String, byte[]> files) {
        List<String> documents =
                files.keySet().stream().filter(path -> path.matches("[^/]+/SKILL\\.md")).toList();
        if (documents.size() != 1) {
            throw invalid(
                    ErrorMessages
                            .ZIP_REQUIRES_SKILL_MD_AT_ITS_ROOT_OR_INSIDE_A_SINGLE_TOP_LEVEL_FOLDER);
        }
        return documents.get(0);
    }

    /** 写入目标数据内容。 */
    public static byte[] write(String markdown, List<Resource> resources) {
        byte[] markdownBytes = markdown.getBytes(java.nio.charset.StandardCharsets.UTF_8);
        long size = markdownBytes.length;
        for (Resource resource : resources) {
            if (resource.bytes().length > SkillResourceSupport.MAX_FILE_BYTES) {
                throw tooLarge(ErrorMessages.ATTACHMENT_EXCEEDS_THE_20_MB_LIMIT);
            }
            size += resource.bytes().length;
        }
        if (resources.size() + 1 > SkillResourceSupport.MAX_ENTRIES
                || size > SkillResourceSupport.MAX_PACKAGE_BYTES) {
            throw tooLarge(ErrorMessages.SKILL_PACKAGE_EXCEEDS_THE_100_MB_OR_1000_ENTRY_LIMIT);
        }
        try {
            ByteArrayOutputStream output = new ByteArrayOutputStream();
            try (ZipOutputStream zip = new ZipOutputStream(output)) {
                writeEntry(zip, "SKILL.md", markdownBytes);
                for (Resource resource : resources) {
                    writeEntry(
                            zip, SkillResourceSupport.safePath(resource.path()), resource.bytes());
                }
            }
            return output.toByteArray();
        } catch (IOException exception) {
            throw new IllegalStateException(
                    ErrorMessages.UNABLE_TO_EXPORT_SKILL_PACKAGE, exception);
        }
    }

    /** 写入目标数据内容。 */
    private static void writeEntry(ZipOutputStream zip, String path, byte[] bytes)
            throws IOException {
        ZipEntry entry = new ZipEntry(path);
        entry.setTime(0);
        zip.putNextEntry(entry);
        zip.write(bytes);
        zip.closeEntry();
    }

    /** 处理 invalid 对应的业务逻辑。 */
    private static ApiRequestException invalid(String message) {
        return new ApiRequestException(HttpStatus.UNPROCESSABLE_ENTITY, message);
    }

    /** 处理 tooLarge 对应的业务逻辑。 */
    private static ApiRequestException tooLarge(String message) {
        return new ApiRequestException(HttpStatus.PAYLOAD_TOO_LARGE, message);
    }
}
