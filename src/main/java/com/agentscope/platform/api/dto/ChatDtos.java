package com.agentscope.platform.api.dto;

import com.agentscope.platform.api.dto.SessionViews.AgentSessionView;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import java.time.LocalDateTime;
import java.util.List;

public final class ChatDtos {

    private ChatDtos() {
    }

    public record CreateConversationRequest(@Size(max = 128) String modelName) {
    }

    public record ChatMessageRequest(
            @NotBlank @Pattern(regexp = "[a-fA-F0-9-]{36}") String requestId,
            @NotBlank @Size(max = 12000) String content,
            @Size(max = 36) String agentId,
            @Size(max = 128) String modelName) {
    }

    public record ConversationView(
            String id, String title, String modelName, String status,
            LocalDateTime createdAt, LocalDateTime updatedAt, List<ChatMessageView> messages) {
    }

    public record ChatMessageView(
            String id, int sequenceNo, String role, String content, String requestId,
            String agentId, String taskSessionId, String modelName, String status, String errorMessage,
            LocalDateTime createdAt, AgentSessionView task) {
    }
}
