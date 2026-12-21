package com.hzbank.risk.newsagent.service.platform;

import com.baomidou.mybatisplus.core.MybatisConfiguration;
import com.baomidou.mybatisplus.core.metadata.TableInfoHelper;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.hzbank.risk.newsagent.entity.platform.BsgNewsPatrolCustomersEntity;
import com.hzbank.risk.newsagent.entity.platform.BsgNewsPatrolReportEntity;
import com.hzbank.risk.newsagent.entity.platform.JngAgentRunEventEntity;
import com.hzbank.risk.newsagent.entity.platform.JngAgentSessionEntity;
import com.hzbank.risk.newsagent.entity.platform.JngAgentStageResultEntity;
import com.hzbank.risk.newsagent.entity.platform.JngFileAssetEntity;
import com.hzbank.risk.newsagent.entity.platform.JngTaskArtifactEntity;
import com.hzbank.risk.newsagent.mapper.platform.BsgNewsPatrolCustomersMapper;
import com.hzbank.risk.newsagent.mapper.platform.BsgNewsPatrolReportMapper;
import com.hzbank.risk.newsagent.mapper.platform.JngAgentRunEventMapper;
import com.hzbank.risk.newsagent.mapper.platform.JngAgentSessionMapper;
import com.hzbank.risk.newsagent.mapper.platform.JngAgentStageResultMapper;
import com.hzbank.risk.newsagent.mapper.platform.JngFileAssetMapper;
import com.hzbank.risk.newsagent.mapper.platform.projection.AgentSessionSummaryProjection;
import com.hzbank.risk.newsagent.repository.platform.SupervisorTaskRepository;
import com.hzbank.risk.newsagent.storage.NasTextWriter;
import org.apache.ibatis.builder.MapperBuilderAssistant;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.text.PDFTextStripper;
import org.apache.poi.ss.usermodel.Row;
import org.apache.poi.ss.usermodel.Sheet;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.mockito.ArgumentCaptor;
import org.springframework.test.util.ReflectionTestUtils;

import java.io.ByteArrayInputStream;
import java.math.BigDecimal;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * 验证 {@link RunArchiveService#renderProcessArchive} 输出结构化 Markdown，
 * 以及 {@link SupervisorWorkspaceService#classifyOutputCategory} 同时兼容新 {@code _分析过程.md} 与历史 {@code _分析过程.txt}。
 */
class RunArchiveMarkdownTest {

    @BeforeAll
    static void initializeFileAssetColumns() {
        TableInfoHelper.initTableInfo(
                new MapperBuilderAssistant(new MybatisConfiguration(), ""), JngFileAssetEntity.class);
    }

    @Test
    void rendersProcessArchiveAsStructuredMarkdown() {
        RunArchiveService service =
                new RunArchiveService(
                        null, null, null, null, null, null, null, null, new ObjectMapper(), null, null, null, null,
                        null, null);

        AgentSessionSummaryProjection summary = new AgentSessionSummaryProjection();
        summary.setAgentId("agent-1");
        summary.setTitle("霍尔木兹海峡封闭风险排查");
        summary.setStatus("succeeded");
        summary.setCurrentStage("final_report_and_save");
        summary.setModelName("deepseek-chat");
        summary.setInputText("请排查霍尔木兹海峡封闭对相关授信客户的影响");
        summary.setOutputText("已完成全部排查并落库。");
        summary.setStartedAt(LocalDateTime.of(2026, 12, 8, 15, 0, 0));
        summary.setFinishedAt(LocalDateTime.of(2026, 12, 8, 15, 10, 0));

        JngAgentStageResultEntity stage = new JngAgentStageResultEntity();
        stage.setStageCode("event_analyze");
        stage.setStageName("事件理解");
        stage.setStatus("succeeded");
        stage.setSequenceNo(2);
        stage.setSummary("识别航运与能源冲击传导链路");
        stage.setContentMarkdown("核心影响涉及 **航运物流** 与 **油气化工**。");
        stage.setDataJson("{\"risk_level\":\"high\"}");

        JngAgentRunEventEntity thinking = new JngAgentRunEventEntity();
        thinking.setRunId("run-1");
        thinking.setEventType("THINKING_BLOCK_DELTA");
        thinking.setPayloadJson("{\"reply_id\":\"r1\",\"block_id\":\"b1\",\"text\":\"先核验事件真实性再做传导分析。\"}");
        thinking.setCreatedAt(LocalDateTime.of(2026, 12, 8, 15, 1, 0));

        String md =
                service.renderProcessArchive(
                        "session-1", "local-dev", "conv-1", summary, List.of(stage), List.of(thinking));

        assertTrue(md.startsWith("# 霍尔木兹海峡封闭风险排查 - 分析过程"));
        assertTrue(md.contains("## 任务输入"));
        assertTrue(md.contains("## 阶段执行结果（1）"));
        assertTrue(md.contains("### [1/1] 事件理解 (`event_analyze`)"));
        assertTrue(md.contains("```json\n"));
        assertTrue(md.contains("## 推理与过程记录"));
        assertTrue(md.contains("### [1] 思考（2026-12-08 15:01:00）"));
        assertTrue(md.contains("## 最终输出"));
    }

    @Test
    void classifiesMarkdownAndLegacyTxtProcessArchivesAsAnalysis() {
        SupervisorWorkspaceService workspaceService = new SupervisorWorkspaceService(null, null, null);
        assertEquals("REPORT_PDF", workspaceService.classifyOutputCategory("恒大事件_排查报告.pdf"));
        assertEquals("REPORT_XLSX", workspaceService.classifyOutputCategory("恒大事件_排查名单.xlsx"));
        assertEquals("ANALYSIS", workspaceService.classifyOutputCategory("恒大事件_分析过程.md"));
        assertEquals("ANALYSIS", workspaceService.classifyOutputCategory("恒大事件_分析过程.txt"));
        assertEquals("REPORT_MD", workspaceService.classifyOutputCategory("综合对比报告.md"));
        assertEquals("OUTPUT_FILE", workspaceService.classifyOutputCategory("data.csv"));
    }

    @Test
    void retryPublishesOnlySuccessfulRunAndKeepsHistoricalArchive(@TempDir Path tempDir) throws Exception {
        JngAgentSessionMapper sessions = mock(JngAgentSessionMapper.class);
        JngAgentStageResultMapper stages = mock(JngAgentStageResultMapper.class);
        JngFileAssetMapper assets = mock(JngFileAssetMapper.class);
        BsgNewsPatrolReportMapper reports = mock(BsgNewsPatrolReportMapper.class);
        BsgNewsPatrolCustomersMapper customers = mock(BsgNewsPatrolCustomersMapper.class);
        TitleGenerateService titles = mock(TitleGenerateService.class);
        SupervisorTaskRepository tasks = mock(SupervisorTaskRepository.class);
        RunArchiveService service = new RunArchiveService(
                sessions, stages, mock(JngAgentRunEventMapper.class), assets, null, reports, customers,
                new NasTextWriter(), new ObjectMapper(), titles, new PatrolReportPdfService(),
                new PatrolListExcelService(), tasks, null, new PatrolPusherResolver(sessions, Optional.empty()));
        Path workspace = tempDir.resolve("ws");
        Path archives = tempDir.resolve("archives");
        ReflectionTestUtils.setField(service, "workspaceRoot", workspace.toString());
        ReflectionTestUtils.setField(service, "archiveRoot", archives.toString());

        AgentSessionSummaryProjection summary = new AgentSessionSummaryProjection();
        summary.setTitle("恒大事件");
        when(sessions.findSummaryById("sess-1", null)).thenReturn(List.of(summary));
        JngAgentStageResultEntity stage = new JngAgentStageResultEntity();
        stage.setStageName("结果产出");
        stage.setSummary("首次失败");
        when(stages.selectList(any())).thenReturn(List.of(stage));
        for (String status : List.of("failed", "stopped", "cancelled", "running", "queued",
                "waiting_async_job", "waiting_human")) {
            summary.setStatus(status);
            service.archiveSync("sess-1", "run-" + status, "op01", "conv-1");
        }
        verifyNoInteractions(assets, titles, stages, reports, customers);
        verify(tasks, never()).insertArtifact(any());
        assertFalse(Files.exists(workspace));
        assertFalse(Files.exists(archives));

        // 模拟升级前的失败归档，重试复用原文件名，原始归档仍保留。
        Path original = archives.resolve("old/首次标题_分析过程.md");
        Files.createDirectories(original.getParent());
        Files.writeString(original, "首次失败");
        JngFileAssetEntity previous = new JngFileAssetEntity();
        previous.setRelativePath(original.getFileName().toString());
        when(assets.selectOne(any())).thenReturn(previous);
        when(assets.update(any())).thenReturn(1);
        when(tasks.hasArchivedArtifact("sess-1", "ANALYSIS")).thenReturn(true);
        when(tasks.hasArchivedArtifactForRun("sess-1", "run-retry", "ANALYSIS")).thenReturn(false, true);
        summary.setStatus("succeeded");
        stage.setSummary("命中 2 户");
        BsgNewsPatrolReportEntity report = new BsgNewsPatrolReportEntity();
        report.setUid("uid-2");
        report.setSessionId("sess-1");
        report.setReportSummary("命中 2 户");
        when(reports.selectList(any())).thenReturn(List.of(report));
        BsgNewsPatrolCustomersEntity first = new BsgNewsPatrolCustomersEntity();
        first.setCustomerCode("0001");
        BsgNewsPatrolCustomersEntity second = new BsgNewsPatrolCustomersEntity();
        second.setCustomerCode("0002");
        when(customers.selectList(any())).thenReturn(List.of(first, second));

        service.archiveSync("sess-1", "run-retry", "op01", "conv-1");
        service.archiveSync("sess-1", "run-retry", "op01", "conv-1");

        verifyNoInteractions(titles);
        verify(assets, times(3)).update(any());
        ArgumentCaptor<JngTaskArtifactEntity> records = ArgumentCaptor.forClass(JngTaskArtifactEntity.class);
        verify(tasks, times(3)).insertArtifact(records.capture());
        List<JngTaskArtifactEntity> all = records.getAllValues();
        Path output = workspace.resolve("op01/conv-1/tasks/sess-1/output");
        for (JngTaskArtifactEntity current : all) {
            assertEquals("run-retry", current.getRunId());
            Path latest = archives.resolve(current.getArchiveRelPath());
            assertEquals(-1L, Files.mismatch(latest, output.resolve(current.getFileName())));
        }
        assertEquals("首次失败", Files.readString(original));
        assertTrue(Files.readString(output.resolve("首次标题_分析过程.md")).contains("命中 2 户"));
        try (XSSFWorkbook current = new XSSFWorkbook(Files.newInputStream(output.resolve("首次标题_排查名单.xlsx")))) {
            assertEquals(2, current.getSheetAt(0).getLastRowNum());
            assertEquals("0002", current.getSheetAt(0).getRow(2).getCell(2).getStringCellValue());
        }

        // 工作区不在本副本时，下载列表也应优先展示最新的同名受控归档。
        when(tasks.listArtifactsByConversation("conv-1")).thenReturn(all);
        SupervisorWorkspaceService files = new SupervisorWorkspaceService(tasks, assets, new NasTextWriter());
        ReflectionTestUtils.setField(files, "workspaceRoot", tempDir.resolve("missing").toString());
        var items = files.listUnifiedWorkspaceFiles("op01", "conv-1");
        assertEquals(3, items.size());
        assertTrue(items.stream().anyMatch(item -> item.target().equals("artifact:" + all.get(2).getId())));
    }

    @Test
    void stoppedTaskHidesExistingOutputAndRejectsDirectReads(@TempDir Path root) throws Exception {
        var tasks = mock(SupervisorTaskRepository.class);
        var session = new JngAgentSessionEntity();
        session.setId("sess-1");
        session.setStatus("stopped");
        when(tasks.listSessionsByConversation("conv-1")).thenReturn(List.of(session));
        when(tasks.findOwnedSession("sess-1", "conv-1", "op01")).thenReturn(Optional.of(session));
        var files = new SupervisorWorkspaceService(tasks, null, new NasTextWriter());
        ReflectionTestUtils.setField(files, "workspaceRoot", root.toString());
        String target = "tasks/sess-1/output/old.pdf";
        Path old = root.resolve("op01/conv-1").resolve(target);
        Files.createDirectories(old.getParent());
        Files.writeString(old, "old");

        assertTrue(files.listUnifiedWorkspaceFiles("op01", "conv-1").isEmpty());
        assertEquals(List.of(), files.listWorkspaceFiles("op01", "conv-1").get("task_output_files"));
        assertThrows(IllegalArgumentException.class, () -> files.downloadFile("op01", "conv-1", target));
        assertTrue(Files.exists(old));
        session.setStatus("succeeded");
        assertEquals(target, files.listUnifiedWorkspaceFiles("op01", "conv-1").get(0).target());
    }

    @Test
    void archiveSyncWritesAndRegistersMarkdownPdfAndExcelAndWorkspaceReadsExcel(@TempDir Path tempDir)
            throws Exception {
        Path workspaceRoot = tempDir.resolve("workspaces");
        Path archiveRoot = tempDir.resolve("archives");

        JngAgentSessionMapper sessionMapper = mock(JngAgentSessionMapper.class);
        JngAgentStageResultMapper stageResultMapper = mock(JngAgentStageResultMapper.class);
        JngAgentRunEventMapper runEventMapper = mock(JngAgentRunEventMapper.class);
        JngFileAssetMapper fileAssetMapper = mock(JngFileAssetMapper.class);
        BsgNewsPatrolReportMapper patrolReportMapper = mock(BsgNewsPatrolReportMapper.class);
        BsgNewsPatrolCustomersMapper patrolCustomersMapper = mock(BsgNewsPatrolCustomersMapper.class);
        TitleGenerateService titleGenerateService = mock(TitleGenerateService.class);
        SupervisorTaskRepository supervisorTaskRepository = mock(SupervisorTaskRepository.class);

        AgentSessionSummaryProjection summary = new AgentSessionSummaryProjection();
        summary.setAgentId("agent-1");
        summary.setTitle("恒大暴雷排查");
        summary.setStatus("succeeded");
        summary.setCurrentStage("final_report_and_save");
        summary.setOutputText("已完成排查。");
        when(sessionMapper.findSummaryById("sess-1", null)).thenReturn(List.of(summary));

        JngAgentStageResultEntity stage = new JngAgentStageResultEntity();
        stage.setStageCode("final_report_and_save");
        stage.setStageName("终态报告");
        stage.setStatus("succeeded");
        stage.setSequenceNo(1);
        stage.setSummary("命中 1 户客户");
        stage.setContentMarkdown("报告正文内容");
        when(stageResultMapper.selectList(any())).thenReturn(List.of(stage));
        var first = new JngAgentRunEventEntity();
        first.setRunId("workflow");
        first.setEventType("THINKING_BLOCK_DELTA");
        first.setPayloadJson("{\"text\":\"前三阶段核验完成\"}");
        var resumed = new JngAgentRunEventEntity();
        resumed.setRunId("resume");
        resumed.setEventType("THINKING_BLOCK_DELTA");
        resumed.setPayloadJson("{\"text\":\"恢复后整理报告\"}");
        when(runEventMapper.loadSessionTimelineEvents(
                "sess-1", List.of("THINKING_BLOCK_DELTA", "TEXT_BLOCK_DELTA"), 4000))
                .thenReturn(List.of(first, resumed));
        when(titleGenerateService.generateCompactFileName("恒大暴雷排查")).thenReturn("恒大暴雷排查");

        BsgNewsPatrolReportEntity report = new BsgNewsPatrolReportEntity();
        report.setUid("uid-001");
        report.setSessionId("sess-1");
        report.setReportTitle("恒大暴雷风险排查报告");
        report.setReportSummary("命中 1 户");
        report.setReportMarkdown("详细分析总结");
        report.setWarningDate(LocalDate.of(2026, 12, 19));
        when(patrolReportMapper.selectList(any())).thenReturn(List.of(report));

        BsgNewsPatrolCustomersEntity customer = new BsgNewsPatrolCustomersEntity();
        customer.setCustomerCode("00889900");
        customer.setCustomerName("浙江某建材有限公司");
        customer.setConductionType("直接");
        customer.setBizLine("公司金融");
        customer.setNodeName("杭州分行");
        customer.setTeamName("地产团队");
        customer.setBusiType("流贷");
        customer.setUsedAmt(new BigDecimal("500.25"));
        customer.setGuarMode("保证");
        when(patrolCustomersMapper.selectList(any())).thenReturn(List.of(customer));
        when(supervisorTaskRepository.hasArchivedArtifact("sess-1", "ANALYSIS")).thenReturn(false);

        NasTextWriter nasTextWriter = new NasTextWriter();
        RunArchiveService service =
                new RunArchiveService(
                        sessionMapper,
                        stageResultMapper,
                        runEventMapper,
                        fileAssetMapper,
                        null,
                        patrolReportMapper,
                        patrolCustomersMapper,
                        nasTextWriter,
                        new ObjectMapper(),
                        titleGenerateService,
                        new PatrolReportPdfService(),
                        new PatrolListExcelService(),
                        supervisorTaskRepository,
                        null,
                        new PatrolPusherResolver(sessionMapper, Optional.of(code -> "张老师")));
        ReflectionTestUtils.setField(service, "workspaceRoot", workspaceRoot.toString());
        ReflectionTestUtils.setField(service, "archiveRoot", archiveRoot.toString());

        service.archiveSync("sess-1", "op01", "conv-1");

        Path outputDir = workspaceRoot.resolve("op01/conv-1/tasks/sess-1/output");
        Path mdPath = outputDir.resolve("恒大暴雷排查_分析过程.md");
        Path pdfPath = outputDir.resolve("恒大暴雷排查_排查报告.pdf");
        Path xlsxPath = outputDir.resolve("恒大暴雷排查_排查名单.xlsx");
        assertTrue(Files.isRegularFile(mdPath));
        String process = Files.readString(mdPath);
        assertTrue(process.contains("前三阶段核验完成"));
        assertTrue(process.indexOf("恢复后整理报告") > process.indexOf("前三阶段核验完成"));
        assertTrue(process.contains("### [2] 思考"));
        assertTrue(Files.isRegularFile(pdfPath));
        assertTrue(Files.isRegularFile(xlsxPath));
        try (PDDocument doc = PDDocument.load(pdfPath.toFile())) {
            assertTrue(new PDFTextStripper().getText(doc).contains("推送人：张老师"));
        }

        ArgumentCaptor<JngFileAssetEntity> assetCaptor = ArgumentCaptor.forClass(JngFileAssetEntity.class);
        verify(fileAssetMapper, times(3)).insert(assetCaptor.capture());
        List<String> assetTypes = assetCaptor.getAllValues().stream().map(JngFileAssetEntity::getResourceType).toList();
        assertEquals(List.of("ANALYSIS", "REPORT_PDF", "REPORT_XLSX"), assetTypes);

        ArgumentCaptor<JngTaskArtifactEntity> artifactCaptor = ArgumentCaptor.forClass(JngTaskArtifactEntity.class);
        verify(supervisorTaskRepository, times(3)).insertArtifact(artifactCaptor.capture());
        List<String> artifactTypes =
                artifactCaptor.getAllValues().stream().map(JngTaskArtifactEntity::getArtifactType).toList();
        assertEquals(List.of("ANALYSIS", "REPORT_PDF", "REPORT_XLSX"), artifactTypes);
        JngTaskArtifactEntity xlsxArtifact = artifactCaptor.getAllValues().get(2);
        assertEquals("恒大暴雷排查_排查名单.xlsx", xlsxArtifact.getFileName());
        assertEquals("排查名单共 1 户客户", xlsxArtifact.getSummaryText());
        assertTrue(Files.isRegularFile(archiveRoot.resolve(xlsxArtifact.getArchiveRelPath())));

        byte[] xlsxBytes = Files.readAllBytes(xlsxPath);
        try (XSSFWorkbook workbook = new XSSFWorkbook(new ByteArrayInputStream(xlsxBytes))) {
            Sheet sheet = workbook.getSheet("排查名单");
            assertNotNull(sheet);
            Row header = sheet.getRow(0);
            assertEquals("客户号", header.getCell(2).getStringCellValue());
            Row row1 = sheet.getRow(1);
            assertEquals("00889900", row1.getCell(2).getStringCellValue());
            assertEquals("浙江某建材有限公司", row1.getCell(1).getStringCellValue());
        }

        // 验证 SupervisorWorkspaceService 可直接提取 .xlsx 文本内容
        var session = new JngAgentSessionEntity();
        session.setId("sess-1");
        session.setStatus("succeeded");
        when(supervisorTaskRepository.findOwnedSession("sess-1", "conv-1", "op01"))
                .thenReturn(Optional.of(session));
        SupervisorWorkspaceService workspaceService =
                new SupervisorWorkspaceService(supervisorTaskRepository, fileAssetMapper, nasTextWriter);
        ReflectionTestUtils.setField(workspaceService, "workspaceRoot", workspaceRoot.toString());
        ReflectionTestUtils.setField(workspaceService, "archiveRoot", archiveRoot.toString());

        Map<String, Object> readResult =
                workspaceService.readWorkspaceFile(
                        "op01", "conv-1", "tasks/sess-1/output/恒大暴雷排查_排查名单.xlsx", 1, 50);
        String content = String.valueOf(readResult.get("content"));
        assertTrue(content.contains("## Sheet: 排查名单"));
        assertTrue(content.contains("浙江某建材有限公司"));
        assertTrue(content.contains("00889900"));
        assertTrue(content.contains("500.25"));
    }
}
