package com.hzbank.risk.newsagent.service.ExternalCall;

import com.dtflys.forest.http.ForestResponse;
import com.dtflys.forest.multipart.ByteArrayMultipart;
import com.hzbank.risk.newsagent.client.forest.mail.MailClient;
import com.hzbank.risk.newsagent.client.forest.mail.dto.SendMailResponse;
import com.hzbank.risk.newsagent.config.OperBaseInfo;
import com.hzbank.risk.newsagent.controller.ExternalCall.MailController;
import com.hzbank.risk.newsagent.enums.SystemErrorCodeEnum;
import com.hzbank.risk.newsagent.mapper.platform.JngChatConversationMapper;
import com.hzbank.risk.newsagent.service.ExternalCall.impl.MailServiceImpl;
import com.hzbank.risk.newsagent.service.platform.SupervisorWorkspaceService;
import com.hzbank.risk.newsagent.util.CustomException;
import com.hzbank.risk.newsagent.util.ResultObject;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.test.util.ReflectionTestUtils;

import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class MailServiceImplTest {

    private MailClient mailClient;
    private SupervisorWorkspaceService workspaceService;
    private JngChatConversationMapper conversationMapper;
    private MailServiceImpl mailService;

    @BeforeEach
    void setUp() {
        mailClient = mock(MailClient.class);
        workspaceService = mock(SupervisorWorkspaceService.class);
        conversationMapper = mock(JngChatConversationMapper.class);
        mailService = new MailServiceImpl(mailClient, workspaceService, conversationMapper);
        ReflectionTestUtils.setField(mailService, "appNo", "300103");
        ReflectionTestUtils.setField(mailService, "reportSubjectTemplate", "舆情排查{title}");
        ReflectionTestUtils.setField(mailService, "reportContentTemplate", "请查收{title}报告。");

        when(conversationMapper.findOperNoById("conv-1")).thenReturn("owner-01");
        SendMailResponse mailResp = new SendMailResponse();
        mailResp.setSuccess(Boolean.TRUE);
        mailResp.setResult(Boolean.TRUE);
        @SuppressWarnings("unchecked")
        ForestResponse<SendMailResponse> forestResp = mock(ForestResponse.class);
        when(forestResp.isSuccess()).thenReturn(true);
        when(forestResp.getResult()).thenReturn(mailResp);
        when(mailClient.sendMail(anyString(), anyString(), anyString(), anyString(), anyString(), anyList()))
                .thenReturn(forestResp);
    }

    @Test
    void sendPdfReportMailSingleFileCompatibility() {
        when(workspaceService.downloadFile("owner-01", "conv-1", "tasks/sess-1/output/恒大事件_排查报告.pdf"))
                .thenReturn(new SupervisorWorkspaceService.WorkspaceFileDownload(
                        "恒大事件_排查报告.pdf", "pdf-bytes".getBytes(StandardCharsets.UTF_8)));

        mailService.sendPdfReportMail("sender-01", List.of("M001"), "conv-1", "sess-1", "恒大事件_排查报告.pdf");

        @SuppressWarnings("unchecked")
        ArgumentCaptor<List<ByteArrayMultipart>> filesCaptor = ArgumentCaptor.forClass(List.class);
        verify(mailClient, times(1)).sendMail(
                eq("300103"),
                eq("sender-01"),
                eq("M001"),
                eq("舆情排查恒大事件"),
                eq("请查收恒大事件报告。"),
                filesCaptor.capture());

        List<ByteArrayMultipart> attachments = filesCaptor.getValue();
        assertEquals(1, attachments.size());
        assertEquals("恒大事件_排查报告.pdf", attachments.get(0).getOriginalFileName());
        assertEquals("application/octet-stream", attachments.get(0).getContentType());
    }

    @Test
    void sendPdfReportMailMultipleFilesDeduplicatedAndPrefersPdfTitle() {
        when(workspaceService.downloadFile("owner-01", "conv-1", "tasks/sess-1/output/风险名单_清单.xlsx"))
                .thenReturn(new SupervisorWorkspaceService.WorkspaceFileDownload(
                        "风险名单_清单.xlsx", "excel".getBytes(StandardCharsets.UTF_8)));
        when(workspaceService.downloadFile("owner-01", "conv-1", "tasks/sess-1/output/恒大事件_排查报告.pdf"))
                .thenReturn(new SupervisorWorkspaceService.WorkspaceFileDownload(
                        "恒大事件_排查报告.pdf", "pdf".getBytes(StandardCharsets.UTF_8)));
        when(workspaceService.downloadFile("owner-01", "conv-1", "supervisor/跨任务汇总.md"))
                .thenReturn(new SupervisorWorkspaceService.WorkspaceFileDownload(
                        "跨任务汇总.md", "md".getBytes(StandardCharsets.UTF_8)));

        List<MailService.ReportMailFile> files = List.of(
                new MailService.ReportMailFile("sess-1", "风险名单_清单.xlsx", null),
                new MailService.ReportMailFile("sess-1", "恒大事件_排查报告.pdf", "tasks/sess-1/output/恒大事件_排查报告.pdf"),
                new MailService.ReportMailFile("sess-1", "恒大事件_排查报告.pdf", "tasks/sess-1/output/恒大事件_排查报告.pdf"),
                new MailService.ReportMailFile("supervisor", "跨任务汇总.md", null));

        mailService.sendPdfReportMail("sender-01", List.of("M001", "M002"), "conv-1", "sess-1", files);

        @SuppressWarnings("unchecked")
        ArgumentCaptor<List<ByteArrayMultipart>> filesCaptor = ArgumentCaptor.forClass(List.class);
        verify(mailClient, times(1)).sendMail(
                eq("300103"),
                eq("sender-01"),
                eq("M001,M002"),
                eq("舆情排查恒大事件"),
                eq("请查收恒大事件报告。"),
                filesCaptor.capture());

        List<ByteArrayMultipart> attachments = filesCaptor.getValue();
        assertEquals(3, attachments.size());
        assertEquals(
                List.of("风险名单_清单.xlsx", "恒大事件_排查报告.pdf", "跨任务汇总.md"),
                attachments.stream().map(ByteArrayMultipart::getOriginalFileName).toList());
        verify(workspaceService, times(1))
                .downloadFile("owner-01", "conv-1", "tasks/sess-1/output/恒大事件_排查报告.pdf");
    }

    @Test
    void sendPdfReportMailRejectsEmptyFilesOrReceivers() {
        CustomException emptyFiles = assertThrows(
                CustomException.class,
                () -> mailService.sendPdfReportMail("sender-01", List.of("M001"), "conv-1", "sess-1", List.of()));
        assertEquals(SystemErrorCodeEnum.PARAMS_VALIAD_ERROR.getErrorCode(), emptyFiles.getErrorCode());

        CustomException emptyReceivers = assertThrows(
                CustomException.class,
                () -> mailService.sendPdfReportMail(
                        "sender-01",
                        List.of(),
                        "conv-1",
                        "sess-1",
                        List.of(new MailService.ReportMailFile("sess-1", "report.pdf", null))));
        assertEquals(SystemErrorCodeEnum.PARAMS_VALIAD_ERROR.getErrorCode(), emptyReceivers.getErrorCode());
    }

    @Test
    void mailControllerParsesFilesFileNamesAndSingleFileName() {
        MailService mockService = mock(MailService.class);
        OperBaseInfo operBaseInfo = mock(OperBaseInfo.class);
        when(operBaseInfo.getOperNo()).thenReturn("oper-01");
        MailController controller = new MailController(mockService, operBaseInfo);

        // 1. files 对象数组优先
        ResultObject<Boolean> r1 = controller.sendPdfReportMail(Map.of(
                "conversationId", "conv-1",
                "sessionId", "sess-1",
                "receiverOperList", List.of("M001"),
                "fileName", "fallback.pdf",
                "fileNames", List.of("ignored.pdf"),
                "files", List.of(
                        Map.of("target", "tasks/sess-1/output/a.pdf", "sessionId", "sess-1", "fileName", "a.pdf"),
                        Map.of("target", "tasks/sess-1/output/b.xlsx", "sessionId", "sess-1", "fileName", "b.xlsx"))));
        assertTrue(Boolean.TRUE.equals(r1.getSuccess()));
        verify(mockService).sendPdfReportMail(
                eq("oper-01"),
                eq(List.of("M001")),
                eq("conv-1"),
                eq("sess-1"),
                eq(List.of(
                        new MailService.ReportMailFile("sess-1", "a.pdf", "tasks/sess-1/output/a.pdf"),
                        new MailService.ReportMailFile("sess-1", "b.xlsx", "tasks/sess-1/output/b.xlsx"))));

        // 2. fileNames 字符串数组次之
        ResultObject<Boolean> r2 = controller.sendPdfReportMail(Map.of(
                "conversationId", "conv-1",
                "sessionId", "sess-2",
                "receiverOperList", List.of("M002"),
                "fileName", "ignored.pdf",
                "fileNames", List.of("c.pdf", "d.xlsx")));
        assertTrue(Boolean.TRUE.equals(r2.getSuccess()));
        verify(mockService).sendPdfReportMail(
                eq("oper-01"),
                eq(List.of("M002")),
                eq("conv-1"),
                eq("sess-2"),
                eq(List.of(
                        new MailService.ReportMailFile("sess-2", "c.pdf", null),
                        new MailService.ReportMailFile("sess-2", "d.xlsx", null))));

        // 3. 兼容单文件 fileName
        ResultObject<Boolean> r3 = controller.sendPdfReportMail(Map.of(
                "conversationId", "conv-1",
                "sessionId", "sess-3",
                "receiverOperList", List.of("M003"),
                "fileName", "legacy.pdf"));
        assertTrue(Boolean.TRUE.equals(r3.getSuccess()));
        verify(mockService).sendPdfReportMail(
                eq("oper-01"),
                eq(List.of("M003")),
                eq("conv-1"),
                eq("sess-3"),
                eq(List.of(new MailService.ReportMailFile("sess-3", "legacy.pdf", null))));

        verify(mockService, times(3)).sendPdfReportMail(any(), anyList(), anyString(), anyString(), anyList());
    }
}
