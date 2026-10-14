package com.agentscope.platform.persistence.repository;

import com.agentscope.platform.common.constant.ErrorMessages;
import com.agentscope.platform.common.constant.RecordStatus;
import com.agentscope.platform.dto.SkillRequests.SkillCreateRequest;
import com.agentscope.platform.dto.SkillRequests.SkillVersionCreateRequest;
import com.agentscope.platform.persistence.mapper.PmgAgentSkillBindingMapper;
import com.agentscope.platform.persistence.mapper.PmgMcpServerMapper;
import com.agentscope.platform.persistence.mapper.PmgSkillAssetMapper;
import com.agentscope.platform.persistence.mapper.PmgSkillMapper;
import com.agentscope.platform.persistence.mapper.PmgSkillMcpRequirementMapper;
import com.agentscope.platform.persistence.mapper.PmgSkillVersionMapper;
import com.agentscope.platform.persistence.support.JsonColumnMapper;
import com.agentscope.platform.persistence.support.QueryParameters;

import org.springframework.stereotype.Repository;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.HexFormat;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

/** SkillCommandRepository 持久层聚合适配器，协调 Mapper 结果与业务对象转换。 */
@Repository
@lombok.RequiredArgsConstructor
public class SkillCommandRepository {

    private final PmgSkillMapper pmgSkillMapper;

    private final PmgSkillVersionMapper pmgSkillVersionMapper;

    private final PmgAgentSkillBindingMapper pmgAgentSkillBindingMapper;

    private final PmgMcpServerMapper pmgMcpServerMapper;

    private final PmgSkillAssetMapper pmgSkillAssetMapper;

    private final PmgSkillMcpRequirementMapper pmgSkillMcpRequirementMapper;

    private final JsonColumnMapper jsonColumnMapper;

    /** 写入业务记录并保留历史数据。 */
    public String insertSkill(SkillCreateRequest request, List<McpRequirementSource> requirements) {
        return insertSkill(request, requirements, List.of(), "Initial version");
    }

    /** 写入业务记录并保留历史数据。 */
    public String insertPublishedBuilderSkill(
            SkillCreateRequest request,
            List<McpRequirementSource> requirements,
            List<SkillAssetSource> assets) {
        if (!request.publish()) {
            throw new IllegalArgumentException(
                    ErrorMessages.BUILDER_PUBLICATION_REQUIRES_A_PUBLISHED_SKILL);
        }
        return insertSkill(
                request, requirements, assets, "Created with conversational SKILL builder");
    }

    /** 写入业务记录并保留历史数据。 */
    private String insertSkill(
            SkillCreateRequest request,
            List<McpRequirementSource> requirements,
            List<SkillAssetSource> assets,
            String changeNote) {
        String skillId = UUID.randomUUID().toString();
        String versionId = UUID.randomUUID().toString();
        String state = request.publish() ? RecordStatus.PUBLISHED : RecordStatus.DRAFT;

        pmgSkillMapper.insertSkill(
                new QueryParameters()
                        .addValue("id", skillId)
                        .addValue("name", request.name())
                        .addValue("displayName", request.displayName())
                        .addValue("description", request.description())
                        .addValue("skillType", request.skillType())
                        .addValue("status", state)
                        .addValue("latestVersionId", request.publish() ? versionId : null));
        insertVersionRow(versionId, skillId, 1, request.markdown(), state, changeNote);
        copyAssets(versionId, assets);
        replaceRequirements(skillId, requirements);
        return skillId;
    }

    /** 锁定目标记录，保证后续变更的一致性。 */
    public Optional<SkillIdentity> lockSkill(String skillId) {

        return pmgSkillMapper.lockSkill(Map.of("id", skillId)).stream()
                .map(data -> new SkillIdentity(data.getId(), data.getName(), data.getSkillType()))
                .toList()
                .stream()
                .findFirst();
    }

    /** 写入业务记录并保留历史数据。 */
    public String insertVersion(
            SkillIdentity skill,
            SkillVersionCreateRequest request,
            List<McpRequirementSource> requirements) {
        return insertVersionWithAssets(skill, request, requirements, loadLatestAssets(skill.id()));
    }

    /** 写入业务记录并保留历史数据。 */
    public String insertPackageVersion(
            SkillIdentity skill,
            SkillVersionCreateRequest request,
            List<McpRequirementSource> requirements,
            List<SkillAssetSource> assets) {
        return insertVersionWithAssets(skill, request, requirements, assets);
    }

    /** 写入业务记录并保留历史数据。 */
    private String insertVersionWithAssets(
            SkillIdentity skill,
            SkillVersionCreateRequest request,
            List<McpRequirementSource> requirements,
            List<? extends SkillAssetValue> assets) {
        int versionNumber =
                pmgSkillVersionMapper.latestVersionNumber(Map.of("skillId", skill.id()));
        String versionId = UUID.randomUUID().toString();
        String state = request.publish() ? RecordStatus.PUBLISHED : RecordStatus.DRAFT;
        insertVersionRow(
                versionId,
                skill.id(),
                versionNumber + 1,
                request.markdown(),
                state,
                request.changeNote());
        copyAssets(versionId, assets);
        if (request.mcpServerIds() != null) {
            replaceRequirements(skill.id(), requirements);
        }
        if (request.publish()) {
            pmgSkillMapper.publishVersion(Map.of("versionId", versionId, "skillId", skill.id()));
        }
        return versionId;
    }

    /** 处理 boundAgentNames 对应的业务逻辑。 */
    public List<String> boundAgentNames(String skillId, String versionId) {

        QueryParameters parameters = new QueryParameters("skillId", skillId);
        if (versionId != null) {
            parameters.addValue("versionId", versionId);
        }
        return pmgAgentSkillBindingMapper.boundAgentNames(parameters);
    }

    /** 处理 versionExists 对应的业务逻辑。 */
    public boolean versionExists(String skillId, String versionId) {
        Integer count =
                pmgSkillVersionMapper.countVersion(
                        Map.of("skillId", skillId, "versionId", versionId));
        return count != null && count > 0;
    }

    /** 按业务约束删除目标资源。 */
    public void deleteSkill(String skillId) {
        // Preserve immutable content and assets for session snapshots and forensic history.
        pmgSkillVersionMapper.softDeleteVersions(Map.of("skillId", skillId));
        pmgSkillMapper.softDeleteSkill(Map.of("skillId", skillId));
    }

    /** 按业务约束删除目标资源。 */
    public void deleteVersion(String skillId, String versionId) {
        pmgSkillVersionMapper.softDeleteVersion(Map.of("skillId", skillId, "versionId", versionId));
        List<String> published =
                pmgSkillVersionMapper.latestPublishedVersion(Map.of("skillId", skillId));
        pmgSkillMapper.updateLatestVersion(
                new QueryParameters("skillId", skillId)
                        .addValue("versionId", published.isEmpty() ? null : published.get(0))
                        .addValue(
                                "status",
                                published.isEmpty() ? RecordStatus.DRAFT : RecordStatus.PUBLISHED));
    }

    /** 查询并返回匹配的业务数据。 */
    public List<McpRequirementSource> findMcpServers(List<String> serverIds) {
        if (serverIds.isEmpty()) {
            return List.of();
        }

        return pmgMcpServerMapper
                .findRequirementServers(new QueryParameters("serverIds", serverIds))
                .stream()
                .map(
                        data ->
                                new McpRequirementSource(
                                        data.getId(),
                                        data.getName(),
                                        jsonColumnMapper.stringList(data.getToolAllowlistJson())))
                .toList();
    }

    /** 写入业务记录并保留历史数据。 */
    private void insertVersionRow(
            String versionId,
            String skillId,
            int versionNumber,
            String markdown,
            String status,
            String changeNote) {

        pmgSkillVersionMapper.insertVersionRow(
                new QueryParameters()
                        .addValue("id", versionId)
                        .addValue("skillId", skillId)
                        .addValue("versionNo", versionNumber)
                        .addValue("markdown", markdown)
                        .addValue("checksum", sha256(markdown))
                        .addValue("status", status)
                        .addValue("changeNote", changeNote));
    }

    /** 加载持久化数据并整理为业务对象。 */
    public List<SkillAssetSource> loadVersionAssets(String versionId) {
        return pmgSkillAssetMapper.loadVersionAssets(Map.of("id", versionId)).stream()
                .map(
                        row ->
                                new SkillAssetSource(
                                        row.getResourceType(),
                                        row.getRelativePath(),
                                        row.getContent(),
                                        row.getMediaType(),
                                        row.getSizeBytes(),
                                        row.getChecksum(),
                                        row.getObjectKey()))
                .toList();
    }

    /** 加载持久化数据并整理为业务对象。 */
    private List<SkillAssetContent> loadLatestAssets(String skillId) {

        return pmgSkillAssetMapper.loadLatestAssets(Map.of("skillId", skillId)).stream()
                .map(
                        data ->
                                new SkillAssetContent(
                                        data.getResourceType(),
                                        data.getRelativePath(),
                                        data.getContent(),
                                        data.getMediaType(),
                                        data.getSizeBytes(),
                                        data.getChecksum(),
                                        data.getObjectKey()))
                .toList();
    }

    /** 处理 copyAssets 对应的业务逻辑。 */
    private void copyAssets(String versionId, List<? extends SkillAssetValue> assets) {

        for (SkillAssetValue asset : assets) {
            pmgSkillAssetMapper.insertAsset(
                    new QueryParameters()
                            .addValue("id", UUID.randomUUID().toString())
                            .addValue("versionId", versionId)
                            .addValue("resourceType", asset.resourceType())
                            .addValue("relativePath", asset.relativePath())
                            .addValue("content", asset.content())
                            .addValue("objectKey", asset.objectKey())
                            .addValue("mediaType", asset.mediaType())
                            .addValue("sizeBytes", asset.sizeBytes())
                            .addValue("checksum", asset.checksum()));
        }
    }

    /** 处理 replaceRequirements 对应的业务逻辑。 */
    private void replaceRequirements(String skillId, List<McpRequirementSource> requirements) {
        pmgSkillMcpRequirementMapper.deleteRequirements(Map.of("skillId", skillId));

        for (McpRequirementSource requirement : requirements) {
            pmgSkillMcpRequirementMapper.insertRequirement(
                    new QueryParameters()
                            .addValue("id", UUID.randomUUID().toString())
                            .addValue("skillId", skillId)
                            .addValue("serverId", requirement.id())
                            .addValue(
                                    "requiredTools",
                                    jsonColumnMapper.toJson(requirement.toolAllowlist())));
        }
    }

    /** 处理 sha256 对应的业务逻辑。 */
    private static String sha256(String value) {
        try {
            MessageDigest digest = MessageDigest.getInstance("SHA-256");
            return HexFormat.of().formatHex(digest.digest(value.getBytes(StandardCharsets.UTF_8)));
        } catch (NoSuchAlgorithmException exception) {
            throw new IllegalStateException(ErrorMessages.SHA_256_IS_UNAVAILABLE, exception);
        }
    }

    /** SkillIdentity 类型，封装当前模块的数据与行为。 */
    public record SkillIdentity(String id, String name, String skillType) {}

    /** McpRequirementSource 类型，封装当前模块的数据与行为。 */
    public record McpRequirementSource(String id, String name, List<String> toolAllowlist) {}

    /** SkillAssetSource 类型，封装当前模块的数据与行为。 */
    public record SkillAssetSource(
            String resourceType,
            String relativePath,
            String content,
            String mediaType,
            int sizeBytes,
            String checksum,
            String objectKey)
            implements SkillAssetValue {}

    /** SkillAssetContent 类型，封装当前模块的数据与行为。 */
    private record SkillAssetContent(
            String resourceType,
            String relativePath,
            String content,
            String mediaType,
            int sizeBytes,
            String checksum,
            String objectKey)
            implements SkillAssetValue {}

    /** SkillAssetValue 类型，封装当前模块的数据与行为。 */
    private interface SkillAssetValue {

        /** 处理 resourceType 对应的业务逻辑。 */
        String resourceType();

        /** 处理 relativePath 对应的业务逻辑。 */
        String relativePath();

        /** 处理 content 对应的业务逻辑。 */
        String content();

        /** 处理 mediaType 对应的业务逻辑。 */
        String mediaType();

        /** 处理 sizeBytes 对应的业务逻辑。 */
        int sizeBytes();

        /** 处理 checksum 对应的业务逻辑。 */
        String checksum();

        /** 处理 objectKey 对应的业务逻辑。 */
        String objectKey();
    }
}
