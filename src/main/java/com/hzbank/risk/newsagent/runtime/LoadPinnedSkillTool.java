package com.hzbank.risk.newsagent.runtime;

import com.hzbank.risk.newsagent.common.platform.constant.ErrorMessages;

import com.hzbank.risk.newsagent.service.sandbox.opensandbox.SandboxWorkspacePathResolver;
import io.agentscope.core.message.TextBlock;
import io.agentscope.core.message.ToolResultBlock;
import io.agentscope.core.message.ToolResultState;
import io.agentscope.core.permission.PermissionContextState;
import io.agentscope.core.permission.PermissionDecision;
import io.agentscope.core.skill.AgentSkill;
import io.agentscope.core.tool.ToolBase;
import io.agentscope.core.tool.ToolCallParam;

import reactor.core.publisher.Mono;

import java.nio.file.Path;
import java.util.List;
import java.util.Map;

/** 仅加载当前会话绑定的不可变 SKILL 快照。 */
public final class LoadPinnedSkillTool extends ToolBase {

    public static final String TOOL_NAME = "load_skill_through_path";

    private static final String SKILL_DOCUMENT = "SKILL.md";

    private final SessionPinnedSkillRepository skillRepository;

    private final String sandboxWorkspaceRoot;

    /** 非沙箱调用保持原文。 */
    public LoadPinnedSkillTool(SessionPinnedSkillRepository skillRepository) {
        this(skillRepository, null);
    }

    /** 仅为沙箱会话渲染模型可见的工作根。 */
    public LoadPinnedSkillTool(SessionPinnedSkillRepository skillRepository, String sandboxWorkspaceRoot) {
        super(
                ToolBase.builder()
                        .name(TOOL_NAME)
                        .description(
                                "Load a published SKILL or one of its resources from the current"
                                    + " session's immutable binding snapshot. The skillId may be"
                                    + " the displayed SDK skill ID or the stable SKILL name.")
                        .inputSchema(
                                Map.of(
                                        "type", "object",
                                        "properties",
                                                Map.of(
                                                        "skillId",
                                                                Map.of(
                                                                        "type",
                                                                        "string",
                                                                        "description",
                                                                        "Displayed skill ID"
                                                                                + " or stable"
                                                                                + " SKILL"
                                                                                + " name"),
                                                        "path",
                                                                Map.of(
                                                                        "type",
                                                                        "string",
                                                                        "description",
                                                                        "SKILL.md or an"
                                                                                + " exact"
                                                                                + " relative"
                                                                                + " resource"
                                                                                + " path")),
                                        "required", List.of("skillId", "path")))
                        .readOnly(true)
                        .concurrencySafe(true));
        this.skillRepository = skillRepository;
        this.sandboxWorkspaceRoot = sandboxWorkspaceRoot;
    }

    /** 【响应式异步工具调用 | 返回 Mono】按会话快照加载已绑定的 SKILL 正文或资源文件。 */
    @Override
    public Mono<ToolResultBlock> callAsync(ToolCallParam parameter) {
        String requestedId = stringValue(parameter.getInput().get("skillId"));
        String requestedPath = stringValue(parameter.getInput().get("path"));
        if (requestedId == null || requestedId.isBlank()) {
            return Mono.just(error(parameter, ErrorMessages.SKILL_ID_REQUIRED));
        }
        String safePath;
        try {
            safePath = normalizePath(requestedPath);
        } catch (IllegalArgumentException exception) {
            return Mono.just(error(parameter, exception.getMessage()));
        }
        AgentSkill skill =
                skillRepository.getAllSkills(parameter.getRuntimeContext()).stream()
                        .filter(
                                candidate ->
                                        requestedId.equals(candidate.getSkillId())
                                                || requestedId.equals(candidate.getName()))
                        .findFirst()
                        .orElse(null);
        if (skill == null) {
            return Mono.just(error(parameter, ErrorMessages.PINNED_SKILL_NOT_FOUND + requestedId));
        }
        String content =
                SKILL_DOCUMENT.equals(safePath)
                        ? skill.getSkillContent()
                        : skill.getResource(safePath);
        if (content == null) {
            return Mono.just(
                    error(
                            parameter,
                            ErrorMessages.PINNED_RESOURCE_NOT_FOUND
                                    + skill.getName()
                                    + "': "
                                    + safePath));
        }
        if (sandboxWorkspaceRoot != null && SKILL_DOCUMENT.equals(safePath)) {
            content = SandboxWorkspacePathResolver.renderSkillMarkdown(content, sandboxWorkspaceRoot);
        }
        String output =
                "Loaded immutable session SKILL: "
                        + skill.getName()
                        + "\nResource path: "
                        + safePath
                        + "\n\n"
                        + content;
        return Mono.just(
                ToolResultBlock.builder()
                        .id(parameter.getToolUseBlock().getId())
                        .name(getName())
                        .output(TextBlock.builder().text(output).build())
                        .state(ToolResultState.SUCCESS)
                        .build());
    }

    /** 【响应式异步权限校验 | 返回 Mono】已绑定 SKILL 为只读快照，默认放行。 */
    @Override
    public Mono<PermissionDecision> checkPermissions(
            Map<String, Object> input, PermissionContextState permissionContext) {
        return Mono.just(PermissionDecision.allow("Pinned SKILL content is read-only."));
    }

    /** 归一化输入数据，保持接口与内部模型一致。 */
    private String normalizePath(String value) {
        if (value == null || value.isBlank()) {
            throw new IllegalArgumentException(
                    ErrorMessages.MISSING_OR_EMPTY_REQUIRED_PARAMETER_PATH);
        }
        if (value.contains("\\")) {
            throw new IllegalArgumentException(
                    ErrorMessages.SKILL_RESOURCE_PATH_MUST_USE_FORWARD_SLASHES);
        }
        Path path = Path.of(value);
        if (path.isAbsolute()) {
            throw new IllegalArgumentException(ErrorMessages.SKILL_RESOURCE_PATH_MUST_BE_RELATIVE);
        }
        String normalized = path.normalize().toString();
        if (normalized.equals(".") || normalized.equals("..") || normalized.startsWith("../")) {
            throw new IllegalArgumentException(
                    ErrorMessages.SKILL_RESOURCE_PATH_ESCAPES_THE_PACKAGE_ROOT);
        }
        return normalized;
    }

    /** 处理 stringValue 对应的业务逻辑。 */
    private String stringValue(Object value) {
        return value == null ? null : String.valueOf(value);
    }

    /** 处理 error 对应的业务逻辑。 */
    private ToolResultBlock error(ToolCallParam parameter, String message) {
        return ToolResultBlock.error(message)
                .withIdAndName(parameter.getToolUseBlock().getId(), getName());
    }
}
