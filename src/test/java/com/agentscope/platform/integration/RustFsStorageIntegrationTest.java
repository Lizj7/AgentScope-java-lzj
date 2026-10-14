package com.agentscope.platform.integration;

import static org.assertj.core.api.Assertions.assertThat;

import com.agentscope.platform.skillbuilder.SkillMarkdownSupport;
import com.agentscope.platform.storage.SkillObjectStorage;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;

import java.io.Reader;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Properties;
import java.util.UUID;

@EnabledIfEnvironmentVariable(named = "RUN_RUSTFS_INTEGRATION_TESTS", matches = "true")
class RustFsStorageIntegrationTest {

    @Test
    void shouldRoundTripLocalRustFsWithAuthentication() throws Exception {
        Properties config = new Properties();
        try (Reader reader = Files.newBufferedReader(Path.of(".env.local"))) {
            config.load(reader);
        }
        SkillObjectStorage storage =
                new com.agentscope.platform.config.StorageConfiguration()
                        .skillObjectStorage(
                                config.getProperty("RUSTFS_ENDPOINT"),
                                config.getProperty("RUSTFS_ACCESS_KEY"),
                                config.getProperty("RUSTFS_SECRET_KEY"),
                                config.getProperty("RUSTFS_REGION"),
                                config.getProperty("RUSTFS_BUCKET"));
        String content = "# RustFS 中文附件验证 " + UUID.randomUUID() + "\nprint('hello')\n";
        String key = storage.store(content, "text/plain");
        assertThat(storage.resolve("", key, SkillMarkdownSupport.sha256(content)))
                .isEqualTo(content);
        byte[] binary = {0, (byte) 255, (byte) 128, 10};
        String binaryKey = storage.storeBytes(binary, "application/octet-stream");
        assertThat(storage.readBytes("", binaryKey, SkillMarkdownSupport.sha256(binary)))
                .isEqualTo(binary);
        String emptyKey = storage.store("", "text/plain");
        assertThat(storage.resolve("", emptyKey, SkillMarkdownSupport.sha256(""))).isEmpty();
    }
}
