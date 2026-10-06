package com.agentscope.platform.persistence;

import com.agentscope.platform.api.ApiRequestException;
import com.agentscope.platform.api.ResourceNotFoundException;
import com.agentscope.platform.api.dto.ChatDtos.ChatMessageRequest;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.stereotype.Repository;

@Repository
public class ChatRepository {

    private final NamedParameterJdbcTemplate jdbc;

    public ChatRepository(NamedParameterJdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    public String create(String model) {
        String id = UUID.randomUUID().toString();
        jdbc.update("""
                INSERT INTO jng_chat_conversation (id, title, model_name)
                VALUES (:id, '新对话', :model)
                """, Map.of("id", id, "model", model));
        return id;
    }

    public List<Conversation> list() {
        return jdbc.query("SELECT * FROM jng_chat_conversation ORDER BY updated_at DESC, id DESC LIMIT 100",
                Map.of(), (rs, index) -> conversation(rs));
    }

    public Conversation find(String id, boolean lock) {
        return jdbc.query("SELECT * FROM jng_chat_conversation WHERE id = :id" + (lock ? " FOR UPDATE" : ""),
                Map.of("id", id), (rs, index) -> conversation(rs)).stream().findFirst()
                .orElseThrow(() -> new ResourceNotFoundException("Chat conversation not found"));
    }

    public List<Message> messages(String id) {
        return jdbc.query("SELECT * FROM jng_chat_message WHERE conversation_id = :id ORDER BY sequence_no",
                Map.of("id", id), (rs, index) -> new Message(
                        rs.getString("id"), rs.getInt("sequence_no"), rs.getString("role"), rs.getString("content"),
                        rs.getString("request_id"), rs.getString("agent_id"), rs.getString("task_session_id"),
                        rs.getString("model_name"), rs.getString("status"), rs.getString("error_message"),
                        rs.getTimestamp("created_at").toLocalDateTime()));
    }

    public void expire(Conversation conversation) {
        if (conversation.activeRequestId() != null && conversation.activeSince().isBefore(now().minusMinutes(5))) {
            fail(conversation.id(), conversation.activeRequestId(), "回复生成已中断，请重试此消息。");
        }
    }

    public void requireIdle(Conversation conversation) {
        if (conversation.activeRequestId() != null) {
            throw new ApiRequestException(HttpStatus.CONFLICT, "当前对话正在生成回复，请等待完成。");
        }
    }

    public void begin(String id, ChatMessageRequest request, String model, boolean retry) {
        if (retry) {
            jdbc.update("""
                    UPDATE jng_chat_message SET status = 'pending', error_message = NULL
                    WHERE conversation_id = :id AND request_id = :request AND role = 'user'
                    """, Map.of("id", id, "request", request.requestId()));
            jdbc.update("""
                    UPDATE jng_chat_message SET status = 'pending', content = '', error_message = NULL
                    WHERE conversation_id = :id AND request_id = :request AND role = 'assistant'
                    """, Map.of("id", id, "request", request.requestId()));
        } else {
            int sequence = messages(id).stream().mapToInt(Message::sequenceNo).max().orElse(0) + 1;
            insert(id, sequence, "user", request.content(), request, model, "pending", null);
        }
        String title = request.content().strip().replaceAll("[\\r\\n]+", " ");
        jdbc.update("""
                UPDATE jng_chat_conversation SET active_request_id = :request, active_since = :now,
                    model_name = :model, title = CASE WHEN title = '新对话' THEN :title ELSE title END,
                    updated_at = CURRENT_TIMESTAMP WHERE id = :id
                """, new MapSqlParameterSource("id", id).addValue("request", request.requestId())
                .addValue("model", model).addValue("now", now())
                .addValue("title", title.substring(0, Math.min(120, title.length()))));
    }

    public void finish(String id, ChatMessageRequest request, String model, String output,
            String summary, int summaryThrough, String taskId) {
        Conversation conversation = find(id, true);
        if (!request.requestId().equals(conversation.activeRequestId())) {
            throw new ApiRequestException(HttpStatus.CONFLICT, "该生成请求已过期，请刷新对话。");
        }
        int updated = jdbc.update("""
                UPDATE jng_chat_message SET content = :output, status = 'succeeded', error_message = NULL
                WHERE conversation_id = :id AND request_id = :request AND role = 'assistant'
                """, Map.of("id", id, "request", request.requestId(), "output", output));
        if (updated == 0) {
            int sequence = messages(id).stream().mapToInt(Message::sequenceNo).max().orElse(0) + 1;
            insert(id, sequence, "assistant", output, request, model, "succeeded", taskId);
        }
        jdbc.update("""
                UPDATE jng_chat_message SET status = 'succeeded', error_message = NULL
                WHERE conversation_id = :id AND request_id = :request AND role = 'user'
                """, Map.of("id", id, "request", request.requestId()));
        jdbc.update("""
                UPDATE jng_chat_conversation SET active_request_id = NULL, active_since = NULL,
                    summary_text = :summary, summary_through = :through, updated_at = CURRENT_TIMESTAMP
                WHERE id = :id
                """, new MapSqlParameterSource("id", id).addValue("summary", summary)
                .addValue("through", summaryThrough));
    }

    public void fail(String id, String requestId, String error) {
        Conversation conversation = find(id, true);
        if (!requestId.equals(conversation.activeRequestId())) {
            return;
        }
        jdbc.update("""
                UPDATE jng_chat_message SET status = 'failed', error_message = :error
                WHERE conversation_id = :id AND request_id = :request
                """, Map.of("id", id, "request", requestId, "error", error));
        jdbc.update("""
                UPDATE jng_chat_conversation SET active_request_id = NULL, active_since = NULL,
                    updated_at = CURRENT_TIMESTAMP WHERE id = :id
                """, Map.of("id", id));
    }

    public void savePartial(String id, ChatMessageRequest request, String model, String output) {
        Conversation conversation = find(id, true);
        if (!request.requestId().equals(conversation.activeRequestId())) {
            return;
        }
        int updated = jdbc.update("""
                UPDATE jng_chat_message SET content = :output
                WHERE conversation_id = :id AND request_id = :request AND role = 'assistant' AND status = 'pending'
                """, Map.of("id", id, "request", request.requestId(), "output", output));
        if (updated == 0) {
            int sequence = messages(id).stream().mapToInt(Message::sequenceNo).max().orElse(0) + 1;
            insert(id, sequence, "assistant", output, request, model, "pending", null);
        }
    }

    public void updateTaskResult(String id, Message message, String output) {
        if (output.equals(message.content())) {
            return;
        }
        jdbc.update("UPDATE jng_chat_message SET content = :output WHERE id = :id",
                Map.of("id", message.id(), "output", output));
        // A task may finish after its placeholder was summarized. Rebuild from the persisted history.
        jdbc.update("""
                UPDATE jng_chat_conversation SET
                    summary_text = CASE WHEN summary_through >= :sequence THEN NULL ELSE summary_text END,
                    summary_through = CASE WHEN summary_through >= :sequence THEN 0 ELSE summary_through END,
                    updated_at = CURRENT_TIMESTAMP WHERE id = :id
                """, Map.of("id", id, "sequence", message.sequenceNo()));
    }

    private void insert(String id, int sequence, String role, String content, ChatMessageRequest request,
            String model, String status, String taskId) {
        jdbc.update("""
                INSERT INTO jng_chat_message (id, conversation_id, sequence_no, role, content, request_id,
                    agent_id, task_session_id, model_name, status)
                VALUES (:id, :conversation, :sequence, :role, :content, :request, :agent, :task, :model, :status)
                """, new MapSqlParameterSource("id", UUID.randomUUID().toString()).addValue("conversation", id)
                .addValue("sequence", sequence).addValue("role", role).addValue("content", content)
                .addValue("request", request.requestId()).addValue("agent", request.agentId())
                .addValue("task", taskId).addValue("model", model).addValue("status", status));
    }

    private Conversation conversation(java.sql.ResultSet rs) throws java.sql.SQLException {
        return new Conversation(rs.getString("id"), rs.getString("title"), rs.getString("model_name"),
                rs.getString("summary_text"), rs.getInt("summary_through"), rs.getString("active_request_id"),
                rs.getTimestamp("active_since") == null ? null : rs.getTimestamp("active_since").toLocalDateTime(),
                rs.getTimestamp("created_at").toLocalDateTime(), rs.getTimestamp("updated_at").toLocalDateTime());
    }

    private LocalDateTime now() {
        return LocalDateTime.now(ZoneOffset.UTC);
    }

    public record Conversation(String id, String title, String modelName, String summary, int summaryThrough,
            String activeRequestId, LocalDateTime activeSince, LocalDateTime createdAt, LocalDateTime updatedAt) {
    }

    public record Message(String id, int sequenceNo, String role, String content, String requestId,
            String agentId, String taskSessionId, String modelName, String status, String errorMessage,
            LocalDateTime createdAt) {
    }
}
