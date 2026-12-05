package com.hzbank.risk.newsagent.dto.platform;

import com.fasterxml.jackson.databind.JsonNode;

import java.time.LocalDateTime;
import java.util.List;

/** SkillBuilderViews 类型，封装当前模块的数据与行为。 */
public final class SkillBuilderViews {

    /** 创建业务对象并返回处理结果。 */
    private SkillBuilderViews() {}

    /** SkillBuilderSessionView 类型，封装当前模块的数据与行为。 */
    public record SkillBuilderSessionView(
            String id,
            String title,
            String status,
            String suggestedName,
            String suggestedDisplayName,
            String suggestedDescription,
            String suggestedSkillType,
            String draftMarkdown,
            int readiness,
            List<String> missingInformation,
            JsonNode resourceStructure,
            String publishedSkillId,
            LocalDateTime createdAt,
            LocalDateTime updatedAt,
            List<SkillBuilderMessageView> messages,
            List<SkillBuilderAssetView> assets) {}

    /** SkillBuilderMessageView 类型，封装当前模块的数据与行为。 */
    public record SkillBuilderMessageView(
            String id,
            int sequenceNo,
            String role,
            String content,
            JsonNode metadataJson,
            LocalDateTime createdAt) {}

    /** SkillBuilderAssetView 类型，封装当前模块的数据与行为。 */
    public record SkillBuilderAssetView(
            String id,
            String resourceType,
            String relativePath,
            String mediaType,
            int sizeBytes,
            String checksum,
            LocalDateTime createdAt) {}
}
