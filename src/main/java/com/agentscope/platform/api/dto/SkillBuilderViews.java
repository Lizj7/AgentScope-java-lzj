package com.agentscope.platform.api.dto;

import com.fasterxml.jackson.databind.JsonNode;
import java.time.LocalDateTime;
import java.util.List;

public final class SkillBuilderViews {

    private SkillBuilderViews() {
    }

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
            List<SkillBuilderAssetView> assets) {
    }

    public record SkillBuilderMessageView(
            String id,
            int sequenceNo,
            String role,
            String content,
            JsonNode metadataJson,
            LocalDateTime createdAt) {
    }

    public record SkillBuilderAssetView(
            String id,
            String resourceType,
            String relativePath,
            String mediaType,
            int sizeBytes,
            String checksum,
            LocalDateTime createdAt) {
    }
}
