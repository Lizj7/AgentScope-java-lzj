package com.agentscope.platform.skillbuilder;

import com.agentscope.platform.api.ApiRequestException;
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
import org.apache.commons.compress.archivers.zip.ZipArchiveEntry;
import org.apache.commons.compress.archivers.zip.ZipFile;
import org.springframework.http.HttpStatus;
import org.yaml.snakeyaml.LoaderOptions;
import org.yaml.snakeyaml.Yaml;
import org.yaml.snakeyaml.constructor.SafeConstructor;

/** Reads packages without extracting untrusted ZIP paths onto the filesystem. */
public final class SkillArchiveCodec {

    private static final Pattern FRONTMATTER = Pattern.compile(
            "^---[ \\t]*\\R(.*?)\\R---[ \\t]*(?:\\R|$)", Pattern.DOTALL);

    private SkillArchiveCodec() {
    }

    public record Resource(String path, byte[] bytes, String mediaType) {
    }

    public record ImportedSkill(String name, String description, String skillType, String markdown,
                                List<Resource> resources) {
    }

    public static ImportedSkill read(byte[] archive) {
        if (archive.length > SkillResourceSupport.MAX_ZIP_BYTES) {
            throw tooLarge("ZIP exceeds the 120 MB limit");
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
                        throw tooLarge("ZIP contains too many entries (maximum 1000)");
                    }
                    if (entry.getRawName() != null && new String(entry.getRawName(),
                            java.nio.charset.StandardCharsets.ISO_8859_1).contains("\\")) {
                        throw invalid("ZIP paths must use forward slashes");
                    }
                    String raw = entry.getName();
                    String path = SkillResourceSupport.safePath(
                            entry.isDirectory() && raw.endsWith("/") ? raw.substring(0, raw.length() - 1) : raw);
                    if (!names.add(path.toLowerCase(Locale.ROOT)) || entry.isUnixSymlink()
                            || !zip.canReadEntryData(entry)) {
                        throw invalid("ZIP contains duplicate paths, links or unsupported entries");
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
                        throw tooLarge("ZIP exceeds the 20 MB per-file or 100 MB unpacked limit");
                    }
                    CRC32 crc = new CRC32();
                    crc.update(bytes);
                    if (bytes.length != entry.getSize() || crc.getValue() != entry.getCrc()) {
                        throw invalid("ZIP entry is truncated or has an invalid checksum");
                    }
                    files.put(path, bytes);
                }
            }
            files.keySet().removeIf(path -> path.startsWith("__MACOSX/") || path.equals(".DS_Store")
                    || path.endsWith("/.DS_Store"));
            if (files.isEmpty()) {
                throw invalid("ZIP is empty");
            }
            String document = files.containsKey("SKILL.md") ? "SKILL.md" : findWrappedDocument(files);
            String prefix = document.substring(0, document.length() - "SKILL.md".length());
            byte[] markdownBytes = files.get(document);
            if (markdownBytes.length > 800_000) {
                throw tooLarge("SKILL.md is too large");
            }
            String markdown = SkillResourceSupport.utf8(markdownBytes);
            if (markdown.startsWith("\uFEFF")) {
                markdown = markdown.substring(1);
            }
            if (markdown.length() > 200_000) {
                throw tooLarge("SKILL.md exceeds 200000 characters");
            }
            var matcher = FRONTMATTER.matcher(markdown);
            if (!matcher.find()) {
                throw invalid("SKILL.md requires YAML frontmatter with name and description");
            }
            LoaderOptions options = new LoaderOptions();
            options.setAllowDuplicateKeys(false);
            options.setMaxAliasesForCollections(20);
            Object loaded = new Yaml(new SafeConstructor(options)).load(matcher.group(1));
            if (!(loaded instanceof Map<?, ?> metadata)) {
                throw invalid("SKILL.md frontmatter must be a mapping");
            }
            String name = metadata.get("name") instanceof String text ? text : "";
            String description = metadata.get("description") instanceof String text ? text : "";
            if (!name.matches("[a-z0-9][a-z0-9-]{1,127}") || description.isBlank()
                    || description.length() > 2000) {
                throw invalid("SKILL.md requires a valid name and a description of at most 2000 characters");
            }
            String type = metadata.get("skill_type") instanceof String text
                    ? text : metadata.containsKey("workflow") ? "orchestrator" : "capability";
            if (!Set.of("orchestrator", "capability").contains(type)) {
                throw invalid("Invalid skill_type in SKILL.md");
            }
            List<Resource> resources = new ArrayList<>();
            for (var entry : files.entrySet()) {
                if (!entry.getKey().startsWith(prefix)) {
                    throw invalid("ZIP must contain a single skill package");
                }
                String path = entry.getKey().substring(prefix.length());
                if (path.equals("SKILL.md")) {
                    continue;
                }
                SkillResourceSupport.safePath(path);
                if (path.equalsIgnoreCase("SKILL.md")) {
                    throw invalid("Conflicting SKILL.md path");
                }
                resources.add(new Resource(path, entry.getValue(), SkillResourceSupport.mediaType(path)));
            }
            validateFileHierarchy(files.keySet());
            return new ImportedSkill(name, description, type, markdown, List.copyOf(resources));
        } catch (ApiRequestException exception) {
            throw exception;
        } catch (Exception exception) {
            throw invalid("Invalid skill ZIP: malformed archive, path or frontmatter");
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

    private static void validateFileHierarchy(Set<String> paths) {
        // Use the same case-insensitive policy as duplicate entry validation on macOS/Windows.
        Set<String> filePaths = new HashSet<>();
        paths.forEach(path -> filePaths.add(path.toLowerCase(Locale.ROOT)));
        for (String path : filePaths) {
            int slash = path.indexOf('/');
            while (slash >= 0) {
                if (filePaths.contains(path.substring(0, slash))) {
                    throw invalid("ZIP has conflicting file and directory paths");
                }
                slash = path.indexOf('/', slash + 1);
            }
        }
    }

    private static String findWrappedDocument(Map<String, byte[]> files) {
        List<String> documents = files.keySet().stream()
                .filter(path -> path.matches("[^/]+/SKILL\\.md")).toList();
        if (documents.size() != 1) {
            throw invalid("ZIP requires SKILL.md at its root or inside a single top-level folder");
        }
        return documents.get(0);
    }

    public static byte[] write(String markdown, List<Resource> resources) {
        byte[] markdownBytes = markdown.getBytes(java.nio.charset.StandardCharsets.UTF_8);
        long size = markdownBytes.length;
        for (Resource resource : resources) {
            if (resource.bytes().length > SkillResourceSupport.MAX_FILE_BYTES) {
                throw tooLarge("Attachment exceeds the 20 MB limit");
            }
            size += resource.bytes().length;
        }
        if (resources.size() + 1 > SkillResourceSupport.MAX_ENTRIES || size > SkillResourceSupport.MAX_PACKAGE_BYTES) {
            throw tooLarge("SKILL package exceeds the 100 MB or 1000 entry limit");
        }
        try {
            ByteArrayOutputStream output = new ByteArrayOutputStream();
            try (ZipOutputStream zip = new ZipOutputStream(output)) {
                writeEntry(zip, "SKILL.md", markdownBytes);
                for (Resource resource : resources) {
                    writeEntry(zip, SkillResourceSupport.safePath(resource.path()), resource.bytes());
                }
            }
            return output.toByteArray();
        } catch (IOException exception) {
            throw new IllegalStateException("Unable to export SKILL package", exception);
        }
    }

    private static void writeEntry(ZipOutputStream zip, String path, byte[] bytes) throws IOException {
        ZipEntry entry = new ZipEntry(path);
        entry.setTime(0);
        zip.putNextEntry(entry);
        zip.write(bytes);
        zip.closeEntry();
    }

    private static ApiRequestException invalid(String message) {
        return new ApiRequestException(HttpStatus.UNPROCESSABLE_ENTITY, message);
    }

    private static ApiRequestException tooLarge(String message) {
        return new ApiRequestException(HttpStatus.PAYLOAD_TOO_LARGE, message);
    }
}
