package com.agentscope.platform.api.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import java.util.List;

public final class SkillRequests {

    private SkillRequests() {
    }

    public record SkillCreateRequest(
            @NotBlank
            @Size(min = 2, max = 128)
            @Pattern(regexp = "[a-z0-9][a-z0-9_-]*")
            String name,
            @NotBlank @Size(max = 160) String displayName,
            @NotBlank @Size(max = 2000) String description,
            @Pattern(regexp = "orchestrator|capability") String skillType,
            @NotBlank String markdown,
            boolean publish,
            List<String> mcpServerIds) {

        public SkillCreateRequest {
            skillType = skillType == null ? "capability" : skillType;
            mcpServerIds = mcpServerIds == null ? List.of() : List.copyOf(mcpServerIds);
        }
    }

    public record SkillVersionCreateRequest(
            @NotBlank String markdown,
            @Size(max = 500) String changeNote,
            boolean publish,
            List<String> mcpServerIds) {

        public SkillVersionCreateRequest {
            changeNote = changeNote == null ? "" : changeNote;
            mcpServerIds = mcpServerIds == null ? null : List.copyOf(mcpServerIds);
        }
    }
}
