package com.hzbank.risk.newsagent.service.platform;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.hzbank.risk.newsagent.common.platform.constant.ErrorMessages;
import com.hzbank.risk.newsagent.common.platform.constant.MessageRoles;
import com.hzbank.risk.newsagent.common.platform.constant.RecordStatus;
import com.hzbank.risk.newsagent.common.platform.constant.ResourceLimits;
import com.hzbank.risk.newsagent.common.platform.constant.ValidationLimits;
import com.hzbank.risk.newsagent.common.platform.exception.ApiRequestException;
import com.hzbank.risk.newsagent.common.platform.exception.ResourceNotFoundException;
import com.hzbank.risk.newsagent.common.platform.exception.SkillBuilderModelException;
import com.hzbank.risk.newsagent.common.platform.exception.WorkflowDefinitionException;
import com.hzbank.risk.newsagent.config.OperBaseInfo;
import com.hzbank.risk.newsagent.dto.platform.SkillBuilderSessionDTO;
import com.hzbank.risk.newsagent.dto.platform.SkillBuilderRequests.SkillBuilderAssetRequest;
import com.hzbank.risk.newsagent.dto.platform.SkillBuilderRequests.SkillBuilderCreateRequest;
import com.hzbank.risk.newsagent.dto.platform.SkillBuilderRequests.SkillBuilderDraftRequest;
import com.hzbank.risk.newsagent.dto.platform.SkillBuilderRequests.SkillBuilderMessageRequest;
import com.hzbank.risk.newsagent.dto.platform.SkillBuilderRequests.SkillBuilderPublishRequest;
import com.hzbank.risk.newsagent.dto.platform.SkillBuilderViews.SkillBuilderAssetView;
import com.hzbank.risk.newsagent.dto.platform.SkillBuilderViews.SkillBuilderSessionView;
import com.hzbank.risk.newsagent.dto.platform.SkillRequests.SkillCreateRequest;
import com.hzbank.risk.newsagent.dto.platform.SkillRequests.SkillVersionCreateRequest;
import com.hzbank.risk.newsagent.dto.platform.SkillViews.SkillView;
import com.hzbank.risk.newsagent.entity.platform.JngSkillBuilderAssetEntity;
import com.hzbank.risk.newsagent.mapper.platform.JngSkillBuilderAssetMapper;
import com.hzbank.risk.newsagent.repository.platform.SkillBuilderCommandRepository;
import com.hzbank.risk.newsagent.repository.platform.SkillBuilderQueryRepository;
import com.hzbank.risk.newsagent.repository.platform.SkillCommandRepository;
import com.hzbank.risk.newsagent.repository.platform.SkillCommandRepository.McpRequirementSource;
import com.hzbank.risk.newsagent.repository.platform.SkillQueryRepository;
import com.hzbank.risk.newsagent.service.skillbuilder.SkillArchiveCodec;
import com.hzbank.risk.newsagent.service.skillbuilder.SkillBuilderGenerator;
import com.hzbank.risk.newsagent.service.skillbuilder.SkillBuilderModels.BuilderContext;
import com.hzbank.risk.newsagent.service.skillbuilder.SkillBuilderModels.BuilderTurn;
import com.hzbank.risk.newsagent.service.skillbuilder.SkillMarkdownSupport;
import com.hzbank.risk.newsagent.service.skillbuilder.SkillResourceSupport;
import com.hzbank.risk.newsagent.workflow.platform.WorkflowManifestValidator;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.extern.slf4j.Slf4j;

import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.nio.charset.StandardCharsets;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;

/**
 * SkillBuilderCommandService 业务服务，负责业务校验与流程协调。
 *
 * <p>承载 Skill Builder（会话式技能构建）的全部写操作：创建/对话/改草稿、资产增删、
 * ZIP 包导入、发布为新 Skill 或追加版本。类级 {@code @Transactional} 保证单请求内多表写入的原子性。
 */
@Service
@Transactional
@Slf4j
@lombok.RequiredArgsConstructor
public class SkillBuilderCommandService {

    private final SkillBuilderCommandRepository commandRepository;

    private final SkillBuilderQueryRepository queryRepository;

    private final SkillCommandRepository skillCommandRepository;

    private final SkillQueryRepository skillQueryRepository;

    private final SkillBuilderGenerator generator;

    private final WorkflowManifestValidator workflowValidator;

    private final ObjectMapper objectMapper;

    private final JngSkillBuilderAssetMapper jngSkillBuilderAssetMapper;

    /** 登录操作员上下文，用于在发布写入时获取当前操作员编号 operNo。 */
    private final OperBaseInfo operBaseInfo;

    /** 创建业务对象并返回处理结果。 */
    public SkillBuilderSessionView createSession(SkillBuilderCreateRequest request) {
        String sessionId = commandRepository.insertSession(request.initialMessage().strip());
        BuilderContext context = lockContext(sessionId);
        applyGeneratedTurn(context);
        return getSession(sessionId);
    }

    /** 处理 sendMessage 对应的业务逻辑。 */
    public SkillBuilderSessionView sendMessage(
            String sessionId, SkillBuilderMessageRequest request) {
        BuilderContext context = lockContext(sessionId);
        requireDraft(context.status());
        commandRepository.insertMessage(
                sessionId,
                commandRepository.nextSequence(sessionId),
                MessageRoles.USER,
                request.content().strip(),
                Map.of());
        applyGeneratedTurn(lockContext(sessionId));
        return getSession(sessionId);
    }

    /** 更新目标记录的业务状态。 */
    public SkillBuilderSessionView updateDraft(String sessionId, SkillBuilderDraftRequest request) {
        requireDraft(lockContext(sessionId).status());
        String markdown =
                canonicalMarkdown(
                        request.suggestedName(),
                        request.suggestedDescription(),
                        request.draftMarkdown());
        validateWorkflow(markdown, request.suggestedSkillType());
        commandRepository.updateDraft(
                sessionId,
                request.suggestedName(),
                request.suggestedDisplayName(),
                request.suggestedDescription(),
                request.suggestedSkillType(),
                markdown);
        return getSession(sessionId);
    }

    /** 处理 addAsset 对应的业务逻辑。 */
    public SkillBuilderAssetView addAsset(String sessionId, SkillBuilderAssetRequest request) {
        requireDraft(lockContext(sessionId).status());
        String relativePath;
        try {
            relativePath =
                    SkillMarkdownSupport.validateResourcePath(
                            request.resourceType(), request.relativePath());
        } catch (IllegalArgumentException exception) {
            throw new ApiRequestException(HttpStatus.UNPROCESSABLE_ENTITY, exception.getMessage());
        }
        byte[] content = request.content().getBytes(StandardCharsets.UTF_8);
        if (content.length > SkillMarkdownSupport.MAX_ASSET_BYTES) {
            throw new ApiRequestException(
                    HttpStatus.PAYLOAD_TOO_LARGE, ErrorMessages.RESOURCE_EXCEEDS_THE_1_MB_LIMIT);
        }
        return addBinaryAsset(
                sessionId, request.resourceType(), relativePath, content, request.mediaType());
    }

    /** 处理 addBinaryAsset 对应的业务逻辑。 */
    public SkillBuilderAssetView addBinaryAsset(
            String sessionId,
            String resourceType,
            String relativePath,
            byte[] bytes,
            String mediaType) {
        requireDraft(lockContext(sessionId).status());
        try {
            relativePath = SkillResourceSupport.resourcePath(resourceType, relativePath);
        } catch (IllegalArgumentException exception) {
            throw new ApiRequestException(HttpStatus.UNPROCESSABLE_ENTITY, exception.getMessage());
        }
        if (bytes.length > SkillResourceSupport.MAX_FILE_BYTES) {
            throw new ApiRequestException(
                    HttpStatus.PAYLOAD_TOO_LARGE, ErrorMessages.ATTACHMENT_EXCEEDS_THE_20_MB_LIMIT);
        }
        var session = getSession(sessionId);
        var existing = session.assets();
        String path = relativePath;
        if (existing.stream()
                .anyMatch(
                        asset ->
                                asset.relativePath().equalsIgnoreCase(path)
                                        || asset.relativePath()
                                                .toLowerCase(java.util.Locale.ROOT)
                                                .startsWith(
                                                        path.toLowerCase(java.util.Locale.ROOT)
                                                                + "/")
                                        || path.toLowerCase(java.util.Locale.ROOT)
                                                .startsWith(
                                                        asset.relativePath()
                                                                        .toLowerCase(
                                                                                java.util.Locale
                                                                                        .ROOT)
                                                                + "/"))) {
            throw new ApiRequestException(
                    HttpStatus.CONFLICT,
                    ErrorMessages.A_RESOURCE_ALREADY_USES_THIS_PATH_OR_A_PARENT_PATH);
        }
        if (existing.size() + 2 > SkillResourceSupport.MAX_ENTRIES
                || existing.stream().mapToLong(asset -> asset.sizeBytes()).sum()
                                + bytes.length
                                + session.draftMarkdown().getBytes(StandardCharsets.UTF_8).length
                        > SkillResourceSupport.MAX_PACKAGE_BYTES) {
            throw new ApiRequestException(
                    HttpStatus.PAYLOAD_TOO_LARGE,
                    ErrorMessages.SKILL_PACKAGE_EXCEEDS_ITS_RESOURCE_LIMIT);
        }
        String type =
                mediaType == null || mediaType.isBlank()
                        ? SkillResourceSupport.mediaType(relativePath)
                        : mediaType;
        if (type.length() > ValidationLimits.MAX_MEDIA_TYPE_LENGTH) {
            throw new ApiRequestException(
                    HttpStatus.UNPROCESSABLE_ENTITY, ErrorMessages.INVALID_MEDIA_TYPE);
        }
        try {
            String id =
                    commandRepository.insertBinaryAsset(
                            sessionId, resourceType, relativePath, bytes, type);
            return getSession(sessionId).assets().stream()
                    .filter(asset -> asset.id().equals(id))
                    .findFirst()
                    .orElseThrow();
        } catch (DataIntegrityViolationException exception) {
            throw conflict(ErrorMessages.A_RESOURCE_ALREADY_USES_THIS_PATH, exception);
        }
    }

    /**
     * 导入 Skill 资源压缩包，创建一个全新的草稿会话。
     *
     * <p>整体在一个事务内完成（类级 {@code @Transactional}），任一步失败则回滚，避免产生“半导入”的脏会话：
     * <ol>
     *   <li>{@link SkillArchiveCodec#read(byte[])} 在内存中解压并做安全/限额/CRC/frontmatter 校验，
     *       解析出 markdown、skill_type 与资源列表；</li>
     *   <li>{@link #validateWorkflow(String, String)} 校验 workflow 编排定义合法；</li>
     *   <li>{@code insertSession} 落库会话记录并写入首条用户消息；</li>
     *   <li>{@code applyTurn} 将解析出的 markdown 与元信息（名称/描述/类型）应用到草稿；</li>
     *   <li>遍历每个资源调用 {@code insertBinaryAsset}，以 SHA-256 内容寻址写入对象存储并落库引用。</li>
     * </ol>
     *
     * @param archive 前端上传的 ZIP 字节数组
     * @return 新建并完成初始化的 Builder 会话视图
     */
    public SkillBuilderSessionDTO importPackage(byte[] archive) {
        // 解码层是安全关卡：非法包/超限在此抛 ApiRequestException（422/413），不会进入后续落库
        var imported = SkillArchiveCodec.read(archive);
        log.info(
                "Decoded skill package, name={}, skillType={}, resourceCount={}",
                imported.name(),
                imported.skillType(),
                imported.resources().size());
        // workflow 校验失败同样抛 422，保证只有合法的 SKILL.md 才能入库
        // 当前强校验workflow
        validateWorkflow(imported.markdown(), imported.skillType());
        String sessionId =
                commandRepository.insertSession("Imported skill package: " + imported.name());
        log.info("Created builder session for imported package, sessionId={}", sessionId);
        commandRepository.applyTurn(
                sessionId,
                new BuilderTurn(
                        "Imported SKILL.md and "
                                + imported.resources().size()
                                + " resources from ZIP.",
                        imported.markdown(),
                        imported.name(),
                        imported.name(),
                        imported.description(),
                        imported.skillType(),
                        ResourceLimits.MAX_PACKAGE_MEGABYTES,
                        List.of(),
                        objectMapper.createArrayNode()));
        int stored = 0;
        for (var resource : imported.resources()) {
            // 按路径前缀归类资源类型（scripts/references/assets），再写对象存储 + 落库
            commandRepository.insertBinaryAsset(
                    sessionId,
                    SkillResourceSupport.resourceType(resource.path()),
                    resource.path(),
                    resource.bytes(),
                    resource.mediaType());
            stored++;
        }
        log.info("Imported package persisted, sessionId={}, storedAssets={}",sessionId,stored);

        SkillBuilderSessionView session = getSession(sessionId);

        SkillBuilderSessionDTO dto = createSkillBuilderSessionDTO(session);
        // 查询资源文件目录
        Map<String, Object> loop = buildAssetDirectoryTree(sessionId);
        dto.setLoop(loop);

        return dto;
    }

    /** 按资源类型分组构建 SKILL 构建会话的附件目录树。 */
    private Map<String, Object> buildAssetDirectoryTree(String sessionId) {
        List<JngSkillBuilderAssetEntity> list =
                jngSkillBuilderAssetMapper.selectList(
                        new LambdaQueryWrapper<JngSkillBuilderAssetEntity>()
                                .eq(JngSkillBuilderAssetEntity::getSessionId, sessionId)
                                .orderByAsc(JngSkillBuilderAssetEntity::getRelativePath));
        Map<String, Object> loop = new LinkedHashMap<>();
        for (JngSkillBuilderAssetEntity entity : list) {
            if ("skill".equals(entity.getResourceType())) {
                // 特殊处理 skill.md
                loop.put(extractFileName(entity.getRelativePath()), entity.getObjectKey());
                continue;
            }
            ((Map<String, Object>)
                            loop.computeIfAbsent(
                                    entity.getResourceType(), k -> new LinkedHashMap<>()))
                    .put(extractFileName(entity.getRelativePath()), entity.getObjectKey());
        }
        return loop;
    }

    /** 从相对路径中提取文件名。 */
    public String extractFileName(String relativePath) {
        return relativePath.substring(relativePath.lastIndexOf('/') + 1);
    }

    public SkillBuilderSessionDTO createSkillBuilderSessionDTO(SkillBuilderSessionView s) {
            SkillBuilderSessionDTO dto = new SkillBuilderSessionDTO();
            dto.setId(s.id());
            dto.setTitle(s.title());
            dto.setStatus(s.status());
            dto.setSuggestedName(s.suggestedName());
            dto.setSuggestedDisplayName(s.suggestedDisplayName());
            dto.setSuggestedDescription(s.suggestedDescription());
            dto.setSuggestedSkillType(s.suggestedSkillType());
            dto.setDraftMarkdown(s.draftMarkdown());
            dto.setReadiness(s.readiness());
            dto.setMissingInformation(s.missingInformation());
            dto.setResourceStructure(s.resourceStructure());
            dto.setPublishedSkillId(s.publishedSkillId());
            dto.setCreatedAt(s.createdAt());
            dto.setUpdatedAt(s.updatedAt());
            dto.setMessages(s.messages());
            dto.setAssets(s.assets());
            return dto;
    }


    /** 按业务约束删除目标资源。 */
    public void deleteAsset(String sessionId, String assetId) {
        requireDraft(lockContext(sessionId).status());
        if (!commandRepository.deleteAsset(sessionId, assetId)) {
            throw new ResourceNotFoundException(ErrorMessages.RESOURCE_NOT_FOUND);
        }
    }

    /** 处理 publish 对应的业务逻辑。 */
    public SkillView publish(String sessionId, SkillBuilderPublishRequest request) {
        BuilderContext context = lockContext(sessionId);
        if (RecordStatus.PUBLISHED.equals(context.status())) {
            throw new ApiRequestException(
                    HttpStatus.CONFLICT, ErrorMessages.BUILDER_SESSION_WAS_ALREADY_PUBLISHED);
        }
        List<String> serverIds = distinctIds(request.mcpServerIds());
        List<McpRequirementSource> requirements = loadRequirements(serverIds);
        String markdown =
                canonicalMarkdown(request.name(), request.description(), request.markdown());
        validateWorkflow(markdown, request.skillType());
        // operNo 取自当前登录操作员上下文；roleNo 由前端传入
        String operNo = operBaseInfo.getOperNo();
        String roleNo = request.roleNo();
        SkillCreateRequest skillRequest =
                new SkillCreateRequest(
                        request.name(),
                        request.displayName(),
                        request.description(),
                        request.skillType(),
                        markdown,
                        true,
                        serverIds,
                        roleNo);
        try {
            String skillId =
                    skillCommandRepository.insertPublishedBuilderSkill(
                            skillRequest,
                            requirements,
                            commandRepository.loadAssets(sessionId),
                            operNo,
                            roleNo);
            commandRepository.markPublished(
                    sessionId,
                    skillId,
                    request.name(),
                    request.displayName(),
                    request.description(),
                    request.skillType(),
                    markdown);
            return skillQueryRepository.findById(skillId).orElseThrow();
        } catch (DataIntegrityViolationException exception) {
            throw conflict(
                    ErrorMessages.SKILL + request.name() + ErrorMessages.ALREADY_EXISTS, exception);
        }
    }

    /** 处理 publishAsVersion 对应的业务逻辑。 */
    public SkillView publishAsVersion(
            String sessionId, String skillId, SkillBuilderPublishRequest request) {
        requireDraft(lockContext(sessionId).status());
        var skill =
                skillCommandRepository
                        .lockSkill(skillId)
                        .orElseThrow(
                                () -> new ResourceNotFoundException(ErrorMessages.SKILL_NOT_FOUND));
        if (!skill.name().equals(request.name())
                || !skill.skillType().equals(request.skillType())) {
            throw new ApiRequestException(
                    HttpStatus.UNPROCESSABLE_ENTITY,
                    ErrorMessages.PACKAGE_NAME_AND_TYPE_MUST_MATCH_THE_EXISTING_SKILL);
        }
        String markdown =
                canonicalMarkdown(request.name(), request.description(), request.markdown());
        validateWorkflow(markdown, skill.skillType());
        List<String> serverIds = distinctIds(request.mcpServerIds());
        skillCommandRepository.insertPackageVersion(
                skill,
                new SkillVersionCreateRequest(markdown, "Published skill package", true, serverIds),
                loadRequirements(serverIds),
                commandRepository.loadAssets(sessionId));
        commandRepository.markPublished(
                sessionId,
                skillId,
                request.name(),
                request.displayName(),
                request.description(),
                request.skillType(),
                markdown);
        return skillQueryRepository.findById(skillId).orElseThrow();
    }

    /** 处理 importVersion 对应的业务逻辑。 */
    public SkillView importVersion(String skillId, byte[] archive) {
        var skill =
                skillQueryRepository
                        .findById(skillId)
                        .orElseThrow(
                                () -> new ResourceNotFoundException(ErrorMessages.SKILL_NOT_FOUND));
        var builder = importPackage(archive);
        return publishAsVersion(
                builder.getId(),
                skillId,
                new SkillBuilderPublishRequest(
                        builder.getSuggestedName(),
                        skill.displayName(),
                        builder.getSuggestedDescription(),
                        builder.getSuggestedSkillType(),
                        builder.getDraftMarkdown(),
                        skill.mcpRequirements().stream().map(item -> item.mcpServerId()).toList(),
                        // importVersion 仅追加版本，不变更主表 oper_no/role_no，故此处不传 roleNo
                        null));
    }

    /** 处理 canonicalMarkdown 对应的业务逻辑。 */
    private String canonicalMarkdown(String name, String description, String markdown) {
        try {
            return SkillMarkdownSupport.canonicalMarkdown(
                    name, description, markdown, objectMapper);
        } catch (IllegalArgumentException exception) {
            throw new ApiRequestException(HttpStatus.UNPROCESSABLE_ENTITY, exception.getMessage());
        }
    }

    /** 处理 applyGeneratedTurn 对应的业务逻辑。 */
    private void applyGeneratedTurn(BuilderContext context) {
        try {
            BuilderTurn turn = generator.generate(context);
            commandRepository.applyTurn(context.sessionId(), turn);
        } catch (SkillBuilderModelException exception) {
            HttpStatus status =
                    exception.isConfigurationMissing()
                            ? HttpStatus.SERVICE_UNAVAILABLE
                            : HttpStatus.BAD_GATEWAY;
            String detail =
                    exception.isConfigurationMissing()
                            ? ErrorMessages.LLM_API_KEY_OR_LEGACY_DEEPSEEK_API_KEY_IS_NOT_CONFIGURED
                            : ErrorMessages.SKILL_CREATOR_MODEL_CALL_FAILED;
            ApiRequestException apiException = new ApiRequestException(status, detail);
            apiException.initCause(exception);
            throw apiException;
        }
    }

    /** 锁定目标记录，保证后续变更的一致性。 */
    private BuilderContext lockContext(String sessionId) {
        return commandRepository
                .lockContext(sessionId)
                .orElseThrow(
                        () -> new ResourceNotFoundException("SKILL builder session not found"));
    }

    /** 读取当前对象的配置或业务属性。 */
    private SkillBuilderSessionView getSession(String sessionId) {
        return queryRepository
                .findById(sessionId)
                .orElseThrow(
                        () -> new ResourceNotFoundException("SKILL builder session not found"));
    }

    /** 检查业务前置条件，不满足时抛出统一异常。 */
    private void requireDraft(String status) {
        if (RecordStatus.PUBLISHED.equals(status)) {
            throw new ApiRequestException(
                    HttpStatus.CONFLICT, ErrorMessages.PUBLISHED_BUILDER_SESSION_IS_READ_ONLY);
        }
    }

    /** 校验输入内容与业务约束。 */
    private void validateWorkflow(String markdown, String skillType) {
        try {
            workflowValidator.validateForPublication(markdown, skillType, true);
        } catch (WorkflowDefinitionException exception) {
            throw new ApiRequestException(
                    HttpStatus.UNPROCESSABLE_ENTITY,
                    Map.of("code", "invalid_workflow", "errors", exception.getErrors()));
        }
    }

    /** 处理 distinctIds 对应的业务逻辑。 */
    private List<String> distinctIds(List<String> values) {
        if (values.stream().anyMatch(value -> value == null || value.isBlank())) {
            throw new ApiRequestException(
                    HttpStatus.UNPROCESSABLE_ENTITY,
                    ErrorMessages.MCP_SERVER_IDS_CANNOT_CONTAIN_EMPTY_VALUES);
        }
        if (new LinkedHashSet<>(values).size() != values.size()) {
            throw new ApiRequestException(
                    HttpStatus.UNPROCESSABLE_ENTITY,
                    ErrorMessages.MCP_SERVER_IDS_CANNOT_CONTAIN_DUPLICATE_VALUES);
        }
        return List.copyOf(values);
    }

    /** 加载持久化数据并整理为业务对象。 */
    private List<McpRequirementSource> loadRequirements(List<String> serverIds) {
        List<McpRequirementSource> loaded = skillCommandRepository.findMcpServers(serverIds);
        Map<String, McpRequirementSource> byId =
                loaded.stream()
                        .collect(Collectors.toMap(McpRequirementSource::id, Function.identity()));
        List<String> missing = serverIds.stream().filter(id -> !byId.containsKey(id)).toList();
        if (!missing.isEmpty()) {
            throw new ApiRequestException(
                    HttpStatus.UNPROCESSABLE_ENTITY, Map.of("missing_mcp_server_ids", missing));
        }
        // Keep the caller's order even when the database returns a different order.
        return serverIds.stream().map(byId::get).toList();
    }

    /** 处理 conflict 对应的业务逻辑。 */
    private ApiRequestException conflict(String detail, RuntimeException cause) {
        ApiRequestException exception = new ApiRequestException(HttpStatus.CONFLICT, detail);
        exception.initCause(cause);
        return exception;
    }
}
