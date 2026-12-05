package com.hzbank.risk.newsagent.repository.platform;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.hzbank.risk.newsagent.dto.platform.SkillBuilderViews.SkillBuilderAssetView;
import com.hzbank.risk.newsagent.dto.platform.SkillBuilderViews.SkillBuilderMessageView;
import com.hzbank.risk.newsagent.dto.platform.SkillBuilderViews.SkillBuilderSessionView;
import com.hzbank.risk.newsagent.entity.platform.JngSkillBuilderAssetEntity;
import com.hzbank.risk.newsagent.entity.platform.JngSkillBuilderMessageEntity;
import com.hzbank.risk.newsagent.entity.platform.JngSkillBuilderSessionEntity;
import com.hzbank.risk.newsagent.mapper.platform.JngSkillBuilderAssetMapper;
import com.hzbank.risk.newsagent.mapper.platform.JngSkillBuilderMessageMapper;
import com.hzbank.risk.newsagent.mapper.platform.JngSkillBuilderSessionMapper;
import com.hzbank.risk.newsagent.mapper.platform.support.JsonColumnMapper;

import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/** SKILL 构建器读操作仓储（全部单表查询使用 MyBatis-Plus Wrapper）。 */
@Repository
@lombok.RequiredArgsConstructor
public class SkillBuilderQueryRepository {

    private final JngSkillBuilderSessionMapper jngSkillBuilderSessionMapper;

    private final JngSkillBuilderMessageMapper jngSkillBuilderMessageMapper;

    private final JngSkillBuilderAssetMapper jngSkillBuilderAssetMapper;

    private final JsonColumnMapper jsonColumnMapper;

    /** 查询最近更新的 100 条 SKILL 构建会话聚合视图。 */
    public List<SkillBuilderSessionView> findRecent() {
        List<BuilderRow> rows =
                jngSkillBuilderSessionMapper
                        .selectList(
                                new LambdaQueryWrapper<JngSkillBuilderSessionEntity>()
                                        .orderByDesc(JngSkillBuilderSessionEntity::getUpdatedAt)
                                        .last("LIMIT 100"))
                        .stream()
                        .map(this::mapBuilderRow)
                        .toList();
        return loadAggregates(rows);
    }

    /** 按构建会话 ID 查询聚合视图。 */
    public Optional<SkillBuilderSessionView> findById(String sessionId) {
        JngSkillBuilderSessionEntity entity = jngSkillBuilderSessionMapper.selectById(sessionId);
        if (entity == null) {
            return Optional.empty();
        }
        return loadAggregates(List.of(mapBuilderRow(entity))).stream().findFirst();
    }

    private List<SkillBuilderSessionView> loadAggregates(List<BuilderRow> rows) {
        if (rows.isEmpty()) {
            return List.of();
        }
        List<String> sessionIds = rows.stream().map(BuilderRow::id).toList();
        Map<String, List<SkillBuilderMessageView>> messages = loadMessages(sessionIds);
        Map<String, List<SkillBuilderAssetView>> assets = loadAssets(sessionIds);
        return rows.stream()
                .map(
                        row ->
                                new SkillBuilderSessionView(
                                        row.id(),
                                        row.title(),
                                        row.status(),
                                        row.suggestedName(),
                                        row.suggestedDisplayName(),
                                        row.suggestedDescription(),
                                        row.suggestedSkillType(),
                                        row.draftMarkdown(),
                                        row.readiness(),
                                        jsonColumnMapper.stringList(row.missingInformationJson()),
                                        jsonColumnMapper.arrayNode(row.resourceStructureJson()),
                                        row.publishedSkillId(),
                                        row.createdAt(),
                                        row.updatedAt(),
                                        messages.getOrDefault(row.id(), List.of()),
                                        assets.getOrDefault(row.id(), List.of())))
                .toList();
    }

    private Map<String, List<SkillBuilderMessageView>> loadMessages(List<String> sessionIds) {
        Map<String, List<SkillBuilderMessageView>> result = new LinkedHashMap<>();
        jngSkillBuilderMessageMapper
                .selectList(
                        new LambdaQueryWrapper<JngSkillBuilderMessageEntity>()
                                .in(JngSkillBuilderMessageEntity::getSessionId, sessionIds)
                                .orderByAsc(JngSkillBuilderMessageEntity::getSessionId)
                                .orderByAsc(JngSkillBuilderMessageEntity::getSequenceNo))
                .forEach(
                        data -> {
                            SkillBuilderMessageView message =
                                    new SkillBuilderMessageView(
                                            data.getId(),
                                            data.getSequenceNo(),
                                            data.getRole(),
                                            data.getContent(),
                                            jsonColumnMapper.objectNode(data.getMetadataJson()),
                                            data.getCreatedAt());
                            result.computeIfAbsent(data.getSessionId(), key -> new ArrayList<>())
                                    .add(message);
                        });
        return result;
    }

    private Map<String, List<SkillBuilderAssetView>> loadAssets(List<String> sessionIds) {
        Map<String, List<SkillBuilderAssetView>> result = new LinkedHashMap<>();
        jngSkillBuilderAssetMapper
                .selectList(
                        new LambdaQueryWrapper<JngSkillBuilderAssetEntity>()
                                .select(
                                        JngSkillBuilderAssetEntity::getId,
                                        JngSkillBuilderAssetEntity::getSessionId,
                                        JngSkillBuilderAssetEntity::getResourceType,
                                        JngSkillBuilderAssetEntity::getRelativePath,
                                        JngSkillBuilderAssetEntity::getMediaType,
                                        JngSkillBuilderAssetEntity::getSizeBytes,
                                        JngSkillBuilderAssetEntity::getChecksum,
                                        JngSkillBuilderAssetEntity::getCreatedAt)
                                .in(JngSkillBuilderAssetEntity::getSessionId, sessionIds)
                                .orderByAsc(JngSkillBuilderAssetEntity::getSessionId)
                                .orderByAsc(JngSkillBuilderAssetEntity::getRelativePath))
                .forEach(
                        data -> {
                            SkillBuilderAssetView asset =
                                    new SkillBuilderAssetView(
                                            data.getId(),
                                            data.getResourceType(),
                                            data.getRelativePath(),
                                            data.getMediaType(),
                                            data.getSizeBytes(),
                                            data.getChecksum(),
                                            data.getCreatedAt());
                            result.computeIfAbsent(data.getSessionId(), key -> new ArrayList<>())
                                    .add(asset);
                        });
        return result;
    }

    private BuilderRow mapBuilderRow(JngSkillBuilderSessionEntity data) {
        return new BuilderRow(
                data.getId(),
                data.getTitle(),
                data.getStatus(),
                data.getSuggestedName(),
                data.getSuggestedDisplayName(),
                data.getSuggestedDescription(),
                data.getSuggestedSkillType(),
                data.getDraftMarkdown(),
                data.getReadiness() == null ? 0 : data.getReadiness(),
                data.getMissingInformationJson(),
                data.getResourceStructureJson(),
                data.getPublishedSkillId(),
                data.getCreatedAt(),
                data.getUpdatedAt());
    }

    private record BuilderRow(
            String id,
            String title,
            String status,
            String suggestedName,
            String suggestedDisplayName,
            String suggestedDescription,
            String suggestedSkillType,
            String draftMarkdown,
            int readiness,
            String missingInformationJson,
            String resourceStructureJson,
            String publishedSkillId,
            LocalDateTime createdAt,
            LocalDateTime updatedAt) {}
}
