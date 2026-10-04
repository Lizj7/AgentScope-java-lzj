package com.agentscope.platform.application;

import com.agentscope.platform.api.ApiRequestException;
import com.agentscope.platform.api.ResourceNotFoundException;
import com.agentscope.platform.api.dto.SkillBuilderRequests.SkillBuilderAssetRequest;
import com.agentscope.platform.api.dto.SkillBuilderRequests.SkillBuilderCreateRequest;
import com.agentscope.platform.api.dto.SkillBuilderRequests.SkillBuilderDraftRequest;
import com.agentscope.platform.api.dto.SkillBuilderRequests.SkillBuilderMessageRequest;
import com.agentscope.platform.api.dto.SkillBuilderRequests.SkillBuilderPublishRequest;
import com.agentscope.platform.api.dto.SkillBuilderViews.SkillBuilderAssetView;
import com.agentscope.platform.api.dto.SkillBuilderViews.SkillBuilderSessionView;
import com.agentscope.platform.api.dto.SkillRequests.SkillCreateRequest;
import com.agentscope.platform.api.dto.SkillRequests.SkillVersionCreateRequest;
import com.agentscope.platform.api.dto.SkillViews.SkillView;
import com.agentscope.platform.persistence.SkillBuilderCommandRepository;
import com.agentscope.platform.persistence.SkillBuilderQueryRepository;
import com.agentscope.platform.persistence.SkillCommandRepository;
import com.agentscope.platform.persistence.SkillCommandRepository.McpRequirementSource;
import com.agentscope.platform.persistence.SkillQueryRepository;
import com.agentscope.platform.skillbuilder.AgentScopeSkillBuilderGenerator.SkillBuilderModelException;
import com.agentscope.platform.skillbuilder.SkillBuilderGenerator;
import com.agentscope.platform.skillbuilder.SkillBuilderModels.BuilderContext;
import com.agentscope.platform.skillbuilder.SkillBuilderModels.BuilderTurn;
import com.agentscope.platform.skillbuilder.SkillMarkdownSupport;
import com.agentscope.platform.skillbuilder.SkillResourceSupport;
import com.agentscope.platform.skillbuilder.SkillArchiveCodec;
import com.agentscope.platform.workflow.WorkflowDefinitionException;
import com.agentscope.platform.workflow.WorkflowManifestValidator;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.nio.charset.StandardCharsets;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Collectors;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@Transactional
public class SkillBuilderCommandService {

    private final SkillBuilderCommandRepository commandRepository;

    private final SkillBuilderQueryRepository queryRepository;

    private final SkillCommandRepository skillCommandRepository;

    private final SkillQueryRepository skillQueryRepository;

    private final SkillBuilderGenerator generator;

    private final WorkflowManifestValidator workflowValidator;

    private final ObjectMapper objectMapper;

    public SkillBuilderCommandService(
            SkillBuilderCommandRepository commandRepository,
            SkillBuilderQueryRepository queryRepository,
            SkillCommandRepository skillCommandRepository,
            SkillQueryRepository skillQueryRepository,
            SkillBuilderGenerator generator,
            WorkflowManifestValidator workflowValidator,
            ObjectMapper objectMapper) {
        this.commandRepository = commandRepository;
        this.queryRepository = queryRepository;
        this.skillCommandRepository = skillCommandRepository;
        this.skillQueryRepository = skillQueryRepository;
        this.generator = generator;
        this.workflowValidator = workflowValidator;
        this.objectMapper = objectMapper;
    }

    public SkillBuilderSessionView createSession(SkillBuilderCreateRequest request) {
        String sessionId = commandRepository.insertSession(request.initialMessage().strip());
        BuilderContext context = lockContext(sessionId);
        applyGeneratedTurn(context);
        return getSession(sessionId);
    }

    public SkillBuilderSessionView sendMessage(
            String sessionId,
            SkillBuilderMessageRequest request) {
        BuilderContext context = lockContext(sessionId);
        requireDraft(context.status());
        commandRepository.insertMessage(
                sessionId,
                commandRepository.nextSequence(sessionId),
                "user",
                request.content().strip(),
                Map.of());
        applyGeneratedTurn(lockContext(sessionId));
        return getSession(sessionId);
    }

    public SkillBuilderSessionView updateDraft(
            String sessionId,
            SkillBuilderDraftRequest request) {
        requireDraft(lockContext(sessionId).status());
        String markdown = canonicalMarkdown(
                request.suggestedName(),
                request.suggestedDescription(),
                request.draftMarkdown(),
                objectMapper);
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

    public SkillBuilderAssetView addAsset(
            String sessionId,
            SkillBuilderAssetRequest request) {
        requireDraft(lockContext(sessionId).status());
        String relativePath;
        try {
            relativePath = SkillMarkdownSupport.validateResourcePath(
                    request.resourceType(), request.relativePath());
        } catch (IllegalArgumentException exception) {
            throw new ApiRequestException(HttpStatus.UNPROCESSABLE_ENTITY, exception.getMessage());
        }
        byte[] content = request.content().getBytes(StandardCharsets.UTF_8);
        if (content.length > SkillMarkdownSupport.MAX_ASSET_BYTES) {
            throw new ApiRequestException(
                    HttpStatus.PAYLOAD_TOO_LARGE,
                    "Resource exceeds the 1 MB limit");
        }
        return addBinaryAsset(sessionId, request.resourceType(), relativePath, content, request.mediaType());
    }

    public SkillBuilderAssetView addBinaryAsset(String sessionId, String resourceType, String relativePath,
                                               byte[] bytes, String mediaType) {
        requireDraft(lockContext(sessionId).status());
        try {
            relativePath = SkillResourceSupport.resourcePath(resourceType, relativePath);
        } catch (IllegalArgumentException exception) {
            throw new ApiRequestException(HttpStatus.UNPROCESSABLE_ENTITY, exception.getMessage());
        }
        if (bytes.length > SkillResourceSupport.MAX_FILE_BYTES) {
            throw new ApiRequestException(HttpStatus.PAYLOAD_TOO_LARGE, "Attachment exceeds the 20 MB limit");
        }
        var session = getSession(sessionId);
        var existing = session.assets();
        String path = relativePath;
        if (existing.stream().anyMatch(asset -> asset.relativePath().equalsIgnoreCase(path)
                || asset.relativePath().toLowerCase(java.util.Locale.ROOT)
                        .startsWith(path.toLowerCase(java.util.Locale.ROOT) + "/")
                || path.toLowerCase(java.util.Locale.ROOT)
                        .startsWith(asset.relativePath().toLowerCase(java.util.Locale.ROOT) + "/"))) {
            throw new ApiRequestException(HttpStatus.CONFLICT, "A resource already uses this path or a parent path");
        }
        if (existing.size() + 2 > SkillResourceSupport.MAX_ENTRIES
                || existing.stream().mapToLong(asset -> asset.sizeBytes()).sum() + bytes.length
                        + session.draftMarkdown().getBytes(StandardCharsets.UTF_8).length
                        > SkillResourceSupport.MAX_PACKAGE_BYTES) {
            throw new ApiRequestException(HttpStatus.PAYLOAD_TOO_LARGE, "SKILL package exceeds its resource limit");
        }
        String type = mediaType == null || mediaType.isBlank()
                ? SkillResourceSupport.mediaType(relativePath) : mediaType;
        if (type.length() > 120) {
            throw new ApiRequestException(HttpStatus.UNPROCESSABLE_ENTITY, "Invalid media type");
        }
        try {
            String id = commandRepository.insertBinaryAsset(sessionId, resourceType, relativePath, bytes, type);
            return getSession(sessionId).assets().stream()
                    .filter(asset -> asset.id().equals(id)).findFirst().orElseThrow();
        } catch (DataIntegrityViolationException exception) {
            throw conflict("A resource already uses this path", exception);
        }
    }

    public SkillBuilderSessionView importPackage(byte[] archive) {
        var imported = SkillArchiveCodec.read(archive);
        validateWorkflow(imported.markdown(), imported.skillType());
        String sessionId = commandRepository.insertSession("Imported skill package: " + imported.name());
        commandRepository.applyTurn(sessionId, new BuilderTurn(
                "Imported SKILL.md and " + imported.resources().size() + " resources from ZIP.",
                imported.markdown(), imported.name(), imported.name(), imported.description(),
                imported.skillType(), 100, List.of(), objectMapper.createArrayNode()));
        for (var resource : imported.resources()) {
            commandRepository.insertBinaryAsset(sessionId, SkillResourceSupport.resourceType(resource.path()),
                    resource.path(), resource.bytes(), resource.mediaType());
        }
        return getSession(sessionId);
    }

    public void deleteAsset(String sessionId, String assetId) {
        requireDraft(lockContext(sessionId).status());
        if (!commandRepository.deleteAsset(sessionId, assetId)) {
            throw new ResourceNotFoundException("Resource not found");
        }
    }

    public SkillView publish(
            String sessionId,
            SkillBuilderPublishRequest request) {
        BuilderContext context = lockContext(sessionId);
        if ("published".equals(context.status())) {
            throw new ApiRequestException(
                    HttpStatus.CONFLICT,
                    "Builder session was already published");
        }
        List<String> serverIds = distinctIds(request.mcpServerIds());
        List<McpRequirementSource> requirements = loadRequirements(serverIds);
        String markdown = canonicalMarkdown(
                request.name(), request.description(), request.markdown(), objectMapper);
        validateWorkflow(markdown, request.skillType());
        SkillCreateRequest skillRequest = new SkillCreateRequest(
                request.name(),
                request.displayName(),
                request.description(),
                request.skillType(),
                markdown,
                true,
                serverIds);
        try {
            String skillId = skillCommandRepository.insertPublishedBuilderSkill(
                    skillRequest,
                    requirements,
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
        } catch (DataIntegrityViolationException exception) {
            throw conflict("Skill '" + request.name() + "' already exists", exception);
        }
    }

    public SkillView publishAsVersion(String sessionId, String skillId, SkillBuilderPublishRequest request) {
        requireDraft(lockContext(sessionId).status());
        var skill = skillCommandRepository.lockSkill(skillId)
                .orElseThrow(() -> new ResourceNotFoundException("Skill not found"));
        if (!skill.name().equals(request.name()) || !skill.skillType().equals(request.skillType())) {
            throw new ApiRequestException(HttpStatus.UNPROCESSABLE_ENTITY,
                    "Package name and type must match the existing SKILL");
        }
        String markdown = canonicalMarkdown(
                request.name(), request.description(), request.markdown(), objectMapper);
        validateWorkflow(markdown, skill.skillType());
        List<String> serverIds = distinctIds(request.mcpServerIds());
        skillCommandRepository.insertPackageVersion(skill,
                new SkillVersionCreateRequest(markdown, "Published skill package", true, serverIds),
                loadRequirements(serverIds), commandRepository.loadAssets(sessionId));
        commandRepository.markPublished(sessionId, skillId, request.name(), request.displayName(),
                request.description(), request.skillType(), markdown);
        return skillQueryRepository.findById(skillId).orElseThrow();
    }

    public SkillView importVersion(String skillId, byte[] archive) {
        var skill = skillQueryRepository.findById(skillId)
                .orElseThrow(() -> new ResourceNotFoundException("Skill not found"));
        var builder = importPackage(archive);
        return publishAsVersion(builder.id(), skillId, new SkillBuilderPublishRequest(
                builder.suggestedName(), skill.displayName(), builder.suggestedDescription(),
                builder.suggestedSkillType(), builder.draftMarkdown(),
                skill.mcpRequirements().stream().map(item -> item.mcpServerId()).toList()));
    }

    private String canonicalMarkdown(String name, String description, String markdown, ObjectMapper mapper) {
        try {
            return SkillMarkdownSupport.canonicalMarkdown(name, description, markdown, mapper);
        } catch (IllegalArgumentException exception) {
            throw new ApiRequestException(HttpStatus.UNPROCESSABLE_ENTITY, exception.getMessage());
        }
    }

    private void applyGeneratedTurn(BuilderContext context) {
        try {
            BuilderTurn turn = generator.generate(context);
            commandRepository.applyTurn(context.sessionId(), turn);
        } catch (SkillBuilderModelException exception) {
            HttpStatus status = exception.isConfigurationMissing()
                    ? HttpStatus.SERVICE_UNAVAILABLE : HttpStatus.BAD_GATEWAY;
            String detail = exception.isConfigurationMissing()
                    ? "DEEPSEEK_API_KEY is not configured"
                    : "SKILL creator model call failed";
            ApiRequestException apiException = new ApiRequestException(status, detail);
            apiException.initCause(exception);
            throw apiException;
        }
    }

    private BuilderContext lockContext(String sessionId) {
        return commandRepository.lockContext(sessionId)
                .orElseThrow(() -> new ResourceNotFoundException(
                        "SKILL builder session not found"));
    }

    private SkillBuilderSessionView getSession(String sessionId) {
        return queryRepository.findById(sessionId)
                .orElseThrow(() -> new ResourceNotFoundException(
                        "SKILL builder session not found"));
    }

    private void requireDraft(String status) {
        if ("published".equals(status)) {
            throw new ApiRequestException(
                    HttpStatus.CONFLICT,
                    "Published builder session is read-only");
        }
    }

    private void validateWorkflow(String markdown, String skillType) {
        try {
            workflowValidator.validateForPublication(markdown, skillType, true);
        } catch (WorkflowDefinitionException exception) {
            throw new ApiRequestException(HttpStatus.UNPROCESSABLE_ENTITY, Map.of(
                    "code", "invalid_workflow",
                    "errors", exception.getErrors()));
        }
    }

    private List<String> distinctIds(List<String> values) {
        if (values.stream().anyMatch(value -> value == null || value.isBlank())) {
            throw new ApiRequestException(
                    HttpStatus.UNPROCESSABLE_ENTITY,
                    "mcp_server_ids cannot contain empty values");
        }
        if (new LinkedHashSet<>(values).size() != values.size()) {
            throw new ApiRequestException(
                    HttpStatus.UNPROCESSABLE_ENTITY,
                    "mcp_server_ids cannot contain duplicate values");
        }
        return List.copyOf(values);
    }

    private List<McpRequirementSource> loadRequirements(List<String> serverIds) {
        List<McpRequirementSource> loaded = skillCommandRepository.findMcpServers(serverIds);
        Set<String> found = loaded.stream().map(McpRequirementSource::id).collect(Collectors.toSet());
        List<String> missing = serverIds.stream().filter(id -> !found.contains(id)).toList();
        if (!missing.isEmpty()) {
            throw new ApiRequestException(
                    HttpStatus.UNPROCESSABLE_ENTITY,
                    Map.of("missing_mcp_server_ids", missing));
        }
        Map<String, McpRequirementSource> byId = loaded.stream()
                .collect(Collectors.toMap(McpRequirementSource::id, Function.identity()));
        return serverIds.stream().map(byId::get).toList();
    }

    private ApiRequestException conflict(String detail, RuntimeException cause) {
        ApiRequestException exception = new ApiRequestException(HttpStatus.CONFLICT, detail);
        exception.initCause(cause);
        return exception;
    }
}
