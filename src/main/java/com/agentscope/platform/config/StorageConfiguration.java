package com.agentscope.platform.config;

import com.agentscope.platform.common.constant.ResourceLimits;
import com.agentscope.platform.storage.SkillObjectStorage;

import io.minio.MinioClient;

import okhttp3.OkHttpClient;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.util.concurrent.TimeUnit;

/** 统一装配对象存储客户端，凭据仅来自环境配置。 */
@Configuration(proxyBeanMethods = false)
public class StorageConfiguration {

    /** 使用超时受限的客户端创建附件存储适配器。 */
    @Bean
    public SkillObjectStorage skillObjectStorage(
            @Value("${skill-storage.endpoint}") String endpoint,
            @Value("${skill-storage.access-key}") String accessKey,
            @Value("${skill-storage.secret-key}") String secretKey,
            @Value("${skill-storage.region}") String region,
            @Value("${skill-storage.bucket}") String bucket) {
        // 未配置凭据时仍允许读取历史内联附件；上传时由存储适配器给出中文错误。
        MinioClient client =
                accessKey.isBlank() || secretKey.isBlank()
                        ? null
                        : MinioClient.builder()
                                .endpoint(endpoint)
                                .credentials(accessKey, secretKey)
                                .region(region)
                                .httpClient(
                                        new OkHttpClient.Builder()
                                                .connectTimeout(
                                                        ResourceLimits
                                                                .STORAGE_CONNECT_TIMEOUT_SECONDS,
                                                        TimeUnit.SECONDS)
                                                .readTimeout(
                                                        ResourceLimits.STORAGE_READ_TIMEOUT_SECONDS,
                                                        TimeUnit.SECONDS)
                                                .callTimeout(
                                                        ResourceLimits.STORAGE_CALL_TIMEOUT_SECONDS,
                                                        TimeUnit.SECONDS)
                                                .build())
                                .build();
        return new SkillObjectStorage(client, bucket);
    }
}
