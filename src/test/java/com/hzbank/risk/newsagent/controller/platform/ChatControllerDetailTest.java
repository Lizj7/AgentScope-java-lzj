package com.hzbank.risk.newsagent.controller.platform;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.hzbank.risk.newsagent.common.platform.exception.ResourceNotFoundException;
import com.hzbank.risk.newsagent.config.OperBaseInfo;
import com.hzbank.risk.newsagent.dto.platform.ChatDtos.ChatMessageView;
import com.hzbank.risk.newsagent.dto.platform.ChatDtos.ConversationView;
import com.hzbank.risk.newsagent.dto.platform.ChatDtos.MobileWorkspaceFileView;
import com.hzbank.risk.newsagent.dto.platform.SessionViews.RunEventView;
import com.hzbank.risk.newsagent.service.platform.ChatService;
import com.hzbank.risk.newsagent.service.platform.SupervisorWorkspaceService;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Base64;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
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

        var task = Map.of("outputText", longText, "events", stored);
        var message = Map.of("task", task, "tasks", List.of(task));
        var view = mapper.convertValue(Map.of("messages", List.of(message)), ConversationView.class);
        ChatService service = mock(ChatService.class);
        when(service.getConversationDetail("chat", "user")).thenReturn(view);
        OperBaseInfo operator = new OperBaseInfo();
        operator.setOperNo("user");
        ChatController controller = new ChatController(
                service, mapper, operator, null, null, null, null, null, null, null, null, null);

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

    @Test
    void previewMobileWorkspaceFileReturnsBase64AndTextForMarkdown(@TempDir Path tempDir) throws Exception {
        Path mdFile = tempDir.resolve("summary.md");
        String content = "# 排查汇总\n- 客户A";
        Files.writeString(mdFile, content, StandardCharsets.UTF_8);

        ChatService chatService = mock(ChatService.class);
        SupervisorWorkspaceService workspaceService = mock(SupervisorWorkspaceService.class);
        when(workspaceService.resolveWorkspaceFileForStream("user", "chat-1", "supervisor/summary.md"))
                .thenReturn(Optional.of(new SupervisorWorkspaceService.ResolvedFileStream(
                        mdFile, "summary.md", "text/markdown")));

        OperBaseInfo operator = new OperBaseInfo();
        operator.setOperNo("user");
        ChatController controller = new ChatController(
                chatService, mapper, operator, null, null, null, null, null, null, null, null, workspaceService);

        MobileWorkspaceFileView result =
                controller.previewMobileWorkspaceFile("chat-1", "supervisor/summary.md");
        String expectedBase64 = Base64.getEncoder().encodeToString(content.getBytes(StandardCharsets.UTF_8));
        assertEquals("supervisor/summary.md", result.target());
        assertEquals("summary.md", result.fileName());
        assertEquals("text/markdown", result.mediaType());
        assertEquals(content.getBytes(StandardCharsets.UTF_8).length, result.sizeBytes());
        assertEquals(expectedBase64, result.base64());
        assertEquals("data:text/markdown;base64," + expectedBase64, result.dataUrl());
        assertEquals(content, result.textContent());
    }

    @Test
    void previewMobileWorkspaceFileReturnsBase64WithoutTextForPdf(@TempDir Path tempDir) throws Exception {
        Path pdfFile = tempDir.resolve("report.pdf");
        byte[] bytes = "%PDF-1.4\nfake-pdf-body".getBytes(StandardCharsets.UTF_8);
        Files.write(pdfFile, bytes);

        ChatService chatService = mock(ChatService.class);
        SupervisorWorkspaceService workspaceService = mock(SupervisorWorkspaceService.class);
        when(workspaceService.resolveWorkspaceFileForStream("user", "chat-1", "tasks/s1/output/report.pdf"))
                .thenReturn(Optional.of(new SupervisorWorkspaceService.ResolvedFileStream(
                        pdfFile, "report.pdf", "application/pdf")));

        OperBaseInfo operator = new OperBaseInfo();
        operator.setOperNo("user");
        ChatController controller = new ChatController(
                chatService, mapper, operator, null, null, null, null, null, null, null, null, workspaceService);

        MobileWorkspaceFileView result =
                controller.previewMobileWorkspaceFile("chat-1", "tasks/s1/output/report.pdf");
        String expectedBase64 = Base64.getEncoder().encodeToString(bytes);
        assertEquals("report.pdf", result.fileName());
        assertEquals("application/pdf", result.mediaType());
        assertEquals(expectedBase64, result.base64());
        assertEquals("data:application/pdf;base64," + expectedBase64, result.dataUrl());
        assertNull(result.textContent());
    }

    @Test
    void previewMobileWorkspaceFileThrowsWhenFileMissing() {
        ChatService chatService = mock(ChatService.class);
        SupervisorWorkspaceService workspaceService = mock(SupervisorWorkspaceService.class);
        when(workspaceService.resolveWorkspaceFileForStream("user", "chat-1", "tasks/s1/output/missing.pdf"))
                .thenReturn(Optional.empty());

        OperBaseInfo operator = new OperBaseInfo();
        operator.setOperNo("user");
        ChatController controller = new ChatController(
                chatService, mapper, operator, null, null, null, null, null, null, null, null, workspaceService);

        assertThrows(
                ResourceNotFoundException.class,
                () -> controller.previewMobileWorkspaceFile("chat-1", "tasks/s1/output/missing.pdf"));
    }
}
