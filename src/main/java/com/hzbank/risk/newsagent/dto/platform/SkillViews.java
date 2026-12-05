package com.hzbank.risk.newsagent.dto.platform;

import java.time.LocalDateTime;
import java.util.List;

/** SkillViews 类型，封装当前模块的数据与行为。 */
public final class SkillViews {

    /** 创建业务对象并返回处理结果。 */
    private SkillViews() {}

    /** SkillView 类型，封装当前模块的数据与行为。 */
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
            String operNo,
            String roleNo,
            List<SkillVersionView> versions,
            List<SkillMcpRequirementView> mcpRequirements) {}

    /** SkillVersionView 类型，封装当前模块的数据与行为。 */
    public record SkillVersionView(
            String id,
            String skillId,
            int versionNo,
            String markdown,
            String checksum,
            String status,
            String changeNote,
            LocalDateTime createdAt,
            List<SkillAssetView> assets) {}

    /** SkillAssetView 类型，封装当前模块的数据与行为。 */
    public record SkillAssetView(
            String id,
            String resourceType,
            String relativePath,
            String mediaType,
            int sizeBytes,
            String checksum) {}

    /** SkillMcpRequirementView 类型，封装当前模块的数据与行为。 */
    public record SkillMcpRequirementView(
            String id,
            String mcpServerId,
            String mcpServerName,
            String mcpServerDisplayName,
            List<String> requiredTools,
            boolean required) {}
}
