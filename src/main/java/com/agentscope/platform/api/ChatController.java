package com.agentscope.platform.api;


import com.agentscope.platform.dto.ChatDtos.ChatAgentOption;
import com.agentscope.platform.dto.ChatDtos.ChatMessageRequest;
import com.agentscope.platform.dto.ChatDtos.ConversationView;
import com.agentscope.platform.dto.ChatDtos.CreateConversationRequest;
import com.agentscope.platform.service.ChatService;
import com.fasterxml.jackson.databind.ObjectMapper;

import jakarta.validation.Valid;

import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.servlet.mvc.method.annotation.StreamingResponseBody;

import java.io.IOException;
import java.io.OutputStream;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Map;
import java.util.concurrent.atomic.AtomicBoolean;

/** ChatController 接口控制器，接收请求并委托业务服务。 */
@RestController
@RequestMapping("/api/v1/conversations")
@lombok.RequiredArgsConstructor
public class ChatController {

    private final ChatService service;

    private final ObjectMapper mapper;

    /** 创建业务对象并返回处理结果。 */
    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public ConversationView create(@Valid @RequestBody CreateConversationRequest request) {
        return service.create(request.modelName());
    }

    /** 处理 list 对应的业务逻辑。 */
    @GetMapping
    public List<ConversationView> list() {
        return service.list();
    }

    /** 查询聊天入口提供的平台主智能体。 */
    @GetMapping("/agent-options")
    public List<ChatAgentOption> agentOptions() {
        return service.agentOptions();
    }

    /** 读取当前对象的配置或业务属性。 */
    @GetMapping("/{id}")
    public ConversationView get(@PathVariable String id) {
        return service.get(id);
    }

    /** 处理 send 对应的业务逻辑。 */
    @PostMapping("/{id}/messages")
    public ConversationView send(
            @PathVariable String id, @Valid @RequestBody ChatMessageRequest request) {
        return service.send(id, request);
    }

    /** 处理 stream 对应的业务逻辑。 */
    @PostMapping(value = "/{id}/messages/stream", produces = MediaType.TEXT_EVENT_STREAM_VALUE)
    public ResponseEntity<StreamingResponseBody> stream(
            @PathVariable String id, @Valid @RequestBody ChatMessageRequest request) {
        ChatService.PreparedTurn turn = service.prepare(id, request);
        return ResponseEntity.ok()
                .header("Cache-Control", "no-cache")
                .header("X-Accel-Buffering", "no")
                .contentType(MediaType.TEXT_EVENT_STREAM)
                .body(
                        output -> {
                            AtomicBoolean connected = new AtomicBoolean(true);
                            emit(output, connected, "accepted", service.initial(turn));
                            try {
                                ConversationView result =
                                        service.complete(
                                                turn,
                                                text ->
                                                        emit(
                                                                output,
                                                                connected,
                                                                "delta",
                                                                Map.of(
                                                                        "request_id",
                                                                        request.requestId(),
                                                                        "text",
                                                                        text)));
                                emit(output, connected, "complete", result);
                            } catch (RuntimeException exception) {
                                emit(
                                        output,
                                        connected,
                                        "error",
                                        Map.of("message", "生成请求异常，请刷新对话查看已保存的消息。"));
                            }
                        });
    }

    /** 处理 emit 对应的业务逻辑。 */
    private void emit(OutputStream output, AtomicBoolean connected, String type, Object data) {
        synchronized (output) {
            if (!connected.get()) {
                return;
            }
            try {
                String event =
                        "event: " + type + "\ndata: " + mapper.writeValueAsString(data) + "\n\n";
                output.write(event.getBytes(StandardCharsets.UTF_8));
                output.flush();
            } catch (IOException exception) {
                // The generation continues and is persisted even when the browser disconnects.
                connected.set(false);
            }
        }
    }
}
