package com.hzbank.risk.newsagent.repository.platform;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.hzbank.risk.newsagent.common.platform.constant.RecordStatus;
import com.hzbank.risk.newsagent.dto.platform.SkillViews.SkillAssetView;
import com.hzbank.risk.newsagent.dto.platform.SkillViews.SkillMcpRequirementView;
import com.hzbank.risk.newsagent.dto.platform.SkillViews.SkillVersionView;
import com.hzbank.risk.newsagent.dto.platform.SkillViews.SkillView;
import com.hzbank.risk.newsagent.entity.platform.PmgSkillAssetEntity;
import com.hzbank.risk.newsagent.entity.platform.PmgSkillEntity;
import com.hzbank.risk.newsagent.entity.platform.PmgSkillVersionEntity;
import com.hzbank.risk.newsagent.mapper.platform.PmgSkillAssetMapper;
import com.hzbank.risk.newsagent.mapper.platform.PmgSkillMapper;
import com.hzbank.risk.newsagent.mapper.platform.PmgSkillMcpRequirementMapper;
import com.hzbank.risk.newsagent.mapper.platform.PmgSkillVersionMapper;
import com.hzbank.risk.newsagent.mapper.platform.support.JsonColumnMapper;

import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/** SKILL 读操作仓储（单表查询使用 MyBatis-Plus Wrapper，跨表依赖使用强类型 XML）。 */
@Repository
@lombok.RequiredArgsConstructor
public class SkillQueryRepository {

    private final PmgSkillMapper pmgSkillMapper;

    private final PmgSkillVersionMapper pmgSkillVersionMapper;

    private final PmgSkillAssetMapper pmgSkillAssetMapper;

    private final PmgSkillMcpRequirementMapper pmgSkillMcpRequirementMapper;

    private final JsonColumnMapper jsonColumnMapper;

    /** 查询全部未删除的 SKILL 聚合视图。 */
    public List<SkillView> findAll() {
        List<SkillRow> rows =
                pmgSkillMapper
                        .selectList(
                                new LambdaQueryWrapper<PmgSkillEntity>()
                                        .ne(PmgSkillEntity::getStatus, RecordStatus.DELETED)
                                        .orderByDesc(PmgSkillEntity::getUpdatedAt))
                        .stream()
                        .map(SkillQueryRepository::mapSkillRow)
                        .toList();
        return loadAggregates(rows);
    }

    /** 按角色编号列表筛选未删除的 SKILL 聚合视图。 */
    public List<SkillView> findAllByRoleNos(List<String> roleNos) {
        if (roleNos == null || roleNos.isEmpty()) {
            return List.of();
        }
        List<SkillRow> rows =
                pmgSkillMapper
                        .selectList(
                                new LambdaQueryWrapper<PmgSkillEntity>()
                                        .ne(PmgSkillEntity::getStatus, RecordStatus.DELETED)
                                        .in(PmgSkillEntity::getRoleNo, roleNos)
                                        .orderByDesc(PmgSkillEntity::getUpdatedAt))
                        .stream()
                        .map(SkillQueryRepository::mapSkillRow)
                        .toList();
        return loadAggregates(rows);
    }

    /** 按 ID 查询未删除的单个 SKILL 聚合视图。 */
    public Optional<SkillView> findById(String skillId) {
        PmgSkillEntity entity =
                pmgSkillMapper.selectOne(
                        new LambdaQueryWrapper<PmgSkillEntity>()
                                .eq(PmgSkillEntity::getId, skillId)
                                .ne(PmgSkillEntity::getStatus, RecordStatus.DELETED));
        if (entity == null) {
            return Optional.empty();
        }
        return loadAggregates(List.of(mapSkillRow(entity))).stream().findFirst();
    }

    private List<SkillView> loadAggregates(List<SkillRow> rows) {
        if (rows.isEmpty()) {
            return List.of();
        }
        List<String> skillIds = rows.stream().map(SkillRow::id).toList();
        Map<String, List<SkillVersionRow>> versionsBySkill = loadVersions(skillIds);
        List<String> versionIds =
                versionsBySkill.values().stream()
                        .flatMap(List::stream)
                        .map(SkillVersionRow::id)
                        .toList();
        Map<String, List<SkillAssetView>> assetsByVersion = loadAssets(versionIds);
        Map<String, List<SkillMcpRequirementView>> requirementsBySkill = loadRequirements(skillIds);
        return rows.stream()
                .map(
                        row ->
                                toView(
                                        row,
                                        versionsBySkill.getOrDefault(row.id(), List.of()),
                                        assetsByVersion,
                                        requirementsBySkill.getOrDefault(row.id(), List.of())))
                .toList();
    }

    private Map<String, List<SkillVersionRow>> loadVersions(List<String> skillIds) {
        Map<String, List<SkillVersionRow>> result = new LinkedHashMap<>();
        pmgSkillVersionMapper
                .selectList(
                        new LambdaQueryWrapper<PmgSkillVersionEntity>()
                                .in(PmgSkillVersionEntity::getSkillId, skillIds)
                                .ne(PmgSkillVersionEntity::getStatus, RecordStatus.DELETED)
                                .orderByAsc(PmgSkillVersionEntity::getSkillId)
                                .orderByAsc(PmgSkillVersionEntity::getVersionNo))
                .forEach(
                        data -> {
                            SkillVersionRow row =
                                    new SkillVersionRow(
                                            data.getId(),
                                            data.getSkillId(),
                                            data.getVersionNo(),
                                            data.getMarkdown(),
                                            data.getChecksum(),
                                            data.getStatus(),
                                            data.getChangeNote(),
                                            data.getCreatedAt());
                            result.computeIfAbsent(row.skillId(), ignored -> new ArrayList<>())
                                    .add(row);
                        });
        return result;
    }

    private Map<String, List<SkillAssetView>> loadAssets(List<String> versionIds) {
        if (versionIds.isEmpty()) {
            return Map.of();
        }
        Map<String, List<SkillAssetView>> result = new LinkedHashMap<>();
        pmgSkillAssetMapper
                .selectList(
                        new LambdaQueryWrapper<PmgSkillAssetEntity>()
                                .select(
                                        PmgSkillAssetEntity::getId,
                                        PmgSkillAssetEntity::getSkillVersionId,
                                        PmgSkillAssetEntity::getResourceType,
                                        PmgSkillAssetEntity::getRelativePath,
                                        PmgSkillAssetEntity::getMediaType,
                                        PmgSkillAssetEntity::getSizeBytes,
                                        PmgSkillAssetEntity::getChecksum)
                                .in(PmgSkillAssetEntity::getSkillVersionId, versionIds)
                                .orderByAsc(PmgSkillAssetEntity::getSkillVersionId)
                                .orderByAsc(PmgSkillAssetEntity::getRelativePath))
                .forEach(
                        data -> {
                            SkillAssetView asset =
                                    new SkillAssetView(
                                            data.getId(),
                                            data.getResourceType(),
                                            data.getRelativePath(),
                                            data.getMediaType(),
                                            data.getSizeBytes(),
                                            data.getChecksum());
                            result.computeIfAbsent(
                                            data.getSkillVersionId(), ignored -> new ArrayList<>())
                                    .add(asset);
                        });
        return result;
    }

    private Map<String, List<SkillMcpRequirementView>> loadRequirements(List<String> skillIds) {
        Map<String, List<SkillMcpRequirementView>> result = new LinkedHashMap<>();
        pmgSkillMcpRequirementMapper
                .loadRequirementsBySkillIds(skillIds)
                .forEach(
                        data -> {
                            SkillMcpRequirementView requirement =
                                    new SkillMcpRequirementView(
                                            data.getId(),
                                            data.getMcpServerId(),
                                            data.getMcpServerName(),
                                            data.getMcpServerDisplayName(),
                                            jsonColumnMapper.stringList(
                                                    data.getRequiredToolsJson()),
                                            data.isRequired());
                            result.computeIfAbsent(data.getSkillId(), ignored -> new ArrayList<>())
                                    .add(requirement);
                        });
        return result;
    }

    private SkillView toView(
            SkillRow row,
            List<SkillVersionRow> versionRows,
            Map<String, List<SkillAssetView>> assetsByVersion,
            List<SkillMcpRequirementView> requirements) {
        List<SkillVersionView> versions =
                versionRows.stream()
                        .map(
                                version ->
                                        new SkillVersionView(
                                                version.id(),
                                                version.skillId(),
                                                version.versionNo(),
                                                version.markdown(),
                                                version.checksum(),
                                                version.status(),
                                                version.changeNote(),
                                                version.createdAt(),
                                                assetsByVersion.getOrDefault(
                                                        version.id(), List.of())))
                        .toList();
        return new SkillView(
                row.id(),
                row.name(),
                row.displayName(),
                row.description(),
                row.skillType(),
                row.status(),
                row.latestVersionId(),
                row.createdAt(),
                row.updatedAt(),
                row.operNo(),
                row.roleNo(),
                versions,
                requirements);
    }

    private static SkillRow mapSkillRow(PmgSkillEntity data) {
        return new SkillRow(
                data.getId(),
                data.getName(),
                data.getDisplayName(),
                data.getDescription(),
                data.getSkillType(),
                data.getStatus(),
                data.getLatestVersionId(),
                data.getCreatedAt(),
                data.getUpdatedAt(),
                data.getOperNo(),
                data.getRoleNo());
    }

    private record SkillRow(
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
            String roleNo) {}

    private record SkillVersionRow(
            String id,
            String skillId,
            int versionNo,
            String markdown,
            String checksum,
            String status,
            String changeNote,
            LocalDateTime createdAt) {}
}
