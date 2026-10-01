package com.agentscope.platform.runtime;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.agentscope.platform.config.PlatformProperties;
import com.agentscope.platform.runtime.RuntimeModels.SkillAsset;
import com.agentscope.platform.runtime.RuntimeModels.SkillPackage;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class SkillPackageMaterializerTest {

    @TempDir
    Path temporaryDirectory;

    @Test
    void shouldHashResourcePathAndContentAndCreateImmutableSnapshot() throws Exception {
        SkillPackageMaterializer materializer = materializer();
        SkillPackage first = skill("references/a.txt", "alpha");
        SkillPackage second = skill("references/b.txt", "alpha");

        assertThat(materializer.packageChecksum(first))
                .isNotEqualTo(materializer.packageChecksum(second));

        List<Path> paths = materializer.materializeRun("session-1", "run-1", List.of(first));
        assertThat(Files.readString(paths.get(0).resolve("SKILL.md"))).isEqualTo(first.markdown());

        assertThatThrownBy(() -> materializer.materializeRun(
                "session-1", "run-1", List.of(second)))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("immutable");
    }

    @Test
    void shouldRejectResourceTraversalAndReservedFiles() {
        SkillPackageMaterializer materializer = materializer();

        assertThatThrownBy(() -> materializer.ensureCache(skill("../secret.txt", "value")))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> materializer.ensureCache(skill("SKILL.md", "override")))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("reserved");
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
