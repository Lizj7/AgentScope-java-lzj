package com.agentscope.platform.api;

import com.agentscope.platform.api.dto.ChatDtos.ChatMessageRequest;
import com.agentscope.platform.api.dto.ChatDtos.ConversationView;
import com.agentscope.platform.api.dto.ChatDtos.CreateConversationRequest;
import com.agentscope.platform.application.ChatService;
import com.fasterxml.jackson.databind.ObjectMapper;
import jakarta.validation.Valid;
import java.io.IOException;
import java.io.OutputStream;
import java.nio.charset.StandardCharsets;
import java.util.Map;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.List;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.servlet.mvc.method.annotation.StreamingResponseBody;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/conversations")
public class ChatController {

    private final ChatService service;

    private final ObjectMapper mapper;

    public ChatController(ChatService service, ObjectMapper mapper) {
        this.service = service;
        this.mapper = mapper;
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public ConversationView create(@Valid @RequestBody CreateConversationRequest request) {
        return service.create(request.modelName());
    }

    @GetMapping
    public List<ConversationView> list() {
        return service.list();
    }

    @GetMapping("/{id}")
    public ConversationView get(@PathVariable String id) {
        return service.get(id);
    }

    @PostMapping("/{id}/messages")
    public ConversationView send(@PathVariable String id, @Valid @RequestBody ChatMessageRequest request) {
        return service.send(id, request);
    }

    @PostMapping(value = "/{id}/messages/stream", produces = MediaType.TEXT_EVENT_STREAM_VALUE)
    public ResponseEntity<StreamingResponseBody> stream(
            @PathVariable String id, @Valid @RequestBody ChatMessageRequest request) {
        ChatService.PreparedTurn turn = service.prepare(id, request);
        return ResponseEntity.ok().header("Cache-Control", "no-cache").header("X-Accel-Buffering", "no")
                .contentType(MediaType.TEXT_EVENT_STREAM).body(output -> {
                    AtomicBoolean connected = new AtomicBoolean(true);
                    emit(output, connected, "accepted", service.initial(turn));
                    try {
                        ConversationView result = service.complete(turn, text ->
                                emit(output, connected, "delta",
                                        Map.of("request_id", request.requestId(), "text", text)));
                        emit(output, connected, "complete", result);
                    } catch (RuntimeException exception) {
                        emit(output, connected, "error", Map.of("message", "生成请求异常，请刷新对话查看已保存的消息。"));
                    }
                });
    }

    private void emit(OutputStream output, AtomicBoolean connected, String type, Object data) {
        synchronized (output) {
            if (!connected.get()) {
                return;
            }
            try {
                String event = "event: " + type + "\ndata: " + mapper.writeValueAsString(data) + "\n\n";
                output.write(event.getBytes(StandardCharsets.UTF_8));
                output.flush();
            } catch (IOException exception) {
                // The generation continues and is persisted even when the browser disconnects.
                connected.set(false);
            }
        }
    }

}
