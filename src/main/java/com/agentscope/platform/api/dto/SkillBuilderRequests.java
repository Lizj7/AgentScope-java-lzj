package com.agentscope.platform.api.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import java.util.List;

public final class SkillBuilderRequests {

    private SkillBuilderRequests() {
    }

    public record SkillBuilderCreateRequest(
            @NotBlank @Size(max = 20_000) String initialMessage) {
    }

    public record SkillBuilderMessageRequest(
            @NotBlank @Size(max = 20_000) String content) {
    }

    public record SkillBuilderDraftRequest(
            @NotBlank
            @Size(min = 2, max = 128)
            @Pattern(regexp = "[a-z0-9][a-z0-9-]*")
            String suggestedName,
            @NotBlank @Size(max = 160) String suggestedDisplayName,
            @NotBlank @Size(max = 2000) String suggestedDescription,
            @NotBlank @Pattern(regexp = "orchestrator|capability") String suggestedSkillType,
            @NotBlank @Size(max = 200_000) String draftMarkdown) {
    }

    public record SkillBuilderAssetRequest(
            @NotBlank @Pattern(regexp = "script|reference|asset") String resourceType,
            @NotBlank @Size(max = 500) String relativePath,
            @Size(max = 1_048_576) String content,
            @NotBlank @Size(max = 120) String mediaType) {

        public SkillBuilderAssetRequest {
            content = content == null ? "" : content;
            mediaType = mediaType == null ? "text/plain" : mediaType;
        }
    }

    public record SkillBuilderPublishRequest(
            @NotBlank
            @Size(min = 2, max = 128)
            @Pattern(regexp = "[a-z0-9][a-z0-9-]*")
            String name,
            @NotBlank @Size(max = 160) String displayName,
            @NotBlank @Size(max = 2000) String description,
            @NotBlank @Pattern(regexp = "orchestrator|capability") String skillType,
            @NotBlank @Size(max = 200_000) String markdown,
            List<String> mcpServerIds) {

        public SkillBuilderPublishRequest {
            mcpServerIds = mcpServerIds == null ? List.of() : List.copyOf(mcpServerIds);
        }
    }
}
