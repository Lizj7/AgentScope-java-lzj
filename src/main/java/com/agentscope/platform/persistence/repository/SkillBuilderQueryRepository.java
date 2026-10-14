package com.agentscope.platform.persistence.repository;

import com.agentscope.platform.dto.SkillBuilderViews.SkillBuilderAssetView;
import com.agentscope.platform.dto.SkillBuilderViews.SkillBuilderMessageView;
import com.agentscope.platform.dto.SkillBuilderViews.SkillBuilderSessionView;
import com.agentscope.platform.persistence.entity.JngSkillBuilderSessionEntity;
import com.agentscope.platform.persistence.mapper.JngSkillBuilderAssetMapper;
import com.agentscope.platform.persistence.mapper.JngSkillBuilderMessageMapper;
import com.agentscope.platform.persistence.mapper.JngSkillBuilderSessionMapper;
import com.agentscope.platform.persistence.support.JsonColumnMapper;
import com.agentscope.platform.persistence.support.QueryParameters;

import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/** SkillBuilderQueryRepository 持久层聚合适配器，协调 Mapper 结果与业务对象转换。 */
@Repository
@lombok.RequiredArgsConstructor
public class SkillBuilderQueryRepository {

    private final JngSkillBuilderSessionMapper jngSkillBuilderSessionMapper;

    private final JngSkillBuilderMessageMapper jngSkillBuilderMessageMapper;

    private final JngSkillBuilderAssetMapper jngSkillBuilderAssetMapper;

    private final JsonColumnMapper jsonColumnMapper;

    /** 查询并返回匹配的业务数据。 */
    public List<SkillBuilderSessionView> findRecent() {
        List<BuilderRow> rows =
                jngSkillBuilderSessionMapper.findRecent(Map.of()).stream()
                        .map(this::mapBuilderRow)
                        .toList();
        return loadAggregates(rows);
    }

    /** 查询并返回匹配的业务数据。 */
    public Optional<SkillBuilderSessionView> findById(String sessionId) {
        List<BuilderRow> rows =
                jngSkillBuilderSessionMapper.findById(Map.of("id", sessionId)).stream()
                        .map(this::mapBuilderRow)
                        .toList();
        return loadAggregates(rows).stream().findFirst();
    }

    /** 加载持久化数据并整理为业务对象。 */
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

    /** 加载持久化数据并整理为业务对象。 */
    private Map<String, List<SkillBuilderMessageView>> loadMessages(List<String> sessionIds) {

        Map<String, List<SkillBuilderMessageView>> result = new LinkedHashMap<>();
        jngSkillBuilderMessageMapper
                .loadMessages(parameters(sessionIds))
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
                            add(result, data.getSessionId(), message);
                        });
        return result;
    }

    /** 加载持久化数据并整理为业务对象。 */
    private Map<String, List<SkillBuilderAssetView>> loadAssets(List<String> sessionIds) {

        Map<String, List<SkillBuilderAssetView>> result = new LinkedHashMap<>();
        jngSkillBuilderAssetMapper
                .loadAssets(parameters(sessionIds))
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
                            add(result, data.getSessionId(), asset);
                        });
        return result;
    }

    /** 将类型化持久对象转换为业务视图。 */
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
                data.getReadiness(),
                data.getMissingInformationJson(),
                data.getResourceStructureJson(),
                data.getPublishedSkillId(),
                data.getCreatedAt(),
                data.getUpdatedAt());
    }

    /** 处理 parameters 对应的业务逻辑。 */
    private QueryParameters parameters(List<String> sessionIds) {
        return new QueryParameters("sessionIds", sessionIds);
    }

    /** 处理 add 对应的业务逻辑。 */
    private static <T> void add(Map<String, List<T>> values, String key, T value) {
        values.computeIfAbsent(key, ignored -> new ArrayList<>()).add(value);
    }

    /** BuilderRow 类型，封装当前模块的数据与行为。 */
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
            Object missingInformationJson,
            Object resourceStructureJson,
            String publishedSkillId,
            LocalDateTime createdAt,
            LocalDateTime updatedAt) {}
}
