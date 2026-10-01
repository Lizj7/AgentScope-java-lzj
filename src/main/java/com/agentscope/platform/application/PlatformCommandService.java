package com.agentscope.platform.application;

import com.agentscope.platform.api.ApiRequestException;
import com.agentscope.platform.api.ResourceNotFoundException;
import com.agentscope.platform.api.dto.AgentRequests.AgentBindingUpdateRequest;
import com.agentscope.platform.api.dto.AgentRequests.AgentConfigurationInput;
import com.agentscope.platform.api.dto.AgentRequests.AgentCreateRequest;
import com.agentscope.platform.api.dto.AgentRequests.AgentUpdateRequest;
import com.agentscope.platform.api.dto.AgentViews.AgentView;
import com.agentscope.platform.api.dto.McpServerInput;
import com.agentscope.platform.api.dto.McpServerView;
import com.agentscope.platform.api.dto.SkillRequests.SkillCreateRequest;
import com.agentscope.platform.api.dto.SkillRequests.SkillVersionCreateRequest;
import com.agentscope.platform.api.dto.SkillViews.SkillVersionView;
import com.agentscope.platform.api.dto.SkillViews.SkillView;
import com.agentscope.platform.persistence.AgentCommandRepository;
import com.agentscope.platform.persistence.AgentCommandRepository.McpServerBinding;
import com.agentscope.platform.persistence.AgentCommandRepository.SkillMcpRequirement;
import com.agentscope.platform.persistence.AgentCommandRepository.SkillVersionBinding;
import com.agentscope.platform.persistence.AgentQueryRepository;
import com.agentscope.platform.persistence.McpServerCommandRepository;
import com.agentscope.platform.persistence.McpServerQueryRepository;
import com.agentscope.platform.persistence.SkillCommandRepository;
import com.agentscope.platform.persistence.SkillCommandRepository.McpRequirementSource;
import com.agentscope.platform.persistence.SkillCommandRepository.SkillIdentity;
import com.agentscope.platform.persistence.SkillQueryRepository;
import com.agentscope.platform.workflow.WorkflowDefinitionException;
import com.agentscope.platform.workflow.WorkflowManifestValidator;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Function;
import java.util.regex.Pattern;
import java.util.stream.Collectors;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@Transactional
public class PlatformCommandService {

    private static final Pattern ENVIRONMENT_NAME = Pattern.compile("[A-Za-z_][A-Za-z0-9_]*");

    private static final Pattern SECRET_ARGUMENT = Pattern.compile(
            "(?i).*(--?(?:api[-_]?key|token|secret|password|authorization)(?:=|$)|bearer\\s+).*"
    );

    private static final Pattern SECRET_URL = Pattern.compile(
            "(?i).*(://[^/@]+:[^/@]+@|[?&](?:api[-_]?key|token|secret|password|authorization)=).*"
    );

    private final SkillCommandRepository skillCommandRepository;

    private final SkillQueryRepository skillQueryRepository;

    private final McpServerCommandRepository mcpServerCommandRepository;

    private final McpServerQueryRepository mcpServerQueryRepository;

    private final AgentCommandRepository agentCommandRepository;

    private final AgentQueryRepository agentQueryRepository;

    private final WorkflowManifestValidator workflowValidator;

    public PlatformCommandService(
            SkillCommandRepository skillCommandRepository,
            SkillQueryRepository skillQueryRepository,
            McpServerCommandRepository mcpServerCommandRepository,
            McpServerQueryRepository mcpServerQueryRepository,
            AgentCommandRepository agentCommandRepository,
            AgentQueryRepository agentQueryRepository,
            WorkflowManifestValidator workflowValidator) {
        this.skillCommandRepository = skillCommandRepository;
        this.skillQueryRepository = skillQueryRepository;
        this.mcpServerCommandRepository = mcpServerCommandRepository;
        this.mcpServerQueryRepository = mcpServerQueryRepository;
        this.agentCommandRepository = agentCommandRepository;
        this.agentQueryRepository = agentQueryRepository;
        this.workflowValidator = workflowValidator;
    }

    public SkillView createSkill(SkillCreateRequest request) {
        validateWorkflow(request.markdown(), request.skillType(), request.publish());
        List<String> serverIds = distinctIds(request.mcpServerIds(), "mcp_server_ids");
        List<McpRequirementSource> requirements = loadSkillMcpServers(serverIds);
        try {
            String skillId = skillCommandRepository.insertSkill(request, requirements);
            return skillQueryRepository.findById(skillId).orElseThrow();
        } catch (DataIntegrityViolationException exception) {
            throw conflict("Skill '" + request.name() + "' already exists", exception);
        }
    }

    public SkillVersionView createSkillVersion(
            String skillId,
            SkillVersionCreateRequest request) {
        SkillIdentity skill = skillCommandRepository.lockSkill(skillId)
                .orElseThrow(() -> new ResourceNotFoundException("Skill not found"));
        validateWorkflow(request.markdown(), skill.skillType(), request.publish());
        List<McpRequirementSource> requirements = List.of();
        if (request.mcpServerIds() != null) {
            List<String> serverIds = distinctIds(request.mcpServerIds(), "mcp_server_ids");
            requirements = loadSkillMcpServers(serverIds);
        }
        try {
            String versionId = skillCommandRepository.insertVersion(
                    skill,
                    request,
                    requirements);
            SkillView view = skillQueryRepository.findById(skillId).orElseThrow();
            return view.versions().stream()
                    .filter(version -> version.id().equals(versionId))
                    .findFirst()
                    .orElseThrow();
        } catch (DataIntegrityViolationException exception) {
            throw conflict("Concurrent SKILL version creation conflict", exception);
        }
    }

    public McpServerView createMcpServer(McpServerInput input) {
        validateMcpInput(input);
        try {
            String serverId = mcpServerCommandRepository.insert(input);
            return mcpServerQueryRepository.findById(serverId).orElseThrow();
        } catch (DataIntegrityViolationException exception) {
            throw conflict("MCP '" + input.name() + "' already exists", exception);
        }
    }

    public McpServerView updateMcpServer(String serverId, McpServerInput input) {
        validateMcpInput(input);
        try {
            if (!mcpServerCommandRepository.update(serverId, input)) {
                throw new ResourceNotFoundException("MCP server not found");
            }
            return mcpServerQueryRepository.findById(serverId).orElseThrow();
        } catch (DataIntegrityViolationException exception) {
            throw conflict("MCP '" + input.name() + "' already exists", exception);
        }
    }

    public AgentView createAgent(AgentCreateRequest request) {
        List<String> capabilityIds = request.effectiveCapabilitySkillVersionIds();
        ValidatedBindings bindings = validateBindings(
                request.orchestratorSkillVersionId(),
                capabilityIds,
                request.mcpServerIds());
        try {
            String agentId = agentCommandRepository.insertAgent(request);
            agentCommandRepository.replaceBindings(
                    agentId,
                    request.orchestratorSkillVersionId(),
                    bindings.versions(),
                    bindings.servers());
            return agentQueryRepository.findById(agentId).orElseThrow();
        } catch (DataIntegrityViolationException exception) {
            throw conflict("Agent '" + request.name() + "' already exists", exception);
        }
    }

    public AgentView updateAgent(String agentId, AgentUpdateRequest request) {
        if (!agentCommandRepository.lockAgent(agentId)) {
            throw new ResourceNotFoundException("Agent not found");
        }
        ValidatedBindings bindings = validateBindings(
                request.orchestratorSkillVersionId(),
                request.capabilitySkillVersionIds(),
                request.mcpServerIds());
        try {
            agentCommandRepository.updateAgent(agentId, request);
            agentCommandRepository.replaceBindings(
                    agentId,
                    request.orchestratorSkillVersionId(),
                    bindings.versions(),
                    bindings.servers());
            return agentQueryRepository.findById(agentId).orElseThrow();
        } catch (DataIntegrityViolationException exception) {
            throw conflict("Agent '" + request.name() + "' already exists", exception);
        }
    }

    public AgentView replaceAgentBindings(
            String agentId,
            AgentBindingUpdateRequest request) {
        if (!agentCommandRepository.lockAgent(agentId)) {
            throw new ResourceNotFoundException("Agent not found");
        }
        ValidatedBindings bindings = validateBindings(
                request.orchestratorSkillVersionId(),
                request.capabilitySkillVersionIds(),
                request.mcpServerIds());
        agentCommandRepository.replaceBindings(
                agentId,
                request.orchestratorSkillVersionId(),
                bindings.versions(),
                bindings.servers());
        return agentQueryRepository.findById(agentId).orElseThrow();
    }

    private ValidatedBindings validateBindings(
            String orchestratorVersionId,
            List<String> capabilityVersionIds,
            List<String> mcpServerIds) {
        if (orchestratorVersionId == null || orchestratorVersionId.isBlank()) {
            throw unprocessable(Map.of(
                    "orchestrator_skill", "exactly_one_orchestrator_is_required"));
        }
        if (capabilityVersionIds.contains(orchestratorVersionId)) {
            throw unprocessable(Map.of(
                    "invalid_skill_roles", "orchestrator_cannot_also_be_a_capability"));
        }
        List<String> requestedVersionIds = new ArrayList<>();
        requestedVersionIds.add(orchestratorVersionId);
        requestedVersionIds.addAll(distinctIds(
                capabilityVersionIds,
                "capability_skill_version_ids"));
        List<SkillVersionBinding> loadedVersions = agentCommandRepository.findSkillVersions(
                requestedVersionIds);
        Map<String, SkillVersionBinding> versionsById = loadedVersions.stream()
                .collect(Collectors.toMap(SkillVersionBinding::id, Function.identity()));
        List<String> missingVersions = requestedVersionIds.stream()
                .filter(id -> !versionsById.containsKey(id))
                .toList();
        if (!missingVersions.isEmpty()) {
            throw unprocessable(Map.of("missing_skill_version_ids", missingVersions));
        }
        List<SkillVersionBinding> versions = requestedVersionIds.stream()
                .map(versionsById::get)
                .toList();
        Set<String> skillIds = new HashSet<>();
        for (SkillVersionBinding version : versions) {
            if (!skillIds.add(version.skillId())) {
                throw unprocessable("Only one version per skill can be bound");
            }
        }
        validateSkillRoles(orchestratorVersionId, versions);

        List<String> requestedServerIds = distinctIds(mcpServerIds, "mcp_server_ids");
        List<McpServerBinding> loadedServers = agentCommandRepository.findMcpServers(
                requestedServerIds);
        Map<String, McpServerBinding> serversById = loadedServers.stream()
                .collect(Collectors.toMap(McpServerBinding::id, Function.identity()));
        List<String> missingServers = requestedServerIds.stream()
                .filter(id -> !serversById.containsKey(id))
                .toList();
        if (!missingServers.isEmpty()) {
            throw unprocessable(Map.of("missing_mcp_server_ids", missingServers));
        }
        List<McpServerBinding> servers = requestedServerIds.stream()
                .map(serversById::get)
                .toList();
        List<String> inactive = servers.stream()
                .filter(server -> !"active".equals(server.status()))
                .map(McpServerBinding::name)
                .toList();
        if (!inactive.isEmpty()) {
            throw unprocessable(Map.of("inactive_mcp_servers", inactive));
        }
        validateMcpDependencies(versions, servers);
        return new ValidatedBindings(versions, servers);
    }

    private void validateSkillRoles(
            String orchestratorVersionId,
            List<SkillVersionBinding> versions) {
        List<Map<String, String>> invalid = new ArrayList<>();
        for (SkillVersionBinding version : versions) {
            String expected = version.id().equals(orchestratorVersionId)
                    ? "orchestrator" : "capability";
            if (!expected.equals(version.skillType())) {
                invalid.add(Map.of(
                        "skill", version.skillName(),
                        "expected", expected,
                        "actual", version.skillType()));
            }
        }
        if (!invalid.isEmpty()) {
            throw unprocessable(Map.of("invalid_skill_roles", invalid));
        }
    }

    private void validateMcpDependencies(
            List<SkillVersionBinding> versions,
            List<McpServerBinding> servers) {
        List<String> skillIds = versions.stream().map(SkillVersionBinding::skillId).toList();
        List<SkillMcpRequirement> requirements =
                agentCommandRepository.findRequiredMcpDependencies(skillIds);
        Map<String, McpServerBinding> selectedServers = servers.stream()
                .collect(Collectors.toMap(McpServerBinding::id, Function.identity()));
        Map<String, String> skillNames = versions.stream()
                .collect(Collectors.toMap(
                        SkillVersionBinding::skillId,
                        SkillVersionBinding::skillName));
        List<Map<String, Object>> missing = new ArrayList<>();
        for (SkillMcpRequirement requirement : requirements) {
            McpServerBinding server = selectedServers.get(requirement.mcpServerId());
            boolean toolsAvailable = server != null
                    && new HashSet<>(server.toolAllowlist()).containsAll(
                            requirement.requiredTools());
            if (!toolsAvailable) {
                Map<String, Object> item = new LinkedHashMap<>();
                item.put("skill", skillNames.get(requirement.skillId()));
                item.put("mcp_server_id", requirement.mcpServerId());
                item.put("mcp_server", requirement.mcpServerName());
                item.put("required_tools", requirement.requiredTools().stream().sorted().toList());
                missing.add(item);
            }
        }
        if (!missing.isEmpty()) {
            throw unprocessable(Map.of("missing_mcp_dependencies", missing));
        }
    }

    private List<McpRequirementSource> loadSkillMcpServers(List<String> serverIds) {
        List<McpRequirementSource> loaded = skillCommandRepository.findMcpServers(serverIds);
        Set<String> found = loaded.stream().map(McpRequirementSource::id).collect(Collectors.toSet());
        List<String> missing = serverIds.stream().filter(id -> !found.contains(id)).toList();
        if (!missing.isEmpty()) {
            throw unprocessable(Map.of("missing_mcp_server_ids", missing));
        }
        Map<String, McpRequirementSource> byId = loaded.stream()
                .collect(Collectors.toMap(McpRequirementSource::id, Function.identity()));
        return serverIds.stream().map(byId::get).toList();
    }

    private void validateWorkflow(String markdown, String skillType, boolean published) {
        try {
            workflowValidator.validateForPublication(markdown, skillType, published);
        } catch (WorkflowDefinitionException exception) {
            throw unprocessable(Map.of(
                    "code", "invalid_workflow",
                    "errors", exception.getErrors()));
        }
    }

    private void validateMcpInput(McpServerInput input) {
        if (!Set.of("stdio", "http").contains(input.transport())) {
            throw unprocessable("transport must be stdio or http");
        }
        if ("stdio".equals(input.transport())
                && (input.command() == null || input.command().isBlank())) {
            throw unprocessable("stdio MCP requires command");
        }
        if ("http".equals(input.transport())
                && (input.url() == null || input.url().isBlank())) {
            throw unprocessable("http MCP requires url");
        }
        validateEnvironmentReferences(input.envRefsJson(), "env_refs_json");
        validateEnvironmentReferences(input.headerEnvRefsJson(), "header_env_refs_json");
        requireUniqueNonBlank(input.toolAllowlistJson(), "tool_allowlist_json");
        if (input.argsJson().stream().anyMatch(value -> SECRET_ARGUMENT.matcher(value).matches())) {
            throw unprocessable("MCP arguments must reference secrets through env_refs_json");
        }
        if (input.url() != null && SECRET_URL.matcher(input.url()).matches()) {
            throw unprocessable("MCP URL must not contain credentials or secret query values");
        }
    }

    private void validateEnvironmentReferences(Map<String, String> references, String field) {
        for (Map.Entry<String, String> entry : references.entrySet()) {
            if (entry.getKey().isBlank()
                    || !ENVIRONMENT_NAME.matcher(entry.getValue()).matches()) {
                throw unprocessable(field + " must contain environment-variable references");
            }
        }
    }

    private List<String> distinctIds(List<String> values, String field) {
        if (values == null) {
            return List.of();
        }
        requireUniqueNonBlank(values, field);
        return List.copyOf(values);
    }

    private void requireUniqueNonBlank(List<String> values, String field) {
        if (values.stream().anyMatch(value -> value == null || value.isBlank())) {
            throw unprocessable(field + " cannot contain empty values");
        }
        if (new LinkedHashSet<>(values).size() != values.size()) {
            throw unprocessable(field + " cannot contain duplicate values");
        }
    }

    private ApiRequestException unprocessable(Object detail) {
        return new ApiRequestException(HttpStatus.UNPROCESSABLE_ENTITY, detail);
    }

    private ApiRequestException conflict(String detail, RuntimeException cause) {
        ApiRequestException exception = new ApiRequestException(HttpStatus.CONFLICT, detail);
        exception.initCause(cause);
        return exception;
    }

    private record ValidatedBindings(
            List<SkillVersionBinding> versions,
            List<McpServerBinding> servers) {
    }
}
