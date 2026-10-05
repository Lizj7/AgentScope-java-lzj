package com.agentscope.platform.api.dto;

import com.fasterxml.jackson.databind.JsonNode;
import java.time.LocalDateTime;
import java.util.List;

public final class SessionViews {

    private SessionViews() {
    }

    public record AgentSessionView(
            String id,
            String agentId,
            String title,
            String status,
            String currentStage,
            String inputText,
            String outputText,
            LocalDateTime startedAt,
            LocalDateTime finishedAt,
            LocalDateTime createdAt,
            LocalDateTime updatedAt,
            String lastRunError,
            HumanInteractionView pendingInteraction,
            List<AgentMessageView> messages,
            List<AgentStageResultView> stageResults,
            List<RunEventView> events,
            String modelName) {
    }

    public record RunEventView(
            String id,
            String runId,
            int sequenceNo,
            String eventType,
            JsonNode payloadJson,
            LocalDateTime createdAt) {
    }

    public record HumanInteractionView(
            String id,
            String sessionId,
            String runId,
            String status,
            JsonNode requestJson,
            JsonNode responseJson,
            LocalDateTime createdAt,
            LocalDateTime respondedAt) {
    }

    public record AgentMessageView(
            String id,
            int sequenceNo,
            String role,
            String content,
            JsonNode metadataJson,
            LocalDateTime createdAt) {
    }

    public record AgentStageResultView(
            String id,
            String runId,
            int sequenceNo,
            String stageCode,
            String stageName,
            String status,
            String summary,
            String contentMarkdown,
            JsonNode dataJson,
            LocalDateTime createdAt) {
    }
}
