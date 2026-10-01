package com.agentscope.platform.api.dto;

import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import java.util.List;

public final class AgentRequests {

    private AgentRequests() {
    }

    public interface AgentConfigurationInput {

        String name();

        String description();

        String systemPrompt();

        String modelName();

        Double temperature();

        Integer maxIterations();

        String orchestratorSkillVersionId();

        List<String> capabilitySkillVersionIds();

        List<String> mcpServerIds();
    }

    public record AgentCreateRequest(
            @NotBlank @Size(max = 128) String name,
            @Size(max = 500) String description,
            @NotBlank String systemPrompt,
            @Size(max = 128) String modelName,
            @DecimalMin("0.0") @DecimalMax("2.0") Double temperature,
            @Min(1) @Max(100) Integer maxIterations,
            String orchestratorSkillVersionId,
            List<String> capabilitySkillVersionIds,
            List<String> skillVersionIds,
            List<String> mcpServerIds) implements AgentConfigurationInput {

        public AgentCreateRequest {
            description = description == null ? "" : description;
            modelName = modelName == null ? "deepseek-chat" : modelName;
            maxIterations = maxIterations == null ? 10 : maxIterations;
            capabilitySkillVersionIds = immutable(capabilitySkillVersionIds);
            skillVersionIds = immutable(skillVersionIds);
            mcpServerIds = immutable(mcpServerIds);
        }

        public List<String> effectiveCapabilitySkillVersionIds() {
            return capabilitySkillVersionIds.isEmpty()
                    ? skillVersionIds : capabilitySkillVersionIds;
        }
    }

    public record AgentUpdateRequest(
            @NotBlank @Size(max = 128) String name,
            @Size(max = 500) String description,
            @NotBlank String systemPrompt,
            @Size(max = 128) String modelName,
            @DecimalMin("0.0") @DecimalMax("2.0") Double temperature,
            @Min(1) @Max(100) Integer maxIterations,
            String orchestratorSkillVersionId,
            List<String> capabilitySkillVersionIds,
            List<String> mcpServerIds) implements AgentConfigurationInput {

        public AgentUpdateRequest {
            description = description == null ? "" : description;
            modelName = modelName == null ? "deepseek-chat" : modelName;
            maxIterations = maxIterations == null ? 10 : maxIterations;
            capabilitySkillVersionIds = immutable(capabilitySkillVersionIds);
            mcpServerIds = immutable(mcpServerIds);
        }
    }

    public record AgentBindingUpdateRequest(
            String orchestratorSkillVersionId,
            List<String> capabilitySkillVersionIds,
            List<String> mcpServerIds) {

        public AgentBindingUpdateRequest {
            capabilitySkillVersionIds = immutable(capabilitySkillVersionIds);
            mcpServerIds = immutable(mcpServerIds);
        }
    }

    private static List<String> immutable(List<String> values) {
        return values == null ? List.of() : List.copyOf(values);
    }
}
