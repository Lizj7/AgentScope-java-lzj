package com.agentscope.platform.skillbuilder;

import com.fasterxml.jackson.databind.JsonNode;
import java.util.List;

public final class SkillBuilderModels {

    private SkillBuilderModels() {
    }

    public record BuilderContext(
            String sessionId,
            String status,
            String suggestedName,
            String suggestedDisplayName,
            String suggestedDescription,
            String suggestedSkillType,
            String draftMarkdown,
            int readiness,
            List<String> missingInformation,
            JsonNode resourceStructure,
            List<BuilderMessage> messages,
            List<BuilderAsset> assets) {
    }

    public record BuilderMessage(String role, String content) {
    }

    public record BuilderAsset(
            String resourceType,
            String relativePath,
            String content,
            int sizeBytes) {
    }

    public record BuilderTurn(
            String assistantMessage,
            String draftMarkdown,
            String suggestedName,
            String suggestedDisplayName,
            String suggestedDescription,
            String suggestedSkillType,
            int readiness,
            List<String> missingInformation,
            JsonNode resourceStructure) {
    }
}
