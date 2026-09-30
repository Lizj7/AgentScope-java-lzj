package com.agentscope.platform.api.dto;

import java.time.LocalDateTime;
import java.util.List;

public final class SkillViews {

    private SkillViews() {
    }

    public record SkillView(
            String id,
            String name,
            String displayName,
            String description,
            String skillType,
            String status,
            String latestVersionId,
            LocalDateTime createdAt,
            LocalDateTime updatedAt,
            List<SkillVersionView> versions,
            List<SkillMcpRequirementView> mcpRequirements) {
    }

    public record SkillVersionView(
            String id,
            String skillId,
            int versionNo,
            String markdown,
            String checksum,
            String status,
            String changeNote,
            LocalDateTime createdAt,
            List<SkillAssetView> assets) {
    }

    public record SkillAssetView(
            String id,
            String resourceType,
            String relativePath,
            String mediaType,
            int sizeBytes,
            String checksum) {
    }

    public record SkillMcpRequirementView(
            String id,
            String mcpServerId,
            String mcpServerName,
            String mcpServerDisplayName,
            List<String> requiredTools,
            boolean required) {
    }
}
