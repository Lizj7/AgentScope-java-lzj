package com.agentscope.platform.storage;

import com.agentscope.platform.api.ApiRequestException;
import com.agentscope.platform.skillbuilder.SkillMarkdownSupport;
import com.agentscope.platform.skillbuilder.SkillResourceSupport;
import io.minio.BucketExistsArgs;
import io.minio.GetObjectArgs;
import io.minio.MakeBucketArgs;
import io.minio.MinioClient;
import io.minio.PutObjectArgs;
import java.io.ByteArrayInputStream;
import java.nio.charset.StandardCharsets;
import java.util.concurrent.TimeUnit;
import okhttp3.OkHttpClient;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;

/** Stores immutable attachments as original bytes, addressed by their SHA-256 digest. */
@Component
public class SkillObjectStorage {

    private final MinioClient client;

    private final String bucket;

    private volatile boolean bucketReady;

    public SkillObjectStorage(
            @Value("${skill-storage.endpoint}") String endpoint,
            @Value("${skill-storage.access-key}") String accessKey,
            @Value("${skill-storage.secret-key}") String secretKey,
            @Value("${skill-storage.region}") String region,
            @Value("${skill-storage.bucket}") String bucket) {
        this.bucket = bucket;
        this.client = accessKey.isBlank() || secretKey.isBlank() ? null : MinioClient.builder()
                .endpoint(endpoint)
                .credentials(accessKey, secretKey)
                .region(region)
                .httpClient(new OkHttpClient.Builder()
                        .connectTimeout(5, TimeUnit.SECONDS)
                        .readTimeout(30, TimeUnit.SECONDS)
                        .callTimeout(60, TimeUnit.SECONDS)
                        .build())
                .build();
    }

    public String store(String content, String mediaType) {
        return storeBytes(content.getBytes(StandardCharsets.UTF_8), mediaType);
    }

    public String storeBytes(byte[] bytes, String mediaType) {
        requireConfigured();
        if (bytes.length > SkillResourceSupport.MAX_FILE_BYTES) {
            throw new ApiRequestException(HttpStatus.PAYLOAD_TOO_LARGE, "Attachment exceeds the 20 MB limit");
        }
        String key = "attachments/sha256/" + SkillMarkdownSupport.sha256(bytes);
        try {
            ensureBucket();
            client.putObject(PutObjectArgs.builder().bucket(bucket).object(key)
                    .contentType(mediaType)
                    .stream(new ByteArrayInputStream(bytes), bytes.length, -1)
                    .build());
            return key;
        } catch (Exception exception) {
            throw unavailable();
        }
    }

    public String resolve(String inlineContent, String objectKey, String checksum) {
        return SkillResourceSupport.utf8(readBytes(inlineContent, objectKey, checksum));
    }

    public byte[] readBytes(String inlineContent, String objectKey, String checksum) {
        if (objectKey == null || objectKey.isBlank()) {
            return inlineContent.getBytes(StandardCharsets.UTF_8);
        }
        requireConfigured();
        if (!objectKey.matches("attachments/sha256/[a-f0-9]{64}")
                || !objectKey.equals("attachments/sha256/" + checksum)) {
            throw new IllegalStateException("Invalid SKILL attachment object reference");
        }
        try (var response = client.getObject(GetObjectArgs.builder().bucket(bucket).object(objectKey).build())) {
            byte[] bytes = response.readNBytes(SkillResourceSupport.MAX_FILE_BYTES + 1);
            if (bytes.length > SkillResourceSupport.MAX_FILE_BYTES
                    || !checksum.equals(SkillMarkdownSupport.sha256(bytes))) {
                throw new IllegalStateException("SKILL attachment checksum mismatch");
            }
            return bytes;
        } catch (IllegalStateException exception) {
            throw exception;
        } catch (Exception exception) {
            throw unavailable();
        }
    }

    private synchronized void ensureBucket() throws Exception {
        if (!bucketReady) {
            if (!client.bucketExists(BucketExistsArgs.builder().bucket(bucket).build())) {
                try {
                    client.makeBucket(MakeBucketArgs.builder().bucket(bucket).build());
                } catch (Exception exception) {
                    // Another application instance may have created the same bucket.
                    if (!client.bucketExists(BucketExistsArgs.builder().bucket(bucket).build())) {
                        throw exception;
                    }
                }
            }
            bucketReady = true;
        }
    }

    private void requireConfigured() {
        if (client == null) {
            throw new ApiRequestException(HttpStatus.SERVICE_UNAVAILABLE,
                    "RustFS credentials are not configured");
        }
    }

    private ApiRequestException unavailable() {
        return new ApiRequestException(HttpStatus.SERVICE_UNAVAILABLE, "SKILL attachment storage unavailable");
    }
}
