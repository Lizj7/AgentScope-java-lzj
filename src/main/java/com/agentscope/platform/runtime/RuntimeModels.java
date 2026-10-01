package com.agentscope.platform.runtime;

import com.fasterxml.jackson.databind.JsonNode;
import java.util.List;
import java.util.Map;

public final class RuntimeModels {

    private RuntimeModels() {
    }

    public record AgentDefinition(
            String id,
            String name,
            String systemPrompt,
            String modelName,
            Double temperature,
            int maxIterations,
            List<SkillPackage> skills,
            List<McpBinding> mcps) {
    }

    public record SkillPackage(
            String skillId,
            String versionId,
            int versionNo,
            String name,
            String description,
            String role,
            String markdown,
            String versionChecksum,
            List<SkillAsset> assets) {
    }

    public record SkillAsset(String relativePath, String content, String checksum) {
    }

    public record McpBinding(
            String serverId,
            String name,
            String transport,
            String command,
            List<String> arguments,
            String url,
            String workingDirectory,
            Map<String, String> environmentReferences,
            Map<String, String> headerEnvironmentReferences,
            List<String> enabledTools,
            double timeoutSeconds) {
    }

    public record RuntimeCheckpoint(
            String sessionId,
            String runId,
            String agentId,
            String inputText,
            JsonNode agentState,
            JsonNode workflowSpec,
            JsonNode workflowState,
            JsonNode bindingSnapshot,
            ExternalResult externalResult) {
    }

    public record ExternalResult(
            String interactionId,
            String replyId,
            String toolCallId,
            String toolName,
            JsonNode response,
            JsonNode checkpointState,
            JsonNode checkpointWorkflowState,
            String checkpointCurrentStage) {
    }

    public record PendingInteraction(
            String replyId,
            String toolCallId,
            String toolName,
            Map<String, Object> request) {
    }

    public record PlatformEvent(String type, Map<String, Object> payload) {
    }

    public record RuntimeResult(
            String status,
            String outputText,
            JsonNode stateJson,
            JsonNode workflowStateJson,
            String currentStage,
            PendingInteraction pendingInteraction,
            String errorMessage,
            List<PlatformEvent> events) {
    }
}
