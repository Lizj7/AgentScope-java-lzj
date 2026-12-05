package com.hzbank.risk.newsagent.runtime;

import com.hzbank.risk.newsagent.service.skillbuilder.SkillResourceSupport;
import com.fasterxml.jackson.databind.JsonNode;

import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Map;

/** RuntimeModels 类型，封装当前模块的数据与行为。 */
public final class RuntimeModels {

    /** 创建业务对象并返回处理结果。 */
    private RuntimeModels() {}

    /** AgentDefinition 类型，封装当前模块的数据与行为。 */
    public record AgentDefinition(
            String id,
            String name,
            String systemPrompt,
            String modelName,
            Double temperature,
            int maxIterations,
            List<SkillPackage> skills,
            List<McpBinding> mcps) {}

    /** SkillPackage 类型，封装当前模块的数据与行为。 */
    public record SkillPackage(
            String skillId,
            String versionId,
            int versionNo,
            String name,
            String description,
            String role,
            String markdown,
            String versionChecksum,
            List<SkillAsset> assets) {}

    /** SkillAsset 类型，封装当前模块的数据与行为。 */
    public record SkillAsset(String relativePath, byte[] bytes, String checksum, String mediaType) {
        /** 创建业务对象并返回处理结果。 */
        public SkillAsset {
            bytes = bytes.clone();
        }

        /** 创建业务对象并返回处理结果。 */
        public SkillAsset(String relativePath, String content, String checksum) {
            this(relativePath, content.getBytes(StandardCharsets.UTF_8), checksum, "text/plain");
        }

        /** 处理 bytes 对应的业务逻辑。 */
        @Override
        public byte[] bytes() {
            return bytes.clone();
        }

        /** 处理 content 对应的业务逻辑。 */
        public String content() {
            return SkillResourceSupport.preview(relativePath, mediaType, bytes);
        }
    }

    /** McpBinding 类型，封装当前模块的数据与行为。 */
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
            double timeoutSeconds) {}

    /** RuntimeCheckpoint 类型，封装当前模块的数据与行为。 */
    public record RuntimeCheckpoint(
            String sessionId,
            String runId,
            String agentId,
            String conversationId,
            String operNo,
            String inputText,
            JsonNode agentState,
            JsonNode workflowSpec,
            JsonNode workflowState,
            JsonNode bindingSnapshot,
            ExternalResult externalResult) {}

    /** ExternalResult 类型，封装当前模块的数据与行为。 */
    public record ExternalResult(
            String interactionId,
            String replyId,
            String toolCallId,
            String toolName,
            JsonNode response,
            JsonNode checkpointState,
            JsonNode checkpointWorkflowState,
            String checkpointCurrentStage) {}

    /** PendingInteraction 类型，封装当前模块的数据与行为。 */
    public record PendingInteraction(
            String replyId, String toolCallId, String toolName, Map<String, Object> request) {}

    /** PlatformEvent 类型，封装当前模块的数据与行为。 */
    public record PlatformEvent(String type, Map<String, Object> payload) {}

    /** RuntimeResult 类型，封装当前模块的数据与行为。 */
    public record RuntimeResult(
            String status,
            String outputText,
            JsonNode stateJson,
            JsonNode workflowStateJson,
            String currentStage,
            PendingInteraction pendingInteraction,
            String errorMessage,
            List<PlatformEvent> events) {}
}
