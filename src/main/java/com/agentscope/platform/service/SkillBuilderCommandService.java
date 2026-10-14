package com.agentscope.platform.service;

import com.agentscope.platform.common.constant.ErrorMessages;
import com.agentscope.platform.common.constant.MessageRoles;
import com.agentscope.platform.common.constant.RecordStatus;
import com.agentscope.platform.common.constant.ResourceLimits;
import com.agentscope.platform.common.constant.ValidationLimits;
import com.agentscope.platform.common.exception.ApiRequestException;
import com.agentscope.platform.common.exception.ResourceNotFoundException;
import com.agentscope.platform.common.exception.SkillBuilderModelException;
import com.agentscope.platform.common.exception.WorkflowDefinitionException;
import com.agentscope.platform.dto.SkillBuilderRequests.SkillBuilderAssetRequest;
import com.agentscope.platform.dto.SkillBuilderRequests.SkillBuilderCreateRequest;
import com.agentscope.platform.dto.SkillBuilderRequests.SkillBuilderDraftRequest;
import com.agentscope.platform.dto.SkillBuilderRequests.SkillBuilderMessageRequest;
import com.agentscope.platform.dto.SkillBuilderRequests.SkillBuilderPublishRequest;
import com.agentscope.platform.dto.SkillBuilderViews.SkillBuilderAssetView;
import com.agentscope.platform.dto.SkillBuilderViews.SkillBuilderSessionView;
import com.agentscope.platform.dto.SkillRequests.SkillCreateRequest;
import com.agentscope.platform.dto.SkillRequests.SkillVersionCreateRequest;
import com.agentscope.platform.dto.SkillViews.SkillView;
import com.agentscope.platform.persistence.repository.SkillBuilderCommandRepository;
import com.agentscope.platform.persistence.repository.SkillBuilderQueryRepository;
import com.agentscope.platform.persistence.repository.SkillCommandRepository;
import com.agentscope.platform.persistence.repository.SkillCommandRepository.McpRequirementSource;
import com.agentscope.platform.persistence.repository.SkillQueryRepository;
import com.agentscope.platform.skillbuilder.SkillArchiveCodec;
import com.agentscope.platform.skillbuilder.SkillBuilderGenerator;
import com.agentscope.platform.skillbuilder.SkillBuilderModels.BuilderContext;
import com.agentscope.platform.skillbuilder.SkillBuilderModels.BuilderTurn;
import com.agentscope.platform.skillbuilder.SkillMarkdownSupport;
import com.agentscope.platform.skillbuilder.SkillResourceSupport;
import com.agentscope.platform.workflow.WorkflowManifestValidator;
import com.fasterxml.jackson.databind.ObjectMapper;

import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.nio.charset.StandardCharsets;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;

/** SkillBuilderCommandService 业务服务，负责业务校验与流程协调。 */
@Service
@Transactional
@lombok.RequiredArgsConstructor
public class SkillBuilderCommandService {

    private final SkillBuilderCommandRepository commandRepository;

    private final SkillBuilderQueryRepository queryRepository;

    private final SkillCommandRepository skillCommandRepository;

    private final SkillQueryRepository skillQueryRepository;

    private final SkillBuilderGenerator generator;

    private final WorkflowManifestValidator workflowValidator;

    private final ObjectMapper objectMapper;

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

    /** 处理 importPackage 对应的业务逻辑。 */
    public SkillBuilderSessionView importPackage(byte[] archive) {
        var imported = SkillArchiveCodec.read(archive);
        validateWorkflow(imported.markdown(), imported.skillType());
        String sessionId =
                commandRepository.insertSession("Imported skill package: " + imported.name());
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
        for (var resource : imported.resources()) {
            commandRepository.insertBinaryAsset(
                    sessionId,
                    SkillResourceSupport.resourceType(resource.path()),
                    resource.path(),
                    resource.bytes(),
                    resource.mediaType());
        }
        return getSession(sessionId);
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
        SkillCreateRequest skillRequest =
                new SkillCreateRequest(
                        request.name(),
                        request.displayName(),
                        request.description(),
                        request.skillType(),
                        markdown,
                        true,
                        serverIds);
        try {
            String skillId =
                    skillCommandRepository.insertPublishedBuilderSkill(
                            skillRequest, requirements, commandRepository.loadAssets(sessionId));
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
                builder.id(),
                skillId,
                new SkillBuilderPublishRequest(
                        builder.suggestedName(),
                        skill.displayName(),
                        builder.suggestedDescription(),
                        builder.suggestedSkillType(),
                        builder.draftMarkdown(),
                        skill.mcpRequirements().stream().map(item -> item.mcpServerId()).toList()));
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
