package com.agentscope.platform.runtime;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.agentscope.platform.config.PlatformProperties;
import com.agentscope.platform.runtime.RuntimeModels.SkillAsset;
import com.agentscope.platform.runtime.RuntimeModels.SkillPackage;
import com.fasterxml.jackson.databind.ObjectMapper;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

class SkillPackageMaterializerTest {

    @TempDir Path temporaryDirectory;

    @Test
    void shouldHashResourcePathAndContentAndCreateImmutableSnapshot() throws Exception {
        SkillPackageMaterializer materializer = materializer();
        SkillPackage first = skill("references/a.txt", "alpha");
        SkillPackage second = skill("references/b.txt", "alpha");

        assertThat(materializer.packageChecksum(first))
                .isNotEqualTo(materializer.packageChecksum(second));

        List<Path> paths = materializer.materializeRun("session-1", "run-1", List.of(first));
        assertThat(Files.readString(paths.get(0).resolve("SKILL.md"))).isEqualTo(first.markdown());

        assertThatThrownBy(() -> materializer.materializeRun("session-1", "run-1", List.of(second)))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("不可修改");
    }

    @Test
    void shouldRejectResourceTraversalAndReservedFiles() {
        SkillPackageMaterializer materializer = materializer();

        assertThatThrownBy(() -> materializer.ensureCache(skill("../secret.txt", "value")))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> materializer.ensureCache(skill("SKILL.md", "override")))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("保留路径");
    }

    @Test
    void shouldPreserveBinaryBytesAndDetectCacheCorruption() throws Exception {
        byte[] bytes = {0, (byte) 255, (byte) 128, 10};
        SkillPackage source = skill("assets/logo.png", "unused");
        SkillPackage binary =
                new SkillPackage(
                        source.skillId(),
                        source.versionId(),
                        source.versionNo(),
                        source.name(),
                        source.description(),
                        source.role(),
                        source.markdown(),
                        source.versionChecksum(),
                        List.of(new SkillAsset("assets/logo.png", bytes, "checksum", "image/png")));
        SkillPackageMaterializer materializer = materializer();
        Path path =
                materializer.materializeRun("session-binary", "run-binary", List.of(binary)).get(0);
        assertThat(Files.readAllBytes(path.resolve("assets/logo.png"))).isEqualTo(bytes);
        assertThat(binary.assets().get(0).content())
                .contains("File resource")
                .doesNotContain("unused");
        Path cache = materializer.ensureCache(binary);
        Files.write(cache.resolve("assets/logo.png"), new byte[] {1, 2});
        assertThatThrownBy(() -> materializer.ensureCache(binary))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("资源不匹配");
    }

    @Test
    void shouldRejectChangedRunFilesEvenWhenManifestAndCacheRemainIntact() throws Exception {
        SkillPackageMaterializer materializer = materializer();
        SkillPackage source = skill("references/a.txt", "alpha");
        Path run = materializer.materializeRun("session-1", "run-1", List.of(source)).get(0);
        Files.writeString(run.resolve("references/a.txt"), "modified by prior execution");

        assertThatThrownBy(() -> materializer.materializeRun("session-1", "run-1", List.of(source)))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("资源不匹配");
        assertThat(Files.readString(materializer.ensureCache(source).resolve("references/a.txt")))
                .isEqualTo("alpha");
    }

    @Test
    void shouldRejectMissingRunFilesOnReuse() throws Exception {
        SkillPackageMaterializer materializer = materializer();
        SkillPackage source = skill("references/a.txt", "alpha");
        Path run = materializer.materializeRun("session-1", "run-1", List.of(source)).get(0);
        Files.delete(run.resolve("SKILL.md"));

        assertThatThrownBy(() -> materializer.materializeRun("session-1", "run-1", List.of(source)))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("不完整");
    }

    private SkillPackageMaterializer materializer() {
        PlatformProperties properties = new PlatformProperties();
        properties.setSkillCacheRoot(temporaryDirectory.resolve("cache").toString());
        properties.setRuntimeRunRoot(temporaryDirectory.resolve("runs").toString());
        return new SkillPackageMaterializer(properties, new ObjectMapper());
    }

    private SkillPackage skill(String path, String content) {
        return new SkillPackage(
                "skill-id",
                "version-id",
                1,
                "test-skill",
                "description",
                "orchestrator",
                "---\nname: test-skill\n---\n# Test",
                "version-checksum",
                List.of(new SkillAsset(path, content, "asset-checksum")));
    }
}
