package com.agentscope.platform.api.dto;

import java.time.LocalDateTime;
import java.util.List;

public final class AgentViews {

    private AgentViews() {
    }

    public record AgentView(
            String id,
            String name,
            String description,
            String systemPrompt,
            String modelProvider,
            String modelName,
            Double temperature,
            int maxIterations,
            String status,
            LocalDateTime createdAt,
            LocalDateTime updatedAt,
            List<AgentBindingView> bindings,
            List<AgentMcpBindingView> mcpBindings) {
    }

    public record AgentBindingView(
            String id,
            String skillId,
            String skillVersionId,
            boolean enabled,
            String bindingRole,
            String skillType,
            String skillName,
            String skillDisplayName,
            int versionNo) {
    }

    public record AgentMcpBindingView(
            String id,
            String mcpServerId,
            String mcpServerName,
            String mcpServerDisplayName,
            String transport,
            boolean enabled,
            List<String> toolAllowlist) {
    }
}
