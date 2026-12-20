package com.hzbank.risk.newsagent.controller.platform;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.hzbank.risk.newsagent.config.OperBaseInfo;
import com.hzbank.risk.newsagent.dto.platform.ChatDtos.ChatMessageView;
import com.hzbank.risk.newsagent.dto.platform.ChatDtos.ConversationView;
import com.hzbank.risk.newsagent.dto.platform.SessionViews.RunEventView;
import com.hzbank.risk.newsagent.service.platform.ChatService;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class ChatControllerDetailTest {
    private final ObjectMapper mapper = new ObjectMapper().findAndRegisterModules();

    @Test
    void bothDetailEndpointsReturnEveryAllowedBlockInFull() {
        String longText = "  开头\n" + "长文本".repeat(200) + "\n结尾  ";
        RunEventView first = event(0, "TEXT_BLOCK_DELTA", "long", longText);
        List<RunEventView> stored = new ArrayList<>();
        stored.add(event(0, "TEXT_BLOCK_DELTA", "long", longText.substring(0, 400)));
        stored.add(event(1, "TEXT_BLOCK_DELTA", "long", longText.substring(400)));
        List<RunEventView> mobile = new ArrayList<>(List.of(first));
        List<RunEventView> desktop = new ArrayList<>(List.of(first));
        for (int i = 0; i < 20; i++) {
            String block = String.valueOf(i);
            RunEventView thought = event(stored.size(), "THINKING_BLOCK_DELTA", block, "短");
            stored.add(thought);
            mobile.add(thought);
            desktop.add(thought);
            RunEventView tool = event(stored.size(), "TOOL_CALL_START", block, "调用");
            stored.add(tool);
            desktop.add(tool);
        }
        stored.add(event(stored.size(), "TOOL_CALL_DELTA", "other", "工具参数"));
        for (String asyncType : List.of(
                "ASYNC_SERVICE_DISPATCHED",
                "ASYNC_SERVICE_PROGRESS",
                "ASYNC_SERVICE_COMPLETED",
                "ASYNC_SERVICE_FAILED")) {
            RunEventView asyncEvent = event(stored.size(), asyncType, "async", asyncType);
            stored.add(asyncEvent);
            desktop.add(asyncEvent);
        }

        var task = Map.of("outputText", longText, "events", stored);
        var message = Map.of("task", task, "tasks", List.of(task));
        var view = mapper.convertValue(Map.of("messages", List.of(message)), ConversationView.class);
        ChatService service = mock(ChatService.class);
        when(service.getConversationDetail("chat", "user")).thenReturn(view);
        OperBaseInfo operator = new OperBaseInfo();
        operator.setOperNo("user");
        ChatController controller = new ChatController(
                service, mapper, operator, null, null, null, null, null, null, null, null, null, null, null);

        assertEvents(mobile, controller.getMobileConversationDetail("chat"));
        assertEvents(desktop, controller.getConversationDetail("chat"));
    }

    private RunEventView event(int sequence, String type, String block, String text) {
        var payload = mapper.createObjectNode().put("block_id", block).put("text", text);
        return new RunEventView("event-" + sequence, "run", sequence, type, payload, null, null);
    }

    private void assertEvents(List<RunEventView> expected, ConversationView detail) {
        ChatMessageView message = detail.messages().get(0);
        assertEquals(expected, message.task().events());
        assertEquals(expected, message.tasks().get(0).events());
    }
}
