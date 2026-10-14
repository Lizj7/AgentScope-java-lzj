package com.agentscope.platform.skillbuilder;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.agentscope.platform.common.exception.ApiRequestException;

import org.apache.commons.compress.archivers.zip.ZipArchiveEntry;
import org.apache.commons.compress.archivers.zip.ZipArchiveOutputStream;
import org.junit.jupiter.api.Test;

import java.io.ByteArrayOutputStream;
import java.util.List;
import java.util.zip.ZipEntry;
import java.util.zip.ZipOutputStream;

class SkillArchiveCodecTest {

    private static final String MARKDOWN =
            "---\nname: test-skill\ndescription: 中文说明\n---\n\n# Use this skill\n";

    @Test
    void shouldRoundTripAllFilesIncludingBinaryAndNonstandardDirectories() {
        byte[] binary = {0, (byte) 255, (byte) 128, 1, 2};
        byte[] zip =
                SkillArchiveCodec.write(
                        MARKDOWN,
                        List.of(
                                new SkillArchiveCodec.Resource(
                                        "assets/logo.png", binary, "image/png"),
                                new SkillArchiveCodec.Resource(
                                        "templates/example.docx",
                                        binary,
                                        "application/octet-stream"),
                                new SkillArchiveCodec.Resource(
                                        "LICENSE", new byte[0], "application/octet-stream")));
        var parsed = SkillArchiveCodec.read(zip);
        assertThat(parsed.markdown()).isEqualTo(MARKDOWN);
        assertThat(parsed.name()).isEqualTo("test-skill");
        assertThat(parsed.resources())
                .extracting(item -> item.path())
                .containsExactly("assets/logo.png", "templates/example.docx", "LICENSE");
        assertThat(parsed.resources().get(0).bytes()).isEqualTo(binary);
        var again =
                SkillArchiveCodec.read(
                        SkillArchiveCodec.write(parsed.markdown(), parsed.resources()));
        assertThat(again.resources().get(1).bytes()).isEqualTo(binary);
    }

    @Test
    void shouldAcceptSingleWrapperFolder() throws Exception {
        byte[] zip =
                archive(
                        "test-skill/SKILL.md",
                        MARKDOWN.getBytes(java.nio.charset.StandardCharsets.UTF_8),
                        "test-skill/references/a.pdf",
                        new byte[] {1, 2, 3});
        assertThat(SkillArchiveCodec.read(zip).resources())
                .singleElement()
                .satisfies(item -> assertThat(item.path()).isEqualTo("references/a.pdf"));
    }

    @Test
    void shouldRejectTraversalMissingDocumentAndConflictingPaths() throws Exception {
        for (String path :
                List.of(
                        "../secret",
                        "/absolute",
                        "assets/../bad",
                        "assets\\bad",
                        "C:/bad",
                        "assets/.snapshot.json",
                        "assets/bad\nname")) {
            byte[] zip =
                    archive(
                            "SKILL.md",
                            MARKDOWN.getBytes(java.nio.charset.StandardCharsets.UTF_8),
                            path,
                            new byte[] {1});
            assertThatThrownBy(() -> SkillArchiveCodec.read(zip))
                    .isInstanceOf(ApiRequestException.class);
        }
        assertThatThrownBy(() -> SkillArchiveCodec.read(new byte[] {1, 2, 3}))
                .isInstanceOf(ApiRequestException.class);
        for (var paths :
                List.of(List.of("README.md", "assets/a.png"), List.of("SKILL.md", "skill.md"))) {
            byte[] zip =
                    archive(
                            paths.get(0),
                            MARKDOWN.getBytes(java.nio.charset.StandardCharsets.UTF_8),
                            paths.get(1),
                            new byte[] {1});
            assertThatThrownBy(() -> SkillArchiveCodec.read(zip))
                    .isInstanceOf(ApiRequestException.class);
        }
        byte[] conflict =
                SkillArchiveCodec.write(
                        MARKDOWN,
                        List.of(
                                new SkillArchiveCodec.Resource(
                                        "assets/a", new byte[0], "application/octet-stream"),
                                new SkillArchiveCodec.Resource(
                                        "assets/a/b", new byte[0], "application/octet-stream")));
        assertThatThrownBy(() -> SkillArchiveCodec.read(conflict))
                .isInstanceOf(ApiRequestException.class);
    }

    @Test
    void shouldRejectSymlinksAndOversizedUnpackedFiles() throws Exception {
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        try (ZipArchiveOutputStream zip = new ZipArchiveOutputStream(out)) {
            ZipArchiveEntry entry = new ZipArchiveEntry("scripts/link");
            entry.setUnixMode(0120777);
            zip.putArchiveEntry(entry);
            zip.write("/etc/passwd".getBytes(java.nio.charset.StandardCharsets.UTF_8));
            zip.closeArchiveEntry();
        }
        assertThatThrownBy(() -> SkillArchiveCodec.read(out.toByteArray()))
                .isInstanceOf(ApiRequestException.class)
                .hasMessageContaining("链接");
        byte[] large =
                archive(
                        "SKILL.md",
                        MARKDOWN.getBytes(java.nio.charset.StandardCharsets.UTF_8),
                        "assets/bomb",
                        new byte[SkillResourceSupport.MAX_FILE_BYTES + 1]);
        assertThatThrownBy(() -> SkillArchiveCodec.read(large))
                .isInstanceOf(ApiRequestException.class)
                .hasMessageContaining("20 MB");
    }

    @Test
    void shouldRejectCaseInsensitiveParentConflictsRegardlessOfEntryOrder() {
        var parent = new SkillArchiveCodec.Resource("Assets/Reports", new byte[0], "text/plain");
        var child =
                new SkillArchiveCodec.Resource("assets/reports/a.txt", new byte[0], "text/plain");
        for (var resources : List.of(List.of(parent, child), List.of(child, parent))) {
            byte[] zip = SkillArchiveCodec.write(MARKDOWN, resources);
            assertThatThrownBy(() -> SkillArchiveCodec.read(zip))
                    .isInstanceOf(ApiRequestException.class)
                    .hasMessageContaining("冲突");
        }
    }

    private byte[] archive(String first, byte[] firstBytes, String second, byte[] secondBytes)
            throws Exception {
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        try (ZipOutputStream zip = new ZipOutputStream(out)) {
            zip.putNextEntry(new ZipEntry(first));
            zip.write(firstBytes);
            zip.closeEntry();
            zip.putNextEntry(new ZipEntry(second));
            zip.write(secondBytes);
            zip.closeEntry();
        }
        return out.toByteArray();
    }
}
