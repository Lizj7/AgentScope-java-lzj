package com.agentscope.platform.persistence.repository;

import com.agentscope.platform.dto.SkillViews.SkillAssetView;
import com.agentscope.platform.dto.SkillViews.SkillMcpRequirementView;
import com.agentscope.platform.dto.SkillViews.SkillVersionView;
import com.agentscope.platform.dto.SkillViews.SkillView;
import com.agentscope.platform.persistence.entity.PmgSkillEntity;
import com.agentscope.platform.persistence.mapper.PmgSkillAssetMapper;
import com.agentscope.platform.persistence.mapper.PmgSkillMapper;
import com.agentscope.platform.persistence.mapper.PmgSkillMcpRequirementMapper;
import com.agentscope.platform.persistence.mapper.PmgSkillVersionMapper;
import com.agentscope.platform.persistence.support.JsonColumnMapper;
import com.agentscope.platform.persistence.support.QueryParameters;

import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/** SkillQueryRepository 持久层聚合适配器，协调 Mapper 结果与业务对象转换。 */
@Repository
@lombok.RequiredArgsConstructor
public class SkillQueryRepository {

    private final PmgSkillMapper pmgSkillMapper;

    private final PmgSkillVersionMapper pmgSkillVersionMapper;

    private final PmgSkillAssetMapper pmgSkillAssetMapper;

    private final PmgSkillMcpRequirementMapper pmgSkillMcpRequirementMapper;

    private final JsonColumnMapper jsonColumnMapper;

    /** 查询并返回匹配的业务数据。 */
    public List<SkillView> findAll() {
        List<SkillRow> rows =
                pmgSkillMapper.findAll(Map.of()).stream()
                        .map(SkillQueryRepository::mapSkillRow)
                        .toList();
        return loadAggregates(rows);
    }

    /** 查询并返回匹配的业务数据。 */
    public Optional<SkillView> findById(String skillId) {
        List<SkillRow> rows =
                pmgSkillMapper.findById(Map.of("id", skillId)).stream()
                        .map(SkillQueryRepository::mapSkillRow)
                        .toList();
        return loadAggregates(rows).stream().findFirst();
    }

    /** 加载持久化数据并整理为业务对象。 */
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

    /** 加载持久化数据并整理为业务对象。 */
    private Map<String, List<SkillVersionRow>> loadVersions(List<String> skillIds) {

        Map<String, List<SkillVersionRow>> result = new LinkedHashMap<>();
        pmgSkillVersionMapper
                .loadVersions(new QueryParameters("skillIds", skillIds))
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

    /** 加载持久化数据并整理为业务对象。 */
    private Map<String, List<SkillAssetView>> loadAssets(List<String> versionIds) {
        if (versionIds.isEmpty()) {
            return Map.of();
        }

        Map<String, List<SkillAssetView>> result = new LinkedHashMap<>();
        pmgSkillAssetMapper
                .loadAssets(new QueryParameters("versionIds", versionIds))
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

    /** 加载持久化数据并整理为业务对象。 */
    private Map<String, List<SkillMcpRequirementView>> loadRequirements(List<String> skillIds) {

        Map<String, List<SkillMcpRequirementView>> result = new LinkedHashMap<>();
        pmgSkillMcpRequirementMapper
                .loadRequirements(new QueryParameters("skillIds", skillIds))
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
                                            data.getRequired());
                            result.computeIfAbsent(data.getSkillId(), ignored -> new ArrayList<>())
                                    .add(requirement);
                        });
        return result;
    }

    /** 转换为目标业务数据格式。 */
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
                versions,
                requirements);
    }

    /** 将类型化持久对象转换为业务视图。 */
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
                data.getUpdatedAt());
    }

    /** SkillRow 类型，封装当前模块的数据与行为。 */
    private record SkillRow(
            String id,
            String name,
            String displayName,
            String description,
            String skillType,
            String status,
            String latestVersionId,
            LocalDateTime createdAt,
            LocalDateTime updatedAt) {}

    /** SkillVersionRow 类型，封装当前模块的数据与行为。 */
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
