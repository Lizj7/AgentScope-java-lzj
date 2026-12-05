package com.hzbank.risk.newsagent.service.platform;

import com.hzbank.risk.newsagent.common.platform.constant.ErrorMessages;
import com.hzbank.risk.newsagent.common.platform.constant.McpTransports;
import com.hzbank.risk.newsagent.common.platform.constant.RecordStatus;
import com.hzbank.risk.newsagent.common.platform.constant.SkillTypes;
import com.hzbank.risk.newsagent.common.platform.exception.ApiRequestException;
import com.hzbank.risk.newsagent.common.platform.exception.ResourceNotFoundException;
import com.hzbank.risk.newsagent.common.platform.exception.WorkflowDefinitionException;
import com.hzbank.risk.newsagent.dto.platform.AgentRequests.AgentBindingUpdateRequest;
import com.hzbank.risk.newsagent.dto.platform.AgentRequests.AgentCreateRequest;
import com.hzbank.risk.newsagent.dto.platform.AgentRequests.AgentUpdateRequest;
import com.hzbank.risk.newsagent.dto.platform.AgentViews.AgentView;
import com.hzbank.risk.newsagent.dto.platform.McpServerInput;
import com.hzbank.risk.newsagent.dto.platform.McpServerView;
import com.hzbank.risk.newsagent.dto.platform.SkillRequests.SkillCreateRequest;
import com.hzbank.risk.newsagent.dto.platform.SkillRequests.SkillVersionCreateRequest;
import com.hzbank.risk.newsagent.dto.platform.SkillViews.SkillVersionView;
import com.hzbank.risk.newsagent.dto.platform.SkillViews.SkillView;
import com.hzbank.risk.newsagent.repository.platform.AgentCommandRepository;
import com.hzbank.risk.newsagent.repository.platform.AgentCommandRepository.McpServerBinding;
import com.hzbank.risk.newsagent.repository.platform.AgentCommandRepository.SkillMcpRequirement;
import com.hzbank.risk.newsagent.repository.platform.AgentCommandRepository.SkillVersionBinding;
import com.hzbank.risk.newsagent.repository.platform.AgentQueryRepository;
import com.hzbank.risk.newsagent.repository.platform.McpServerCommandRepository;
import com.hzbank.risk.newsagent.repository.platform.McpServerQueryRepository;
import com.hzbank.risk.newsagent.repository.platform.SkillCommandRepository;
import com.hzbank.risk.newsagent.repository.platform.SkillCommandRepository.McpRequirementSource;
import com.hzbank.risk.newsagent.repository.platform.SkillCommandRepository.SkillIdentity;
import com.hzbank.risk.newsagent.repository.platform.SkillQueryRepository;
import com.hzbank.risk.newsagent.workflow.platform.WorkflowManifestValidator;

import lombok.extern.slf4j.Slf4j;

import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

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

/** PlatformCommandService 业务服务，负责业务校验与流程协调。 */
@Service
@Transactional
@lombok.RequiredArgsConstructor
@Slf4j
public class PlatformCommandService {

    private static final Pattern ENVIRONMENT_NAME = Pattern.compile("[A-Za-z_][A-Za-z0-9_]*");

    private static final Pattern SECRET_ARGUMENT =
            Pattern.compile(
                    "(?i).*(--?(?:api[-_]?key|token|secret|password|authorization)(?:=|$)|bearer\\s+).*");

    private static final Pattern SECRET_URL =
            Pattern.compile(
                    "(?i).*(://[^/@]+:[^/@]+@|[?&](?:api[-_]?key|token|secret|password|authorization)=).*");

    private final SkillCommandRepository skillCommandRepository;

    private final SkillQueryRepository skillQueryRepository;

    private final McpServerCommandRepository mcpServerCommandRepository;

    private final McpServerQueryRepository mcpServerQueryRepository;

    private final AgentCommandRepository agentCommandRepository;

    private final AgentQueryRepository agentQueryRepository;

    private final WorkflowManifestValidator workflowValidator;

    /** 创建业务对象并返回处理结果。 */
    public SkillView createSkill(SkillCreateRequest request, String operNo) {
        validateWorkflow(request.markdown(), request.skillType(), request.publish());
        List<String> serverIds = distinctIds(request.mcpServerIds(), "mcp_server_ids");
        List<McpRequirementSource> requirements = loadSkillMcpServers(serverIds);
        String roleNo = request.roleNo();
        try {
            String skillId = skillCommandRepository.insertSkill(request, requirements, operNo, roleNo);
            return skillQueryRepository.findById(skillId).orElseThrow();
        } catch (DataIntegrityViolationException exception) {
            throw conflict(
                    ErrorMessages.SKILL + request.name() + ErrorMessages.ALREADY_EXISTS, exception);
        }
    }

    /** 创建业务对象并返回处理结果。 */
    public SkillVersionView createSkillVersion(String skillId, SkillVersionCreateRequest request) {
        SkillIdentity skill =
                skillCommandRepository
                        .lockSkill(skillId)
                        .orElseThrow(
                                () -> new ResourceNotFoundException(ErrorMessages.SKILL_NOT_FOUND));
        validateWorkflow(request.markdown(), skill.skillType(), request.publish());
        List<McpRequirementSource> requirements = List.of();
        if (request.mcpServerIds() != null) {
            List<String> serverIds = distinctIds(request.mcpServerIds(), "mcp_server_ids");
            requirements = loadSkillMcpServers(serverIds);
        }
        try {
            String versionId = skillCommandRepository.insertVersion(skill, request, requirements);
            SkillView view = skillQueryRepository.findById(skillId).orElseThrow();
            return view.versions().stream()
                    .filter(version -> version.id().equals(versionId))
                    .findFirst()
                    .orElseThrow();
        } catch (DataIntegrityViolationException exception) {
            throw conflict(ErrorMessages.CONCURRENT_SKILL_VERSION_CREATION_CONFLICT, exception);
        }
    }

    /** 创建业务对象并返回处理结果。 */
    public McpServerView createMcpServer(McpServerInput input) {
        validateMcpInput(input);
        try {
            String serverId = mcpServerCommandRepository.insert(input);
            return mcpServerQueryRepository.findById(serverId).orElseThrow();
        } catch (DataIntegrityViolationException exception) {
            throw conflict(
                    ErrorMessages.MCP + input.name() + ErrorMessages.ALREADY_EXISTS, exception);
        }
    }

    /** 更新目标记录的业务状态。 */
    public McpServerView updateMcpServer(String serverId, McpServerInput input) {
        validateMcpInput(input);
        try {
            if (!mcpServerCommandRepository.update(serverId, input)) {
                throw new ResourceNotFoundException(ErrorMessages.MCP_SERVER_NOT_FOUND);
            }
            return mcpServerQueryRepository.findById(serverId).orElseThrow();
        } catch (DataIntegrityViolationException exception) {
            throw conflict(
                    ErrorMessages.MCP + input.name() + ErrorMessages.ALREADY_EXISTS, exception);
        }
    }

    /** 创建业务对象并返回处理结果。 */
    public AgentView createAgent(AgentCreateRequest request, String operNo) {
        List<String> capabilityIds = request.effectiveCapabilitySkillVersionIds();
        ValidatedBindings bindings =
                validateBindings(
                        request.orchestratorSkillVersionId(),
                        capabilityIds,
                        request.mcpServerIds());
        String roleNo = request.roleNo();
        try {
            String agentId = agentCommandRepository.insertAgent(request, operNo, roleNo);
            agentCommandRepository.replaceBindings(
                    agentId,
                    request.orchestratorSkillVersionId(),
                    bindings.versions(),
                    bindings.servers());
            return agentQueryRepository.findById(agentId).orElseThrow();
        } catch (DataIntegrityViolationException e) {
            log.info("创建智能体异常:{}",e);
            throw conflict(
                    ErrorMessages.AGENT + request.name() + ErrorMessages.ALREADY_EXISTS, e);
        }
    }

    /** 更新目标记录的业务状态。 */
    public AgentView updateAgent(String agentId, AgentUpdateRequest request) {
        if (!agentCommandRepository.lockAgent(agentId)) {
            throw new ResourceNotFoundException(ErrorMessages.AGENT_NOT_FOUND);
        }
        ValidatedBindings bindings =
                validateBindings(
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
            throw conflict(
                    ErrorMessages.AGENT + request.name() + ErrorMessages.ALREADY_EXISTS, exception);
        }
    }

    /** 处理 replaceAgentBindings 对应的业务逻辑。 */
    public AgentView replaceAgentBindings(String agentId, AgentBindingUpdateRequest request) {
        if (!agentCommandRepository.lockAgent(agentId)) {
            throw new ResourceNotFoundException(ErrorMessages.AGENT_NOT_FOUND);
        }
        ValidatedBindings bindings =
                validateBindings(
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

    /** 校验输入内容与业务约束。 */
    private ValidatedBindings validateBindings(
            String orchestratorVersionId,
            List<String> capabilityVersionIds,
            List<String> mcpServerIds) {
        if (orchestratorVersionId == null || orchestratorVersionId.isBlank()) {
            throw unprocessable(
                    Map.of("orchestrator_skill", "exactly_one_orchestrator_is_required"));
        }
        if (capabilityVersionIds.contains(orchestratorVersionId)) {
            throw unprocessable(
                    Map.of("invalid_skill_roles", "orchestrator_cannot_also_be_a_capability"));
        }
        List<String> requestedVersionIds = new ArrayList<>();
        requestedVersionIds.add(orchestratorVersionId);
        requestedVersionIds.addAll(
                distinctIds(capabilityVersionIds, "capability_skill_version_ids"));
        List<SkillVersionBinding> loadedVersions =
                agentCommandRepository.findSkillVersions(requestedVersionIds);
        Map<String, SkillVersionBinding> versionsById =
                loadedVersions.stream()
                        .collect(Collectors.toMap(SkillVersionBinding::id, Function.identity()));
        List<String> missingVersions =
                requestedVersionIds.stream().filter(id -> !versionsById.containsKey(id)).toList();
        if (!missingVersions.isEmpty()) {
            throw unprocessable(Map.of("missing_skill_version_ids", missingVersions));
        }
        List<SkillVersionBinding> versions =
                requestedVersionIds.stream().map(versionsById::get).toList();
        Set<String> skillIds = new HashSet<>();
        for (SkillVersionBinding version : versions) {
            if (!skillIds.add(version.skillId())) {
                throw unprocessable(ErrorMessages.ONLY_ONE_VERSION_PER_SKILL_CAN_BE_BOUND);
            }
        }
        validateSkillRoles(orchestratorVersionId, versions);

        List<String> requestedServerIds = distinctIds(mcpServerIds, "mcp_server_ids");
        List<McpServerBinding> loadedServers =
                agentCommandRepository.findMcpServers(requestedServerIds);
        Map<String, McpServerBinding> serversById =
                loadedServers.stream()
                        .collect(Collectors.toMap(McpServerBinding::id, Function.identity()));
        List<String> missingServers =
                requestedServerIds.stream().filter(id -> !serversById.containsKey(id)).toList();
        if (!missingServers.isEmpty()) {
            throw unprocessable(Map.of("missing_mcp_server_ids", missingServers));
        }
        List<McpServerBinding> servers = requestedServerIds.stream().map(serversById::get).toList();
        List<String> inactive =
                servers.stream()
                        .filter(server -> !RecordStatus.ACTIVE.equals(server.status()))
                        .map(McpServerBinding::name)
                        .toList();
        if (!inactive.isEmpty()) {
            throw unprocessable(Map.of("inactive_mcp_servers", inactive));
        }
        validateMcpDependencies(versions, servers);
        return new ValidatedBindings(versions, servers);
    }

    /** 校验输入内容与业务约束。 */
    private void validateSkillRoles(
            String orchestratorVersionId, List<SkillVersionBinding> versions) {
        List<Map<String, String>> invalid = new ArrayList<>();
        for (SkillVersionBinding version : versions) {
            String expected =
                    version.id().equals(orchestratorVersionId)
                            ? SkillTypes.ORCHESTRATOR
                            : SkillTypes.CAPABILITY;
            if (!expected.equals(version.skillType())) {
                invalid.add(
                        Map.of(
                                "skill", version.skillName(),
                                "expected", expected,
                                "actual", version.skillType()));
            }
        }
        if (!invalid.isEmpty()) {
            throw unprocessable(Map.of("invalid_skill_roles", invalid));
        }
    }

    /** 校验输入内容与业务约束。 */
    private void validateMcpDependencies(
            List<SkillVersionBinding> versions, List<McpServerBinding> servers) {
        List<String> skillIds = versions.stream().map(SkillVersionBinding::skillId).toList();
        List<SkillMcpRequirement> requirements =
                agentCommandRepository.findRequiredMcpDependencies(skillIds);
        Map<String, McpServerBinding> selectedServers =
                servers.stream()
                        .collect(Collectors.toMap(McpServerBinding::id, Function.identity()));
        Map<String, String> skillNames =
                versions.stream()
                        .collect(
                                Collectors.toMap(
                                        SkillVersionBinding::skillId,
                                        SkillVersionBinding::skillName));
        List<Map<String, Object>> missing = new ArrayList<>();
        for (SkillMcpRequirement requirement : requirements) {
            McpServerBinding server = selectedServers.get(requirement.mcpServerId());
            boolean toolsAvailable =
                    server != null
                            && new HashSet<>(server.toolAllowlist())
                                    .containsAll(requirement.requiredTools());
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

    /** 加载持久化数据并整理为业务对象。 */
    private List<McpRequirementSource> loadSkillMcpServers(List<String> serverIds) {
        List<McpRequirementSource> loaded = skillCommandRepository.findMcpServers(serverIds);
        Map<String, McpRequirementSource> byId =
                loaded.stream()
                        .collect(Collectors.toMap(McpRequirementSource::id, Function.identity()));
        List<String> missing = serverIds.stream().filter(id -> !byId.containsKey(id)).toList();
        if (!missing.isEmpty()) {
            throw unprocessable(Map.of("missing_mcp_server_ids", missing));
        }
        // Keep the caller's order even when the database returns a different order.
        return serverIds.stream().map(byId::get).toList();
    }

    /** 校验输入内容与业务约束。 */
    private void validateWorkflow(String markdown, String skillType, boolean published) {
        try {
            workflowValidator.validateForPublication(markdown, skillType, published);
        } catch (WorkflowDefinitionException exception) {
            throw unprocessable(
                    Map.of("code", "invalid_workflow", "errors", exception.getErrors()));
        }
    }

    /** 校验输入内容与业务约束。 */
    private void validateMcpInput(McpServerInput input) {
        if (!Set.of(McpTransports.STDIO, McpTransports.HTTP).contains(input.transport())) {
            throw unprocessable(ErrorMessages.TRANSPORT_MUST_BE_STDIO_OR_HTTP);
        }
        if (McpTransports.STDIO.equals(input.transport())
                && (input.command() == null || input.command().isBlank())) {
            throw unprocessable(ErrorMessages.STDIO_MCP_REQUIRES_COMMAND);
        }
        if (McpTransports.HTTP.equals(input.transport())
                && (input.url() == null || input.url().isBlank())) {
            throw unprocessable(ErrorMessages.HTTP_MCP_REQUIRES_URL);
        }
        validateEnvironmentReferences(input.envRefsJson(), "env_refs_json");
        validateEnvironmentReferences(input.headerEnvRefsJson(), "header_env_refs_json");
        requireUniqueNonBlank(input.toolAllowlistJson(), "tool_allowlist_json");
        if (input.argsJson().stream().anyMatch(value -> SECRET_ARGUMENT.matcher(value).matches())) {
            throw unprocessable(
                    ErrorMessages.MCP_ARGUMENTS_MUST_REFERENCE_SECRETS_THROUGH_ENV_REFS_JSON);
        }
        if (input.url() != null && SECRET_URL.matcher(input.url()).matches()) {
            throw unprocessable(
                    ErrorMessages.MCP_URL_MUST_NOT_CONTAIN_CREDENTIALS_OR_SECRET_QUERY_VALUES);
        }
    }

    /** 校验输入内容与业务约束。 */
    private void validateEnvironmentReferences(Map<String, String> references, String field) {
        for (Map.Entry<String, String> entry : references.entrySet()) {
            if (entry.getKey().isBlank() || !ENVIRONMENT_NAME.matcher(entry.getValue()).matches()) {
                throw unprocessable(
                        field + ErrorMessages.MUST_CONTAIN_ENVIRONMENT_VARIABLE_REFERENCES);
            }
        }
    }

    /** 处理 distinctIds 对应的业务逻辑。 */
    private List<String> distinctIds(List<String> values, String field) {
        if (values == null) {
            return List.of();
        }
        requireUniqueNonBlank(values, field);
        return List.copyOf(values);
    }

    /** 检查业务前置条件，不满足时抛出统一异常。 */
    private void requireUniqueNonBlank(List<String> values, String field) {
        if (values.stream().anyMatch(value -> value == null || value.isBlank())) {
            throw unprocessable(field + ErrorMessages.CANNOT_CONTAIN_EMPTY_VALUES);
        }
        if (new LinkedHashSet<>(values).size() != values.size()) {
            throw unprocessable(field + ErrorMessages.CANNOT_CONTAIN_DUPLICATE_VALUES);
        }
    }

    /** 处理 unprocessable 对应的业务逻辑。 */
    private ApiRequestException unprocessable(Object detail) {
        return new ApiRequestException(HttpStatus.UNPROCESSABLE_ENTITY, detail);
    }

    /** 处理 conflict 对应的业务逻辑。 */
    private ApiRequestException conflict(String detail, RuntimeException cause) {
        ApiRequestException exception = new ApiRequestException(HttpStatus.CONFLICT, detail);
        exception.initCause(cause);
        return exception;
    }

    /** ValidatedBindings 类型，封装当前模块的数据与行为。 */
    private record ValidatedBindings(
            List<SkillVersionBinding> versions, List<McpServerBinding> servers) {}
}
