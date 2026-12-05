package com.hzbank.risk.newsagent.repository.platform;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.hzbank.risk.newsagent.common.platform.constant.ErrorMessages;
import com.hzbank.risk.newsagent.common.platform.constant.RecordStatus;
import com.hzbank.risk.newsagent.dto.platform.SkillRequests.SkillCreateRequest;
import com.hzbank.risk.newsagent.dto.platform.SkillRequests.SkillVersionCreateRequest;
import com.hzbank.risk.newsagent.entity.platform.PmgMcpServerEntity;
import com.hzbank.risk.newsagent.entity.platform.PmgSkillAssetEntity;
import com.hzbank.risk.newsagent.entity.platform.PmgSkillEntity;
import com.hzbank.risk.newsagent.entity.platform.PmgSkillMcpRequirementEntity;
import com.hzbank.risk.newsagent.entity.platform.PmgSkillVersionEntity;
import com.hzbank.risk.newsagent.mapper.platform.PmgAgentSkillBindingMapper;
import com.hzbank.risk.newsagent.mapper.platform.PmgMcpServerMapper;
import com.hzbank.risk.newsagent.mapper.platform.PmgSkillAssetMapper;
import com.hzbank.risk.newsagent.mapper.platform.PmgSkillMapper;
import com.hzbank.risk.newsagent.mapper.platform.PmgSkillMcpRequirementMapper;
import com.hzbank.risk.newsagent.mapper.platform.PmgSkillVersionMapper;
import com.hzbank.risk.newsagent.mapper.platform.support.JsonColumnMapper;

import com.hzbank.risk.newsagent.util.IdGenerator;
import org.springframework.stereotype.Repository;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.time.LocalDateTime;
import java.util.HexFormat;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

/** SKILL 写操作仓储（单表操作使用 MyBatis-Plus Wrapper，行锁与子查询/JOIN 使用强类型 XML）。 */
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

    /** 创建新的 SKILL 及其初始版本（operNo 取自登录上下文，roleNo 由前端传入）。 */
    public String insertSkill(
            SkillCreateRequest request,
            List<McpRequirementSource> requirements,
            String operNo,
            String roleNo) {
        return insertSkill(request, requirements, List.of(), "Initial version", operNo, roleNo);
    }

    /** 将对话构建器草稿发布为已发布状态的 SKILL 及附件资产。 */
    public String insertPublishedBuilderSkill(
            SkillCreateRequest request,
            List<McpRequirementSource> requirements,
            List<SkillAssetSource> assets,
            String operNo,
            String roleNo) {
        if (!request.publish()) {
            throw new IllegalArgumentException(
                    ErrorMessages.BUILDER_PUBLICATION_REQUIRES_A_PUBLISHED_SKILL);
        }
        return insertSkill(
                request,
                requirements,
                assets,
                "Created with conversational SKILL builder",
                operNo,
                roleNo);
    }

    private String insertSkill(
            SkillCreateRequest request,
            List<McpRequirementSource> requirements,
            List<SkillAssetSource> assets,
            String changeNote,
            String operNo,
            String roleNo) {
        String skillId = IdGenerator.skillId();
        String versionId = IdGenerator.skillVersionId();
        String state = request.publish() ? RecordStatus.PUBLISHED : RecordStatus.DRAFT;

        PmgSkillEntity skill = new PmgSkillEntity();
        skill.setId(skillId);
        skill.setName(request.name());
        skill.setDisplayName(request.displayName());
        skill.setDescription(request.description());
        skill.setSkillType(request.skillType());
        skill.setStatus(state);
        skill.setLatestVersionId(request.publish() ? versionId : null);
        skill.setOperNo(operNo);
        skill.setRoleNo(roleNo);
        pmgSkillMapper.insert(skill);

        insertVersionRow(versionId, skillId, 1, request.markdown(), state, changeNote);
        copyAssets(versionId, assets);
        replaceRequirements(skillId, requirements);
        return skillId;
    }

    /** 加悲观行锁查询未删除的 SKILL 标识。 */
    public Optional<SkillIdentity> lockSkill(String skillId) {
        return pmgSkillMapper.lockActiveSkillById(skillId).stream()
                .findFirst()
                .map(data -> new SkillIdentity(data.getId(), data.getName(), data.getSkillType()));
    }

    /** 基于当前最新版本资产复制并创建新的 SKILL 版本。 */
    public String insertVersion(
            SkillIdentity skill,
            SkillVersionCreateRequest request,
            List<McpRequirementSource> requirements) {
        return insertVersionWithAssets(skill, request, requirements, loadLatestAssets(skill.id()));
    }

    /** 使用显式传入的附件资产列表创建新的 SKILL 版本。 */
    public String insertPackageVersion(
            SkillIdentity skill,
            SkillVersionCreateRequest request,
            List<McpRequirementSource> requirements,
            List<SkillAssetSource> assets) {
        return insertVersionWithAssets(skill, request, requirements, assets);
    }

    private String insertVersionWithAssets(
            SkillIdentity skill,
            SkillVersionCreateRequest request,
            List<McpRequirementSource> requirements,
            List<? extends SkillAssetValue> assets) {
        Integer latest = pmgSkillVersionMapper.findLatestVersionNumber(skill.id());
        int versionNumber = latest == null ? 0 : latest;
        String versionId = IdGenerator.skillVersionId();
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
            pmgSkillMapper.update(
                    null,
                    new LambdaUpdateWrapper<PmgSkillEntity>()
                            .set(PmgSkillEntity::getLatestVersionId, versionId)
                            .set(PmgSkillEntity::getStatus, RecordStatus.PUBLISHED)
                            .set(PmgSkillEntity::getUpdatedAt, LocalDateTime.now())
                            .eq(PmgSkillEntity::getId, skill.id()));
        }
        return versionId;
    }

    /** 查询引用了该 SKILL（及可选版本）的智能体名称清单。 */
    public List<String> boundAgentNames(String skillId, String versionId) {
        return pmgAgentSkillBindingMapper.findBoundAgentNames(skillId, versionId);
    }

    /** 校验指定 SKILL 版本存在且未软删除。 */
    public boolean versionExists(String skillId, String versionId) {
        Long count =
                pmgSkillVersionMapper.selectCount(
                        new LambdaQueryWrapper<PmgSkillVersionEntity>()
                                .eq(PmgSkillVersionEntity::getSkillId, skillId)
                                .eq(PmgSkillVersionEntity::getId, versionId)
                                .ne(PmgSkillVersionEntity::getStatus, RecordStatus.DELETED));
        return count != null && count > 0;
    }

    /** 软删除 SKILL 及其下全部版本（保留不可变正文与资产以供历史快照追溯）。 */
    public void deleteSkill(String skillId) {
        pmgSkillVersionMapper.update(
                null,
                new LambdaUpdateWrapper<PmgSkillVersionEntity>()
                        .set(PmgSkillVersionEntity::getStatus, RecordStatus.DELETED)
                        .eq(PmgSkillVersionEntity::getSkillId, skillId));
        pmgSkillMapper.update(
                null,
                new LambdaUpdateWrapper<PmgSkillEntity>()
                        .set(PmgSkillEntity::getStatus, RecordStatus.DELETED)
                        .set(PmgSkillEntity::getLatestVersionId, null)
                        .set(PmgSkillEntity::getUpdatedAt, LocalDateTime.now())
                        .eq(PmgSkillEntity::getId, skillId));
    }

    /** 软删除单个 SKILL 版本并重算父级 latestVersionId 与状态。 */
    public void deleteVersion(String skillId, String versionId) {
        pmgSkillVersionMapper.update(
                null,
                new LambdaUpdateWrapper<PmgSkillVersionEntity>()
                        .set(PmgSkillVersionEntity::getStatus, RecordStatus.DELETED)
                        .eq(PmgSkillVersionEntity::getId, versionId)
                        .eq(PmgSkillVersionEntity::getSkillId, skillId));
        PmgSkillVersionEntity latestPublished =
                pmgSkillVersionMapper.selectOne(
                        new LambdaQueryWrapper<PmgSkillVersionEntity>()
                                .select(PmgSkillVersionEntity::getId)
                                .eq(PmgSkillVersionEntity::getSkillId, skillId)
                                .eq(PmgSkillVersionEntity::getStatus, RecordStatus.PUBLISHED)
                                .orderByDesc(PmgSkillVersionEntity::getVersionNo)
                                .last("LIMIT 1"));
        String latestId = latestPublished == null ? null : latestPublished.getId();
        pmgSkillMapper.update(
                null,
                new LambdaUpdateWrapper<PmgSkillEntity>()
                        .set(PmgSkillEntity::getLatestVersionId, latestId)
                        .set(
                                PmgSkillEntity::getStatus,
                                latestId == null ? RecordStatus.DRAFT : RecordStatus.PUBLISHED)
                        .set(PmgSkillEntity::getUpdatedAt, LocalDateTime.now())
                        .eq(PmgSkillEntity::getId, skillId));
    }

    /** 批量查询 SKILL 依赖校验所需的 MCP 服务元数据。 */
    public List<McpRequirementSource> findMcpServers(List<String> serverIds) {
        if (serverIds.isEmpty()) {
            return List.of();
        }
        return pmgMcpServerMapper
                .selectList(
                        new LambdaQueryWrapper<PmgMcpServerEntity>()
                                .select(
                                        PmgMcpServerEntity::getId,
                                        PmgMcpServerEntity::getName,
                                        PmgMcpServerEntity::getToolAllowlistJson)
                                .in(PmgMcpServerEntity::getId, serverIds))
                .stream()
                .map(
                        data ->
                                new McpRequirementSource(
                                        data.getId(),
                                        data.getName(),
                                        jsonColumnMapper.stringList(data.getToolAllowlistJson())))
                .toList();
    }

    /** 查询指定版本的全部附件资产。 */
    public List<SkillAssetSource> loadVersionAssets(String versionId) {
        return pmgSkillAssetMapper
                .selectList(
                        new LambdaQueryWrapper<PmgSkillAssetEntity>()
                                .eq(PmgSkillAssetEntity::getSkillVersionId, versionId)
                                .orderByAsc(PmgSkillAssetEntity::getRelativePath))
                .stream()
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

    private void insertVersionRow(
            String versionId,
            String skillId,
            int versionNumber,
            String markdown,
            String status,
            String changeNote) {
        PmgSkillVersionEntity version = new PmgSkillVersionEntity();
        version.setId(versionId);
        version.setSkillId(skillId);
        version.setVersionNo(versionNumber);
        version.setMarkdown(markdown);
        version.setChecksum(sha256(markdown));
        version.setStatus(status);
        version.setChangeNote(changeNote);
        pmgSkillVersionMapper.insert(version);
    }

    private List<SkillAssetContent> loadLatestAssets(String skillId) {
        return pmgSkillAssetMapper.loadLatestVersionAssets(skillId).stream()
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

    private void copyAssets(String versionId, List<? extends SkillAssetValue> assets) {
        for (SkillAssetValue asset : assets) {
            PmgSkillAssetEntity entity = new PmgSkillAssetEntity();
            entity.setId(IdGenerator.bindingId());
            entity.setSkillVersionId(versionId);
            entity.setResourceType(asset.resourceType());
            entity.setRelativePath(asset.relativePath());
            entity.setContent(asset.content());
            entity.setObjectKey(asset.objectKey());
            entity.setMediaType(asset.mediaType());
            entity.setSizeBytes(asset.sizeBytes());
            entity.setChecksum(asset.checksum());
            pmgSkillAssetMapper.insert(entity);
        }
    }

    private void replaceRequirements(String skillId, List<McpRequirementSource> requirements) {
        pmgSkillMcpRequirementMapper.delete(
                new LambdaQueryWrapper<PmgSkillMcpRequirementEntity>()
                        .eq(PmgSkillMcpRequirementEntity::getSkillId, skillId));
        for (McpRequirementSource requirement : requirements) {
            PmgSkillMcpRequirementEntity entity = new PmgSkillMcpRequirementEntity();
            entity.setId(IdGenerator.bindingId());
            entity.setSkillId(skillId);
            entity.setMcpServerId(requirement.id());
            entity.setRequiredToolsJson(jsonColumnMapper.toJson(requirement.toolAllowlist()));
            entity.setRequired(Boolean.TRUE);
            pmgSkillMcpRequirementMapper.insert(entity);
        }
    }

    private static String sha256(String value) {
        try {
            MessageDigest digest = MessageDigest.getInstance("SHA-256");
            return HexFormat.of().formatHex(digest.digest(value.getBytes(StandardCharsets.UTF_8)));
        } catch (NoSuchAlgorithmException exception) {
            throw new IllegalStateException(ErrorMessages.SHA_256_IS_UNAVAILABLE, exception);
        }
    }

    public record SkillIdentity(String id, String name, String skillType) {}

    public record McpRequirementSource(String id, String name, List<String> toolAllowlist) {}

    public record SkillAssetSource(
            String resourceType,
            String relativePath,
            String content,
            String mediaType,
            int sizeBytes,
            String checksum,
            String objectKey)
            implements SkillAssetValue {}

    private record SkillAssetContent(
            String resourceType,
            String relativePath,
            String content,
            String mediaType,
            int sizeBytes,
            String checksum,
            String objectKey)
            implements SkillAssetValue {}

    private interface SkillAssetValue {
        String resourceType();

        String relativePath();

        String content();

        String mediaType();

        int sizeBytes();

        String checksum();

        String objectKey();
    }
}
