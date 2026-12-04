package com.agentscope.platform.persistence.repository;

import com.agentscope.platform.common.constant.ChatLimits;
import com.agentscope.platform.common.constant.ErrorMessages;
import com.agentscope.platform.common.constant.MessageRoles;
import com.agentscope.platform.common.constant.RecordStatus;
import com.agentscope.platform.common.exception.ApiRequestException;
import com.agentscope.platform.common.exception.ResourceNotFoundException;
import com.agentscope.platform.dto.ChatDtos.ChatMessageRequest;
import com.agentscope.platform.persistence.entity.JngChatConversationEntity;
import com.agentscope.platform.persistence.mapper.JngChatConversationMapper;
import com.agentscope.platform.persistence.mapper.JngChatMessageMapper;
import com.agentscope.platform.persistence.support.QueryParameters;

import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/** ChatRepository 持久层聚合适配器，协调 Mapper 结果与业务对象转换。 */
@Repository
@lombok.RequiredArgsConstructor
public class ChatRepository {

    private final JngChatConversationMapper jngChatConversationMapper;

    private final JngChatMessageMapper jngChatMessageMapper;

    /** 创建业务对象并返回处理结果。 */
    public String create(String model) {
        String id = UUID.randomUUID().toString();
        jngChatConversationMapper.insertConversation(Map.of("id", id, "model", model));
        return id;
    }

    /** 处理 list 对应的业务逻辑。 */
    public List<Conversation> list() {
        return jngChatConversationMapper.listConversations(Map.of()).stream()
                .map(rs -> conversation(rs))
                .toList();
    }

    /** 查询并返回匹配的业务数据。 */
    public Conversation find(String id, boolean lock) {
        return jngChatConversationMapper.findConversation(Map.of("id", id, "lock", lock)).stream()
                .map(rs -> conversation(rs))
                .toList()
                .stream()
                .findFirst()
                .orElseThrow(
                        () ->
                                new ResourceNotFoundException(
                                        ErrorMessages.CHAT_CONVERSATION_NOT_FOUND));
    }

    /** 处理 messages 对应的业务逻辑。 */
    public List<Message> messages(String id) {
        return jngChatMessageMapper.listMessages(Map.of("id", id)).stream()
                .map(
                        rs ->
                                new Message(
                                        rs.getId(),
                                        rs.getSequenceNo(),
                                        rs.getRole(),
                                        rs.getContent(),
                                        rs.getRequestId(),
                                        rs.getAgentId(),
                                        rs.getTaskSessionId(),
                                        rs.getModelName(),
                                        rs.getStatus(),
                                        rs.getErrorMessage(),
                                        rs.getCreatedAt()))
                .toList();
    }

    /** 处理 expire 对应的业务逻辑。 */
    public void expire(Conversation conversation) {
        if (conversation.activeRequestId() != null
                && conversation
                        .activeSince()
                        .isBefore(now().minusMinutes(ChatLimits.ACTIVE_REQUEST_EXPIRY_MINUTES))) {
            fail(conversation.id(), conversation.activeRequestId(), "回复生成已中断，请重试此消息。");
        }
    }

    /** 检查业务前置条件，不满足时抛出统一异常。 */
    public void requireIdle(Conversation conversation) {
        if (conversation.activeRequestId() != null) {
            throw new ApiRequestException(HttpStatus.CONFLICT, "当前对话正在生成回复，请等待完成。");
        }
    }

    /** 处理 begin 对应的业务逻辑。 */
    public void begin(String id, ChatMessageRequest request, String model, boolean retry) {
        if (retry) {
            jngChatMessageMapper.retryUserMessage(Map.of("id", id, "request", request.requestId()));
            jngChatMessageMapper.retryAssistantMessage(
                    Map.of("id", id, "request", request.requestId()));
        } else {
            int sequence = messages(id).stream().mapToInt(Message::sequenceNo).max().orElse(0) + 1;
            insert(
                    id,
                    sequence,
                    MessageRoles.USER,
                    request.content(),
                    request,
                    model,
                    RecordStatus.PENDING,
                    null);
        }
        String title = request.content().strip().replaceAll("[\\r\\n]+", " ");
        jngChatConversationMapper.reserveConversation(
                new QueryParameters("id", id)
                        .addValue("request", request.requestId())
                        .addValue("model", model)
                        .addValue("now", now())
                        .addValue(
                                "title",
                                title.substring(
                                        0, Math.min(ChatLimits.MAX_TITLE_LENGTH, title.length()))));
    }

    /** 处理 finish 对应的业务逻辑。 */
    public void finish(
            String id,
            ChatMessageRequest request,
            String model,
            String output,
            String summary,
            int summaryThrough,
            String taskId) {
        Conversation conversation = find(id, true);
        if (!request.requestId().equals(conversation.activeRequestId())) {
            throw new ApiRequestException(HttpStatus.CONFLICT, "该生成请求已过期，请刷新对话。");
        }
        int updated =
                jngChatMessageMapper.finishAssistantMessage(
                        new QueryParameters("id", id)
                                .addValue("request", request.requestId())
                                .addValue("output", output)
                                .addValue("task", taskId));
        if (updated == 0) {
            int sequence = messages(id).stream().mapToInt(Message::sequenceNo).max().orElse(0) + 1;
            insert(
                    id,
                    sequence,
                    MessageRoles.ASSISTANT,
                    output,
                    request,
                    model,
                    RecordStatus.SUCCEEDED,
                    taskId);
        }
        jngChatMessageMapper.finishUserMessage(Map.of("id", id, "request", request.requestId()));
        jngChatConversationMapper.releaseConversation(
                new QueryParameters("id", id)
                        .addValue("summary", summary)
                        .addValue("through", summaryThrough));
    }

    /** 处理 fail 对应的业务逻辑。 */
    public void fail(String id, String requestId, String error) {
        Conversation conversation = find(id, true);
        if (!requestId.equals(conversation.activeRequestId())) {
            return;
        }
        jngChatMessageMapper.failMessages(Map.of("id", id, "request", requestId, "error", error));
        jngChatConversationMapper.releaseFailedConversation(Map.of("id", id));
    }

    /** 处理 savePartial 对应的业务逻辑。 */
    public void savePartial(String id, ChatMessageRequest request, String model, String output) {
        Conversation conversation = find(id, true);
        if (!request.requestId().equals(conversation.activeRequestId())) {
            return;
        }
        int updated =
                jngChatMessageMapper.savePartialMessage(
                        Map.of("id", id, "request", request.requestId(), "output", output));
        if (updated == 0) {
            int sequence = messages(id).stream().mapToInt(Message::sequenceNo).max().orElse(0) + 1;
            insert(
                    id,
                    sequence,
                    MessageRoles.ASSISTANT,
                    output,
                    request,
                    model,
                    RecordStatus.PENDING,
                    null);
        }
    }

    /** 更新目标记录的业务状态。 */
    public void updateTaskResult(String id, Message message, String output) {
        if (output.equals(message.content())) {
            return;
        }
        jngChatMessageMapper.updateTaskMessage(Map.of("id", message.id(), "output", output));
        // A task may finish after its placeholder was summarized. Rebuild from the persisted
        // history.
        jngChatConversationMapper.invalidateSummary(
                Map.of("id", id, "sequence", message.sequenceNo()));
    }

    /** 写入业务记录并保留历史数据。 */
    private void insert(
            String id,
            int sequence,
            String role,
            String content,
            ChatMessageRequest request,
            String model,
            String status,
            String taskId) {
        jngChatMessageMapper.insertMessage(
                new QueryParameters("id", UUID.randomUUID().toString())
                        .addValue("conversation", id)
                        .addValue("sequence", sequence)
                        .addValue("role", role)
                        .addValue("content", content)
                        .addValue("request", request.requestId())
                        .addValue("agent", request.agentId())
                        .addValue("task", taskId)
                        .addValue("model", model)
                        .addValue("status", status));
    }

    /** 处理 conversation 对应的业务逻辑。 */
    private Conversation conversation(JngChatConversationEntity rs) {
        return new Conversation(
                rs.getId(),
                rs.getTitle(),
                rs.getModelName(),
                rs.getSummaryText(),
                rs.getSummaryThrough(),
                rs.getActiveRequestId(),
                rs.getActiveSince(),
                rs.getCreatedAt(),
                rs.getUpdatedAt());
    }

    /** 处理 now 对应的业务逻辑。 */
    private LocalDateTime now() {
        return LocalDateTime.now(ZoneOffset.UTC);
    }

    /** Conversation 类型，封装当前模块的数据与行为。 */
    public record Conversation(
            String id,
            String title,
            String modelName,
            String summary,
            int summaryThrough,
            String activeRequestId,
            LocalDateTime activeSince,
            LocalDateTime createdAt,
            LocalDateTime updatedAt) {}

    /** Message 类型，封装当前模块的数据与行为。 */
    public record Message(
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
            LocalDateTime createdAt) {}
}
