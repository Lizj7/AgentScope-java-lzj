package com.agentscope.platform.persistence.repository;

import com.agentscope.platform.common.constant.ChatLimits;
import com.agentscope.platform.common.constant.MessageRoles;
import com.agentscope.platform.persistence.entity.JngSkillBuilderAssetEntity;
import com.agentscope.platform.persistence.mapper.JngSkillBuilderAssetMapper;
import com.agentscope.platform.persistence.mapper.JngSkillBuilderMessageMapper;
import com.agentscope.platform.persistence.mapper.JngSkillBuilderSessionMapper;
import com.agentscope.platform.persistence.support.JsonColumnMapper;
import com.agentscope.platform.persistence.support.QueryParameters;
import com.agentscope.platform.skillbuilder.SkillBuilderModels.BuilderAsset;
import com.agentscope.platform.skillbuilder.SkillBuilderModels.BuilderContext;
import com.agentscope.platform.skillbuilder.SkillBuilderModels.BuilderMessage;
import com.agentscope.platform.skillbuilder.SkillBuilderModels.BuilderTurn;
import com.agentscope.platform.skillbuilder.SkillMarkdownSupport;
import com.agentscope.platform.skillbuilder.SkillResourceSupport;
import com.agentscope.platform.storage.SkillObjectStorage;
import com.fasterxml.jackson.databind.JsonNode;

import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

/** SkillBuilderCommandRepository 持久层聚合适配器，协调 Mapper 结果与业务对象转换。 */
@Repository
@lombok.RequiredArgsConstructor
public class SkillBuilderCommandRepository {

    private final JngSkillBuilderSessionMapper jngSkillBuilderSessionMapper;

    private final JngSkillBuilderMessageMapper jngSkillBuilderMessageMapper;

    private final JngSkillBuilderAssetMapper jngSkillBuilderAssetMapper;

    private final JsonColumnMapper jsonColumnMapper;

    private final SkillObjectStorage objectStorage;

    /** 写入业务记录并保留历史数据。 */
    public String insertSession(String initialMessage) {
        String sessionId = UUID.randomUUID().toString();
        String title = initialMessage.replace('\r', ' ').replace('\n', ' ');
        if (title.length() > ChatLimits.MAX_TITLE_LENGTH) {
            title = title.substring(0, ChatLimits.MAX_TITLE_LENGTH);
        }
        jngSkillBuilderSessionMapper.insertSession(
                new QueryParameters()
                        .addValue("id", sessionId)
                        .addValue("title", title)
                        .addValue("emptyArray", "[]"));
        insertMessage(sessionId, 1, MessageRoles.USER, initialMessage, Map.of());
        return sessionId;
    }

    /** 锁定目标记录，保证后续变更的一致性。 */
    public Optional<BuilderContext> lockContext(String sessionId) {

        return jngSkillBuilderSessionMapper.lockContext(Map.of("id", sessionId)).stream()
                .map(
                        data ->
                                new LockedSession(
                                        data.getId(),
                                        data.getStatus(),
                                        data.getSuggestedName(),
                                        data.getSuggestedDisplayName(),
                                        data.getSuggestedDescription(),
                                        data.getSuggestedSkillType(),
                                        data.getDraftMarkdown(),
                                        data.getReadiness(),
                                        jsonColumnMapper.stringList(
                                                data.getMissingInformationJson()),
                                        jsonColumnMapper.arrayNode(
                                                data.getResourceStructureJson())))
                .toList()
                .stream()
                .findFirst()
                .map(this::loadContext);
    }

    /** 处理 nextSequence 对应的业务逻辑。 */
    public int nextSequence(String sessionId) {
        Integer current = jngSkillBuilderMessageMapper.nextSequence(Map.of("sessionId", sessionId));
        return (current == null ? 0 : current) + 1;
    }

    /** 写入业务记录并保留历史数据。 */
    public void insertMessage(
            String sessionId,
            int sequence,
            String role,
            String content,
            Map<String, Object> metadata) {
        jngSkillBuilderMessageMapper.insertMessage(
                new QueryParameters()
                        .addValue("id", UUID.randomUUID().toString())
                        .addValue("sessionId", sessionId)
                        .addValue("sequenceNo", sequence)
                        .addValue("role", role)
                        .addValue("content", content)
                        .addValue("metadata", jsonColumnMapper.toJson(metadata)));
    }

    /** 处理 applyTurn 对应的业务逻辑。 */
    public void applyTurn(String sessionId, BuilderTurn turn) {
        jngSkillBuilderSessionMapper.applyTurn(
                new QueryParameters()
                        .addValue("id", sessionId)
                        .addValue("suggestedName", turn.suggestedName())
                        .addValue("displayName", turn.suggestedDisplayName())
                        .addValue("description", turn.suggestedDescription())
                        .addValue("skillType", turn.suggestedSkillType())
                        .addValue("markdown", turn.draftMarkdown())
                        .addValue("readiness", turn.readiness())
                        .addValue(
                                "missingInformation",
                                jsonColumnMapper.toJson(turn.missingInformation()))
                        .addValue("resourceStructure", turn.resourceStructure().toString()));
        insertMessage(
                sessionId,
                nextSequence(sessionId),
                MessageRoles.ASSISTANT,
                turn.assistantMessage(),
                Map.of("readiness", turn.readiness()));
    }

    /** 更新目标记录的业务状态。 */
    public void updateDraft(
            String sessionId,
            String name,
            String displayName,
            String description,
            String skillType,
            String markdown) {
        jngSkillBuilderSessionMapper.updateDraft(
                new QueryParameters()
                        .addValue("id", sessionId)
                        .addValue("name", name)
                        .addValue("displayName", displayName)
                        .addValue("description", description)
                        .addValue("skillType", skillType)
                        .addValue("markdown", markdown));
    }

    /** 写入业务记录并保留历史数据。 */
    public String insertAsset(
            String sessionId,
            String resourceType,
            String relativePath,
            String content,
            String mediaType,
            int sizeBytes,
            String checksum) {
        return insertBinaryAsset(
                sessionId,
                resourceType,
                relativePath,
                content.getBytes(java.nio.charset.StandardCharsets.UTF_8),
                mediaType);
    }

    /** 写入业务记录并保留历史数据。 */
    public String insertBinaryAsset(
            String sessionId,
            String resourceType,
            String relativePath,
            byte[] bytes,
            String mediaType) {
        int sizeBytes = bytes.length;
        String checksum = SkillMarkdownSupport.sha256(bytes);
        String objectKey = objectStorage.storeBytes(bytes, mediaType);
        String assetId = UUID.randomUUID().toString();
        jngSkillBuilderAssetMapper.insertBinaryAsset(
                new QueryParameters()
                        .addValue("id", assetId)
                        .addValue("sessionId", sessionId)
                        .addValue("resourceType", resourceType)
                        .addValue("relativePath", relativePath)
                        .addValue("content", "")
                        .addValue("objectKey", objectKey)
                        .addValue("mediaType", mediaType)
                        .addValue("sizeBytes", sizeBytes)
                        .addValue("checksum", checksum));
        return assetId;
    }

    /** 按业务约束删除目标资源。 */
    public void deleteAllAssets(String sessionId) {
        jngSkillBuilderAssetMapper.deleteAllAssets(Map.of("id", sessionId));
    }

    /** 按业务约束删除目标资源。 */
    public boolean deleteAsset(String sessionId, String assetId) {
        return jngSkillBuilderAssetMapper.deleteAsset(Map.of("id", assetId, "sessionId", sessionId))
                == 1;
    }

    /** 加载持久化数据并整理为业务对象。 */
    public List<SkillCommandRepository.SkillAssetSource> loadAssets(String sessionId) {
        return jngSkillBuilderAssetMapper.loadPublishAssets(Map.of("sessionId", sessionId)).stream()
                .map(
                        data ->
                                new SkillCommandRepository.SkillAssetSource(
                                        data.getResourceType(),
                                        data.getRelativePath(),
                                        data.getContent(),
                                        data.getMediaType(),
                                        data.getSizeBytes(),
                                        data.getChecksum(),
                                        data.getObjectKey()))
                .toList();
    }

    /** 处理 markPublished 对应的业务逻辑。 */
    public void markPublished(
            String sessionId,
            String skillId,
            String name,
            String displayName,
            String description,
            String skillType,
            String markdown) {
        jngSkillBuilderSessionMapper.markPublished(
                new QueryParameters()
                        .addValue("id", sessionId)
                        .addValue("skillId", skillId)
                        .addValue("name", name)
                        .addValue("displayName", displayName)
                        .addValue("description", description)
                        .addValue("skillType", skillType)
                        .addValue("markdown", markdown));
    }

    /** 处理 assetPreview 对应的业务逻辑。 */
    private String assetPreview(JngSkillBuilderAssetEntity row) {
        String path = row.getRelativePath();
        String type = row.getMediaType();
        int size = row.getSizeBytes();
        if (!SkillResourceSupport.isText(path, type)
                || size > SkillMarkdownSupport.MAX_ASSET_BYTES) {
            return SkillResourceSupport.binaryNotice(path, type, size);
        }
        return SkillResourceSupport.preview(
                path,
                type,
                objectStorage.readBytes(row.getContent(), row.getObjectKey(), row.getChecksum()));
    }

    /** 加载持久化数据并整理为业务对象。 */
    private BuilderContext loadContext(LockedSession session) {
        List<BuilderMessage> messages =
                jngSkillBuilderMessageMapper
                        .loadContextMessages(Map.of("sessionId", session.id()))
                        .stream()
                        .map(data -> new BuilderMessage(data.getRole(), data.getContent()))
                        .toList();
        List<BuilderAsset> assets =
                jngSkillBuilderAssetMapper
                        .loadContextAssets(Map.of("sessionId", session.id()))
                        .stream()
                        .map(
                                data ->
                                        new BuilderAsset(
                                                data.getResourceType(),
                                                data.getRelativePath(),
                                                assetPreview(data),
                                                data.getSizeBytes()))
                        .toList();
        return new BuilderContext(
                session.id(),
                session.status(),
                session.suggestedName(),
                session.displayName(),
                session.description(),
                session.skillType(),
                session.markdown(),
                session.readiness(),
                session.missingInformation(),
                session.resourceStructure(),
                List.copyOf(messages),
                List.copyOf(assets));
    }

    /** LockedSession 类型，封装当前模块的数据与行为。 */
    private record LockedSession(
            String id,
            String status,
            String suggestedName,
            String displayName,
            String description,
            String skillType,
            String markdown,
            int readiness,
            List<String> missingInformation,
            JsonNode resourceStructure) {}
}
