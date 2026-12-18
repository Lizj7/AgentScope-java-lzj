package com.hzbank.risk.newsagent.repository.platform;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.fasterxml.jackson.databind.JsonNode;
import com.hzbank.risk.newsagent.common.platform.constant.ChatLimits;
import com.hzbank.risk.newsagent.common.platform.constant.ErrorMessages;
import com.hzbank.risk.newsagent.common.platform.constant.MessageRoles;
import com.hzbank.risk.newsagent.common.platform.exception.ApiRequestException;
import com.hzbank.risk.newsagent.entity.platform.JngSkillBuilderAssetEntity;
import com.hzbank.risk.newsagent.entity.platform.JngSkillBuilderMessageEntity;
import com.hzbank.risk.newsagent.entity.platform.JngSkillBuilderSessionEntity;
import com.hzbank.risk.newsagent.mapper.platform.JngSkillBuilderAssetMapper;
import com.hzbank.risk.newsagent.mapper.platform.JngSkillBuilderMessageMapper;
import com.hzbank.risk.newsagent.mapper.platform.JngSkillBuilderSessionMapper;
import com.hzbank.risk.newsagent.mapper.platform.support.JsonColumnMapper;
import com.hzbank.risk.newsagent.service.skillbuilder.SkillBuilderModels.BuilderAsset;
import com.hzbank.risk.newsagent.service.skillbuilder.SkillBuilderModels.BuilderContext;
import com.hzbank.risk.newsagent.service.skillbuilder.SkillBuilderModels.BuilderMessage;
import com.hzbank.risk.newsagent.service.skillbuilder.SkillBuilderModels.BuilderTurn;
import com.hzbank.risk.newsagent.service.skillbuilder.SkillMarkdownSupport;
import com.hzbank.risk.newsagent.service.skillbuilder.SkillResourceSupport;
import com.hzbank.risk.newsagent.storage.SkillObjectStorage;

import com.hzbank.risk.newsagent.util.IdGenerator;
import lombok.extern.slf4j.Slf4j;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Repository;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

/** SKILL 构建器写操作仓储（简单单表读写使用 MyBatis-Plus Wrapper）。 */
@Repository
@Slf4j
@lombok.RequiredArgsConstructor
public class SkillBuilderCommandRepository {

    private final JngSkillBuilderSessionMapper jngSkillBuilderSessionMapper;

    private final JngSkillBuilderMessageMapper jngSkillBuilderMessageMapper;

    private final JngSkillBuilderAssetMapper jngSkillBuilderAssetMapper;

    private final JsonColumnMapper jsonColumnMapper;

    private final SkillObjectStorage objectStorage;

    @Value("${nas.read}")
    String readPath;

    /** 创建新的 SKILL 构建会话并写入首条用户消息。 */
    public String insertSession(String initialMessage) {
        String sessionId = IdGenerator.skillBuilderSessionId();
        String title = initialMessage.replace('\r', ' ').replace('\n', ' ');
        if (title.length() > ChatLimits.MAX_TITLE_LENGTH) {
            title = title.substring(0, ChatLimits.MAX_TITLE_LENGTH);
        }
        JngSkillBuilderSessionEntity entity = new JngSkillBuilderSessionEntity();
        entity.setId(sessionId);
        entity.setTitle(title);
        entity.setStatus("draft");
        entity.setSuggestedName("untitled-skill");
        entity.setSuggestedDisplayName("待完善 SKILL");
        entity.setSuggestedDescription("待通过对话完善适用场景和能力边界。");
        entity.setSuggestedSkillType("capability");
        entity.setDraftMarkdown("");
        entity.setReadiness(0);
        entity.setMissingInformationJson("[]");
        entity.setResourceStructureJson("[]");
        jngSkillBuilderSessionMapper.insert(entity);

        insertMessage(sessionId, 1, MessageRoles.USER, initialMessage, Map.of());
        return sessionId;
    }

    /** 加悲观行锁查询构建会话及完整上下文消息与资产。 */
    public Optional<BuilderContext> lockContext(String sessionId) {
        return jngSkillBuilderSessionMapper.lockContextById(sessionId).stream()
                .findFirst()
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
                .map(this::loadContext);
    }

    /** 获取构建会话的下一条递增消息序号。 */
    public int nextSequence(String sessionId) {
        Integer current = jngSkillBuilderMessageMapper.findMaxSequenceNo(sessionId);
        return (current == null ? 0 : current) + 1;
    }

    /** 写入一条构建对话消息。 */
    public void insertMessage(
            String sessionId,
            int sequence,
            String role,
            String content,
            Map<String, Object> metadata) {
        JngSkillBuilderMessageEntity entity = new JngSkillBuilderMessageEntity();
        entity.setId(IdGenerator.skillBuilderMessageId());
        entity.setSessionId(sessionId);
        entity.setSequenceNo(sequence);
        entity.setRole(role);
        entity.setContent(content);
        entity.setMetadataJson(jsonColumnMapper.toJson(metadata));
        jngSkillBuilderMessageMapper.insert(entity);
    }

    /** 应用本轮构建器生成的草稿结果并追加助手回复消息。 */
    public void applyTurn(String sessionId, BuilderTurn turn) {
        jngSkillBuilderSessionMapper.update(
                null,
                new LambdaUpdateWrapper<JngSkillBuilderSessionEntity>()
                        .set(JngSkillBuilderSessionEntity::getStatus, "draft")
                        .set(JngSkillBuilderSessionEntity::getSuggestedName, turn.suggestedName())
                        .set(
                                JngSkillBuilderSessionEntity::getSuggestedDisplayName,
                                turn.suggestedDisplayName())
                        .set(
                                JngSkillBuilderSessionEntity::getSuggestedDescription,
                                turn.suggestedDescription())
                        .set(
                                JngSkillBuilderSessionEntity::getSuggestedSkillType,
                                turn.suggestedSkillType())
                        .set(JngSkillBuilderSessionEntity::getDraftMarkdown, turn.draftMarkdown())
                        .set(JngSkillBuilderSessionEntity::getReadiness, turn.readiness())
                        .set(
                                JngSkillBuilderSessionEntity::getMissingInformationJson,
                                jsonColumnMapper.toJson(turn.missingInformation()))
                        .set(
                                JngSkillBuilderSessionEntity::getResourceStructureJson,
                                turn.resourceStructure().toString())
                        .set(JngSkillBuilderSessionEntity::getUpdatedAt, LocalDateTime.now())
                        .eq(JngSkillBuilderSessionEntity::getId, sessionId));
        insertMessage(
                sessionId,
                nextSequence(sessionId),
                MessageRoles.ASSISTANT,
                turn.assistantMessage(),
                Map.of("readiness", turn.readiness()));
    }

    /** 手工更新构建会话中的 SKILL 草稿内容。 */
    public void updateDraft(
            String sessionId,
            String name,
            String displayName,
            String description,
            String skillType,
            String markdown) {
        jngSkillBuilderSessionMapper.update(
                null,
                new LambdaUpdateWrapper<JngSkillBuilderSessionEntity>()
                        .set(JngSkillBuilderSessionEntity::getSuggestedName, name)
                        .set(JngSkillBuilderSessionEntity::getSuggestedDisplayName, displayName)
                        .set(JngSkillBuilderSessionEntity::getSuggestedDescription, description)
                        .set(JngSkillBuilderSessionEntity::getSuggestedSkillType, skillType)
                        .set(JngSkillBuilderSessionEntity::getDraftMarkdown, markdown)
                        .set(JngSkillBuilderSessionEntity::getUpdatedAt, LocalDateTime.now())
                        .eq(JngSkillBuilderSessionEntity::getId, sessionId));
    }

    /** 保存文本类型的 SKILL 构建附件资产。 */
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
                content.getBytes(StandardCharsets.UTF_8),
                mediaType);
    }

    /** 将二进制附件原子写入 NAS 并在数据库登记资产元数据。 */
    public String insertBinaryAsset(
            String sessionId,
            String resourceType,
            String relativePath,
            byte[] bytes,
            String mediaType) {
        int sizeBytes = bytes.length;
        if (sizeBytes > SkillResourceSupport.MAX_FILE_BYTES) {
            log.info("单文件大小{}超过最大限制{}", sizeBytes, SkillResourceSupport.MAX_FILE_BYTES);
            throw new ApiRequestException(
                    HttpStatus.PAYLOAD_TOO_LARGE, ErrorMessages.ATTACHMENT_EXCEEDS_THE_20_MB_LIMIT);
        }
        String checksum = SkillMarkdownSupport.sha256(bytes);
        String path = readPath + "/skill-repo/" + sessionId + "/" + relativePath;
        storeToNas(path, bytes);

        String assetId = IdGenerator.skillBuilderAssetId();
        JngSkillBuilderAssetEntity entity = new JngSkillBuilderAssetEntity();
        entity.setId(assetId);
        entity.setSessionId(sessionId);
        entity.setResourceType(resourceType);
        entity.setRelativePath(relativePath);
        entity.setContent("");
        entity.setObjectKey(path);
        entity.setMediaType(mediaType);
        entity.setSizeBytes(sizeBytes);
        entity.setChecksum(checksum);
        jngSkillBuilderAssetMapper.insert(entity);
        return assetId;
    }

    /** 删除指定构建会话下的全部附件资产记录。 */
    public void deleteAllAssets(String sessionId) {
        jngSkillBuilderAssetMapper.delete(
                new LambdaQueryWrapper<JngSkillBuilderAssetEntity>()
                        .eq(JngSkillBuilderAssetEntity::getSessionId, sessionId));
    }

    /** 按资产 ID 与构建会话 ID 删除单条附件资产记录。 */
    public boolean deleteAsset(String sessionId, String assetId) {
        return jngSkillBuilderAssetMapper.delete(
                        new LambdaQueryWrapper<JngSkillBuilderAssetEntity>()
                                .eq(JngSkillBuilderAssetEntity::getId, assetId)
                                .eq(JngSkillBuilderAssetEntity::getSessionId, sessionId))
                == 1;
    }

    /** 查询构建会话下待发布的全部附件资产清单。 */
    public List<SkillCommandRepository.SkillAssetSource> loadAssets(String sessionId) {
        return jngSkillBuilderAssetMapper
                .selectList(
                        new LambdaQueryWrapper<JngSkillBuilderAssetEntity>()
                                .eq(JngSkillBuilderAssetEntity::getSessionId, sessionId)
                                .orderByAsc(JngSkillBuilderAssetEntity::getRelativePath))
                .stream()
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

    /** 标记构建会话为已发布并记录目标 SKILL ID。 */
    public void markPublished(
            String sessionId,
            String skillId,
            String name,
            String displayName,
            String description,
            String skillType,
            String markdown) {
        jngSkillBuilderSessionMapper.update(
                null,
                new LambdaUpdateWrapper<JngSkillBuilderSessionEntity>()
                        .set(JngSkillBuilderSessionEntity::getStatus, "published")
                        .set(JngSkillBuilderSessionEntity::getPublishedSkillId, skillId)
                        .set(JngSkillBuilderSessionEntity::getSuggestedName, name)
                        .set(JngSkillBuilderSessionEntity::getSuggestedDisplayName, displayName)
                        .set(JngSkillBuilderSessionEntity::getSuggestedDescription, description)
                        .set(JngSkillBuilderSessionEntity::getSuggestedSkillType, skillType)
                        .set(JngSkillBuilderSessionEntity::getDraftMarkdown, markdown)
                        .set(JngSkillBuilderSessionEntity::getUpdatedAt, LocalDateTime.now())
                        .eq(JngSkillBuilderSessionEntity::getId, sessionId));
    }

    /** 将资源字节原子化写入 NAS 目标路径（先写临时文件再改名，避免半截文件）。 */
    private void storeToNas(String absolutePath, byte[] bytes) {
        Path target = Path.of(absolutePath);
        try {
            Files.createDirectories(target.getParent());
            Path temp = Files.createTempFile(target.getParent(), ".skill-", ".tmp");
            try {
                Files.write(temp, bytes);
                Files.move(
                        temp,
                        target,
                        StandardCopyOption.REPLACE_EXISTING,
                        StandardCopyOption.ATOMIC_MOVE);
            } catch (IOException exception) {
                Files.deleteIfExists(temp);
                throw exception;
            }
        } catch (IOException exception) {
            throw new IllegalStateException(
                    "Failed to store skill asset on NAS: " + absolutePath, exception);
        }
    }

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

    private BuilderContext loadContext(LockedSession session) {
        List<BuilderMessage> messages =
                jngSkillBuilderMessageMapper
                        .selectList(
                                new LambdaQueryWrapper<JngSkillBuilderMessageEntity>()
                                        .select(
                                                JngSkillBuilderMessageEntity::getRole,
                                                JngSkillBuilderMessageEntity::getContent)
                                        .eq(
                                                JngSkillBuilderMessageEntity::getSessionId,
                                                session.id())
                                        .orderByAsc(JngSkillBuilderMessageEntity::getSequenceNo))
                        .stream()
                        .map(data -> new BuilderMessage(data.getRole(), data.getContent()))
                        .toList();
        List<BuilderAsset> assets =
                jngSkillBuilderAssetMapper
                        .selectList(
                                new LambdaQueryWrapper<JngSkillBuilderAssetEntity>()
                                        .eq(JngSkillBuilderAssetEntity::getSessionId, session.id())
                                        .orderByAsc(JngSkillBuilderAssetEntity::getRelativePath))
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
