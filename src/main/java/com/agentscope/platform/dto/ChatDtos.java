package com.agentscope.platform.dto;

import com.agentscope.platform.common.constant.ChatLimits;
import com.agentscope.platform.common.constant.ValidationLimits;
import com.agentscope.platform.dto.SessionViews.AgentSessionView;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

import java.time.LocalDateTime;
import java.util.List;

/** ChatDtos 类型，封装当前模块的数据与行为。 */
public final class ChatDtos {

    /** 创建业务对象并返回处理结果。 */
    private ChatDtos() {}

    /** CreateConversationRequest 类型，封装当前模块的数据与行为。 */
    public record CreateConversationRequest(
            @Size(max = ValidationLimits.MAX_NAME_LENGTH, message = "长度超出允许范围") String modelName) {}

    /** 聊天中可选的平台主智能体入口。 */
    public record ChatAgentOption(String id, String name, String description) {}

    /** ChatMessageRequest 类型，封装当前模块的数据与行为。 */
    public record ChatMessageRequest(
            @NotBlank(message = "不能为空") @Pattern(regexp = "[a-fA-F0-9-]{36}", message = "格式不正确")
                    String requestId,
            @NotBlank(message = "不能为空")
                    @Size(max = ChatLimits.MAX_MESSAGE_CHARACTERS, message = "长度超出允许范围")
                    String content,
            @Size(max = ValidationLimits.UUID_LENGTH, message = "长度超出允许范围") String agentId,
            @Size(max = ValidationLimits.MAX_NAME_LENGTH, message = "长度超出允许范围") String modelName) {}

    /** ConversationView 类型，封装当前模块的数据与行为。 */
    public record ConversationView(
            String id,
            String title,
            String modelName,
            String status,
            LocalDateTime createdAt,
            LocalDateTime updatedAt,
            List<ChatMessageView> messages) {}

    /** ChatMessageView 类型，封装当前模块的数据与行为。 */
    public record ChatMessageView(
            String id,
            int sequenceNo,
            String role,
            String content,
            String requestId,
            String agentId,
            String taskSessionId,
            String modelName,
            String status,
            String errorMessage,
            LocalDateTime createdAt,
            AgentSessionView task) {}
}
