package com.agentscope.platform.runtime;

import io.agentscope.core.message.TextBlock;
import io.agentscope.core.message.ToolResultBlock;
import io.agentscope.core.message.ToolResultState;
import io.agentscope.core.permission.PermissionContextState;
import io.agentscope.core.permission.PermissionDecision;
import io.agentscope.core.skill.AgentSkill;
import io.agentscope.core.tool.ToolBase;
import io.agentscope.core.tool.ToolCallParam;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;
import reactor.core.publisher.Mono;

/** Loads only SKILL content pinned to the current runtime session. */
public final class LoadPinnedSkillTool extends ToolBase {

    public static final String TOOL_NAME = "load_skill_through_path";

    private static final String SKILL_DOCUMENT = "SKILL.md";

    private final SessionPinnedSkillRepository skillRepository;

    public LoadPinnedSkillTool(SessionPinnedSkillRepository skillRepository) {
        super(ToolBase.builder()
                .name(TOOL_NAME)
                .description("Load a published SKILL or one of its resources from the current "
                        + "session's immutable binding snapshot. The skillId may be the displayed "
                        + "SDK skill ID or the stable SKILL name.")
                .inputSchema(Map.of(
                        "type", "object",
                        "properties", Map.of(
                                "skillId", Map.of(
                                        "type", "string",
                                        "description", "Displayed skill ID or stable SKILL name"),
                                "path", Map.of(
                                        "type", "string",
                                        "description", "SKILL.md or an exact relative resource path")),
                        "required", List.of("skillId", "path")))
                .readOnly(true)
                .concurrencySafe(true));
        this.skillRepository = skillRepository;
    }

    @Override
    public Mono<ToolResultBlock> callAsync(ToolCallParam parameter) {
        String requestedId = stringValue(parameter.getInput().get("skillId"));
        String requestedPath = stringValue(parameter.getInput().get("path"));
        if (requestedId == null || requestedId.isBlank()) {
            return Mono.just(error(parameter, "Missing or empty required parameter: skillId"));
        }
        String safePath;
        try {
            safePath = normalizePath(requestedPath);
        } catch (IllegalArgumentException exception) {
            return Mono.just(error(parameter, exception.getMessage()));
        }
        AgentSkill skill = skillRepository.getAllSkills(parameter.getRuntimeContext()).stream()
                .filter(candidate -> requestedId.equals(candidate.getSkillId())
                        || requestedId.equals(candidate.getName()))
                .findFirst()
                .orElse(null);
        if (skill == null) {
            return Mono.just(error(parameter, "Skill not found in the session snapshot: " + requestedId));
        }
        String content = SKILL_DOCUMENT.equals(safePath)
                ? skill.getSkillContent()
                : skill.getResource(safePath);
        if (content == null) {
            return Mono.just(error(parameter, "Resource not found in pinned SKILL '"
                    + skill.getName() + "': " + safePath));
        }
        String output = "Loaded immutable session SKILL: " + skill.getName()
                + "\nResource path: " + safePath + "\n\n" + content;
        return Mono.just(ToolResultBlock.builder()
                .id(parameter.getToolUseBlock().getId())
                .name(getName())
                .output(TextBlock.builder().text(output).build())
                .state(ToolResultState.SUCCESS)
                .build());
    }

    @Override
    public Mono<PermissionDecision> checkPermissions(
            Map<String, Object> input,
            PermissionContextState permissionContext) {
        return Mono.just(PermissionDecision.allow("Pinned SKILL content is read-only."));
    }

    private String normalizePath(String value) {
        if (value == null || value.isBlank()) {
            throw new IllegalArgumentException("Missing or empty required parameter: path");
        }
        if (value.contains("\\")) {
            throw new IllegalArgumentException("SKILL resource path must use forward slashes");
        }
        Path path = Path.of(value);
        if (path.isAbsolute()) {
            throw new IllegalArgumentException("SKILL resource path must be relative");
        }
        String normalized = path.normalize().toString();
        if (normalized.equals(".")
                || normalized.equals("..")
                || normalized.startsWith("../")) {
            throw new IllegalArgumentException("SKILL resource path escapes the package root");
        }
        return normalized;
    }

    private String stringValue(Object value) {
        return value == null ? null : String.valueOf(value);
    }

    private ToolResultBlock error(ToolCallParam parameter, String message) {
        return ToolResultBlock.error(message)
                .withIdAndName(parameter.getToolUseBlock().getId(), getName());
    }
}
