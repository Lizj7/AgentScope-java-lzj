package com.agentscope.platform.storage;

import com.agentscope.platform.common.constant.ErrorMessages;
import com.agentscope.platform.common.exception.ApiRequestException;
import com.agentscope.platform.skillbuilder.SkillMarkdownSupport;
import com.agentscope.platform.skillbuilder.SkillResourceSupport;

import io.minio.BucketExistsArgs;
import io.minio.GetObjectArgs;
import io.minio.MakeBucketArgs;
import io.minio.MinioClient;
import io.minio.PutObjectArgs;

import org.springframework.http.HttpStatus;

import java.io.ByteArrayInputStream;
import java.nio.charset.StandardCharsets;

/** Stores immutable attachments as original bytes, addressed by their SHA-256 digest. */
@lombok.RequiredArgsConstructor
public class SkillObjectStorage {

    private final MinioClient client;

    private final String bucket;

    private volatile boolean bucketReady;

    /** 处理 store 对应的业务逻辑。 */
    public String store(String content, String mediaType) {
        return storeBytes(content.getBytes(StandardCharsets.UTF_8), mediaType);
    }

    /** 处理 storeBytes 对应的业务逻辑。 */
    public String storeBytes(byte[] bytes, String mediaType) {
        requireConfigured();
        if (bytes.length > SkillResourceSupport.MAX_FILE_BYTES) {
            throw new ApiRequestException(
                    HttpStatus.PAYLOAD_TOO_LARGE, ErrorMessages.ATTACHMENT_EXCEEDS_THE_20_MB_LIMIT);
        }
        String key = "attachments/sha256/" + SkillMarkdownSupport.sha256(bytes);
        try {
            ensureBucket();
            client.putObject(
                    PutObjectArgs.builder()
                            .bucket(bucket)
                            .object(key)
                            .contentType(mediaType)
                            .stream(new ByteArrayInputStream(bytes), bytes.length, -1)
                            .build());
            return key;
        } catch (Exception exception) {
            throw unavailable();
        }
    }

    /** 解析资源或业务标识对应的内容。 */
    public String resolve(String inlineContent, String objectKey, String checksum) {
        return SkillResourceSupport.utf8(readBytes(inlineContent, objectKey, checksum));
    }

    /** 读取并校验目标资源内容。 */
    public byte[] readBytes(String inlineContent, String objectKey, String checksum) {
        if (objectKey == null || objectKey.isBlank()) {
            return inlineContent.getBytes(StandardCharsets.UTF_8);
        }
        requireConfigured();
        if (!objectKey.matches("attachments/sha256/[a-f0-9]{64}")
                || !objectKey.equals("attachments/sha256/" + checksum)) {
            throw new IllegalStateException(
                    ErrorMessages.INVALID_SKILL_ATTACHMENT_OBJECT_REFERENCE);
        }
        try (var response =
                client.getObject(
                        GetObjectArgs.builder().bucket(bucket).object(objectKey).build())) {
            byte[] bytes = response.readNBytes(SkillResourceSupport.MAX_FILE_BYTES + 1);
            if (bytes.length > SkillResourceSupport.MAX_FILE_BYTES
                    || !checksum.equals(SkillMarkdownSupport.sha256(bytes))) {
                throw new IllegalStateException(ErrorMessages.SKILL_ATTACHMENT_CHECKSUM_MISMATCH);
            }
            return bytes;
        } catch (IllegalStateException exception) {
            throw exception;
        } catch (Exception exception) {
            throw unavailable();
        }
    }

    /** 处理 ensureBucket 对应的业务逻辑。 */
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

    /** 检查业务前置条件，不满足时抛出统一异常。 */
    private void requireConfigured() {
        if (client == null) {
            throw new ApiRequestException(
                    HttpStatus.SERVICE_UNAVAILABLE,
                    ErrorMessages.RUSTFS_CREDENTIALS_ARE_NOT_CONFIGURED);
        }
    }

    /** 处理 unavailable 对应的业务逻辑。 */
    private ApiRequestException unavailable() {
        return new ApiRequestException(
                HttpStatus.SERVICE_UNAVAILABLE, "SKILL attachment storage unavailable");
    }
}
