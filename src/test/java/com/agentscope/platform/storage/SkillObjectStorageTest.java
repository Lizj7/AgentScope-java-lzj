package com.agentscope.platform.storage;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.agentscope.platform.common.exception.ApiRequestException;
import com.agentscope.platform.skillbuilder.SkillMarkdownSupport;
import com.sun.net.httpserver.HttpServer;

import org.junit.jupiter.api.Test;

import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.util.concurrent.atomic.AtomicReference;

class SkillObjectStorageTest {

    @Test
    void shouldStoreUtf8BytesAndVerifyDownloadedContent() throws Exception {
        AtomicReference<byte[]> stored = new AtomicReference<>();
        HttpServer server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        server.createContext(
                "/skills",
                exchange -> {
                    try (exchange) {
                        if ("HEAD".equals(exchange.getRequestMethod())) {
                            exchange.sendResponseHeaders(200, -1);
                        } else if ("PUT".equals(exchange.getRequestMethod())) {
                            stored.set(exchange.getRequestBody().readAllBytes());
                            exchange.getResponseHeaders().add("ETag", "\"test\"");
                            exchange.sendResponseHeaders(200, -1);
                        } else {
                            byte[] bytes = stored.get();
                            exchange.sendResponseHeaders(200, bytes.length);
                            exchange.getResponseBody().write(bytes);
                        }
                    }
                });
        server.start();
        try {
            SkillObjectStorage storage =
                    new com.agentscope.platform.config.StorageConfiguration()
                            .skillObjectStorage(
                                    "http://127.0.0.1:" + server.getAddress().getPort(),
                                    "test",
                                    "test-secret",
                                    "us-east-1",
                                    "skills");
            String content = "# 中文参考\nprint('hello')\n";
            String checksum = SkillMarkdownSupport.sha256(content);
            String key = storage.store(content, "text/plain");
            assertThat(key).isEqualTo("attachments/sha256/" + checksum);
            assertThat(stored.get()).isEqualTo(content.getBytes(StandardCharsets.UTF_8));
            assertThat(storage.resolve("", key, checksum)).isEqualTo(content);
            stored.set("corrupted".getBytes(StandardCharsets.UTF_8));
            assertThatThrownBy(() -> storage.resolve("", key, checksum))
                    .isInstanceOf(IllegalStateException.class)
                    .hasMessageContaining("校验值不匹配");
            assertThatThrownBy(() -> storage.resolve("", "../other", checksum))
                    .isInstanceOf(IllegalStateException.class)
                    .hasMessageContaining("对象引用");
        } finally {
            server.stop(0);
        }
    }

    @Test
    void shouldReadLegacyContentWithoutCredentialsAndFailNewUploadsClearly() {
        SkillObjectStorage storage =
                new com.agentscope.platform.config.StorageConfiguration()
                        .skillObjectStorage("http://127.0.0.1:9000", "", "", "us-east-1", "skills");
        assertThat(storage.resolve("legacy", null, "old")).isEqualTo("legacy");
        assertThatThrownBy(() -> storage.store("new", "text/plain"))
                .isInstanceOf(ApiRequestException.class)
                .hasMessageContaining("凭据");
    }
}
