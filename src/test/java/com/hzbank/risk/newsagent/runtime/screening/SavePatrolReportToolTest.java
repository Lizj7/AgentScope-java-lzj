package com.hzbank.risk.newsagent.runtime.screening;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.hzbank.risk.newsagent.dto.tripartite.newspatrol.NewsPatrolReportCreateRequest;
import com.hzbank.risk.newsagent.entity.platform.BsgNewsPatrolReportEntity;
import com.hzbank.risk.newsagent.entity.platform.JngAsyncServiceJobEntity;
import com.hzbank.risk.newsagent.mapper.platform.BsgNewsPatrolReportMapper;
import com.hzbank.risk.newsagent.repository.platform.AsyncServiceJobRepository;
import com.hzbank.risk.newsagent.runtime.PublishStageResultTool;
import com.hzbank.risk.newsagent.runtime.RuntimeExecutionContext;
import com.hzbank.risk.newsagent.runtime.RuntimeStateCodec;
import com.hzbank.risk.newsagent.runtime.taskworkspace.StructuredToolResultOffloadMiddleware;
import com.hzbank.risk.newsagent.service.common.persistent.NewsPatrolService;
import com.hzbank.risk.newsagent.service.platform.RuntimeJournalService;
import com.hzbank.risk.newsagent.workflow.platform.WorkflowGuard;
import com.hzbank.risk.newsagent.workflow.platform.WorkflowManifestValidator;
import com.hzbank.risk.newsagent.workflow.platform.WorkflowState;
import io.agentscope.core.agent.RuntimeContext;
import io.agentscope.core.message.Msg;
import io.agentscope.core.message.MsgRole;
import io.agentscope.core.message.ToolResultBlock;
import io.agentscope.core.message.ToolResultState;
import io.agentscope.core.message.ToolUseBlock;
import io.agentscope.core.middleware.ReasoningInput;
import io.agentscope.core.state.AgentState;
import io.agentscope.core.tool.ToolCallParam;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.mockito.ArgumentCaptor;
import reactor.core.publisher.Flux;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.MessageDigest;
import java.time.LocalDate;
import java.util.HexFormat;
import java.util.List;
import java.util.Map;
import java.util.concurrent.atomic.AtomicReference;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class SavePatrolReportToolTest {

    private final ObjectMapper mapper = new ObjectMapper();

    @Test
    void loadsAllRecordsVerifiesSha256AndPersistsWithSessionId(@TempDir Path workDir) throws Exception {
        String content = """
                {
                  "schema_version": "screening_result_v1",
                  "formal_screening_executed": true,
                  "records": [
                    {
                      "cust_no": "C001",
                      "conduction_type": "直接",
                      "used_amt": 100.10,
                      "relation_desc": "舆情直接提及企业",
                      "conduction_path": "债务违约 → 甲集团"
                    },
                    {
                      "cust_no": "C002",
                      "conduction_type": "间接",
                      "used_amt": 200.25,
                      "relation_desc": "甲集团的上游供应商（供应占比35.5%）",
                      "conduction_path": "债务违约 → 甲集团 → 上游供应商 → 乙公司"
                    },
                    {
                      "cust_no": "C002",
                      "conduction_type": "传导",
                      "used_amt": 50.00,
                      "relation_desc": "重复项应忽略",
                      "conduction_path": "重复路径"
                    }
                  ]
                }
                """;
        Path file = workDir.resolve("screening_result.json");
        Files.writeString(file, content, StandardCharsets.UTF_8);
        String digest = sha256(Files.readAllBytes(file));

        var patrolService = mock(NewsPatrolService.class);
        when(patrolService.saveData(any())).thenReturn("patrol-20261220-001");
        var jobRepo = mock(AsyncServiceJobRepository.class);
        when(jobRepo.findLatestCompleted("sess-1", ExecuteCustomerScreeningJobHandler.TOOL_NAME))
                .thenReturn(completedJob(digest));
        var reportMapper = mock(BsgNewsPatrolReportMapper.class);
        when(reportMapper.selectOne(any())).thenReturn(null);

        var tool = new SavePatrolReportTool(patrolService, jobRepo, reportMapper);
        ToolResultBlock result = tool.callAsync(callParam(workDir, "sess-1", Map.of(
                "report_title", "甲集团舆情风险排查分析报告",
                "report_summary", "经四阶段全链路排查，匹配我行信贷客户命中2户，合计用信300.35元。",
                "report_markdown", "1. **舆情事件概述**：测试正文。",
                "warning_date", "2026-12-20",
                "source_batch_no", "B20261220",
                "screening_result_file_ref", "work/screening_result.json"))).block();

        assertNotNull(result);
        assertEquals(ToolResultState.SUCCESS, result.getState());
        JsonNode receipt = mapper.readTree(result.getOutput().get(0).toString().contains("saveStatus")
                ? ((io.agentscope.core.message.TextBlock) result.getOutput().get(0)).getText()
                : "");
        assertEquals("成功", receipt.path("saveStatus").asText());
        assertEquals("patrol-20261220-001", receipt.path("uid").asText());
        assertEquals(2, receipt.path("customerCount").asInt());
        assertEquals("300.35", receipt.path("totalUsedAmt").decimalValue().toPlainString());
        assertEquals("2026-12-20", receipt.path("warningDate").asText());

        ArgumentCaptor<NewsPatrolReportCreateRequest> captor =
                ArgumentCaptor.forClass(NewsPatrolReportCreateRequest.class);
        verify(patrolService).saveData(captor.capture());
        NewsPatrolReportCreateRequest req = captor.getValue();
        assertEquals("sess-1", req.getSessionId());
        assertEquals(LocalDate.of(2026, 12, 20), req.getWarningDate());
        assertEquals(2, req.getCustomers().size());
        assertEquals("C001", req.getCustomers().get(0).getCustomerCode());
        assertEquals("直接", req.getCustomers().get(0).getConductionType());
        assertEquals("舆情直接提及企业", req.getCustomers().get(0).getRelationDesc());
        assertEquals("债务违约 → 甲集团", req.getCustomers().get(0).getConductionPath());
        assertEquals("C002", req.getCustomers().get(1).getCustomerCode());
        assertEquals("间接", req.getCustomers().get(1).getConductionType());
        assertEquals("甲集团的上游供应商（供应占比35.5%）", req.getCustomers().get(1).getRelationDesc());
        assertEquals("债务违约 → 甲集团 → 上游供应商 → 乙公司", req.getCustomers().get(1).getConductionPath());
    }

    @Test
    void rejectsWhenScreeningFileTamperedOrNoCompletedJob(@TempDir Path workDir) throws Exception {
        Path file = workDir.resolve("screening_result.json");
        Files.writeString(file, "{\"records\":[{\"cust_no\":\"C001\",\"conduction_type\":\"直接\"}]}",
                StandardCharsets.UTF_8);
        String originalSha = sha256(Files.readAllBytes(file));
        // 篡改落盘文件内容
        Files.writeString(file, "{\"records\":[{\"cust_no\":\"C999\",\"conduction_type\":\"直接\"}]}",
                StandardCharsets.UTF_8);

        var patrolService = mock(NewsPatrolService.class);
        var jobRepo = mock(AsyncServiceJobRepository.class);
        when(jobRepo.findLatestCompleted("sess-tamper", ExecuteCustomerScreeningJobHandler.TOOL_NAME))
                .thenReturn(completedJob(originalSha));
        var reportMapper = mock(BsgNewsPatrolReportMapper.class);

        var tool = new SavePatrolReportTool(patrolService, jobRepo, reportMapper);
        ToolResultBlock tampered = tool.callAsync(callParam(workDir, "sess-tamper", validInput())).block();

        assertEquals(ToolResultState.ERROR, tampered.getState());
        String tamperedText = ((io.agentscope.core.message.TextBlock) tampered.getOutput().get(0)).getText();
        assertTrue(tamperedText.contains("SHA-256"));
        verify(patrolService, never()).saveData(any());

        // 缺少已完成排查作业记录时同样拦截
        when(jobRepo.findLatestCompleted("sess-nojob", ExecuteCustomerScreeningJobHandler.TOOL_NAME))
                .thenReturn(null);
        ToolResultBlock missingJob = tool.callAsync(callParam(workDir, "sess-nojob", validInput())).block();
        assertEquals(ToolResultState.ERROR, missingJob.getState());
        String missingText = ((io.agentscope.core.message.TextBlock) missingJob.getOutput().get(0)).getText();
        assertTrue(missingText.contains("missing_screening_job"));
        verify(patrolService, never()).saveData(any());
    }

    @Test
    void returnsIdempotentSuccessWhenAlreadySavedAfterSha256VerificationAndStillBlocksTampering(@TempDir Path workDir)
            throws Exception {
        Path file = workDir.resolve("screening_result.json");
        Files.writeString(file, """
                {
                  "records": [
                    {"cust_no": "C001", "conduction_type": "直接", "used_amt": 123.45}
                  ]
                }
                """, StandardCharsets.UTF_8);
        String validSha = sha256(Files.readAllBytes(file));

        var patrolService = mock(NewsPatrolService.class);
        var jobRepo = mock(AsyncServiceJobRepository.class);
        when(jobRepo.findLatestCompleted("sess-dup", ExecuteCustomerScreeningJobHandler.TOOL_NAME))
                .thenReturn(completedJob(validSha));
        var reportMapper = mock(BsgNewsPatrolReportMapper.class);
        var existing = new BsgNewsPatrolReportEntity();
        existing.setUid("patrol-20261220-existing");
        existing.setSessionId("sess-dup");
        existing.setWarningDate(LocalDate.of(2026, 12, 19));
        when(reportMapper.selectOne(any())).thenReturn(existing);

        var tool = new SavePatrolReportTool(patrolService, jobRepo, reportMapper);
        ToolResultBlock result = tool.callAsync(callParam(workDir, "sess-dup", validInput())).block();

        assertEquals(ToolResultState.SUCCESS, result.getState());
        JsonNode body = mapper.readTree(((io.agentscope.core.message.TextBlock) result.getOutput().get(0)).getText());
        assertEquals("已存在（幂等复用）", body.path("saveStatus").asText());
        assertTrue(body.path("alreadySaved").asBoolean());
        assertEquals("patrol-20261220-existing", body.path("uid").asText());
        assertEquals(1, body.path("customerCount").asInt());
        assertEquals("123.45", body.path("totalUsedAmt").decimalValue().toPlainString());
        assertEquals("2026-12-19", body.path("warningDate").asText());
        verify(patrolService, never()).saveData(any());

        // 即使会话已存在报表，若磁盘文件被篡改仍必须先拒绝，严禁绕过 SHA-256 防篡改校验
        Files.writeString(file, "{\"records\":[{\"cust_no\":\"C999\",\"conduction_type\":\"直接\"}]}",
                StandardCharsets.UTF_8);
        ToolResultBlock tampered = tool.callAsync(callParam(workDir, "sess-dup", validInput())).block();
        assertEquals(ToolResultState.ERROR, tampered.getState());
        verify(patrolService, never()).saveData(any());
    }

    @Test
    void rejectsPathTraversalAndAbsoluteScreeningFileRefs(@TempDir Path workDir) throws Exception {
        Path file = workDir.resolve("screening_result.json");
        Files.writeString(file, "{\"records\":[]}", StandardCharsets.UTF_8);
        String validSha = sha256(Files.readAllBytes(file));

        var patrolService = mock(NewsPatrolService.class);
        var jobRepo = mock(AsyncServiceJobRepository.class);
        when(jobRepo.findLatestCompleted("sess-sec", ExecuteCustomerScreeningJobHandler.TOOL_NAME))
                .thenReturn(completedJob(validSha));
        var reportMapper = mock(BsgNewsPatrolReportMapper.class);
        var tool = new SavePatrolReportTool(patrolService, jobRepo, reportMapper);

        for (String badRef : List.of(
                "../screening_result.json",
                "work/../../etc/passwd.json",
                "/etc/passwd",
                "/tmp/outside.json")) {
            Map<String, Object> input = new java.util.LinkedHashMap<>(validInput());
            input.put("screening_result_file_ref", badRef);
            ToolResultBlock res = tool.callAsync(callParam(workDir, "sess-sec", input)).block();
            assertEquals(ToolResultState.ERROR, res.getState(), "非法路径应被拒绝：" + badRef);
        }
        verify(patrolService, never()).saveData(any());
    }

    @Test
    void rejectsSummaryOver300CharsAndInvalidWarningDate(@TempDir Path workDir) {
        var tool = new SavePatrolReportTool(
                mock(NewsPatrolService.class), mock(AsyncServiceJobRepository.class),
                mock(BsgNewsPatrolReportMapper.class));

        Map<String, Object> tooLong = new java.util.LinkedHashMap<>(validInput());
        tooLong.put("report_summary", "摘".repeat(301));
        ToolResultBlock longRes = tool.callAsync(callParam(workDir, "sess-1", tooLong)).block();
        assertEquals(ToolResultState.ERROR, longRes.getState());

        Map<String, Object> badDate = new java.util.LinkedHashMap<>(validInput());
        badDate.put("warning_date", "2026/12/20");
        ToolResultBlock dateRes = tool.callAsync(callParam(workDir, "sess-1", badDate)).block();
        assertEquals(ToolResultState.ERROR, dateRes.getState());
    }

    @Test
    void offloadMiddlewareDoesNotOffloadExecuteCustomerScreeningOrSavePatrolReport(@TempDir Path workDir) {
        var middleware = new StructuredToolResultOffloadMiddleware(workDir, mapper, 1000, 5, 2);
        String largeJson = "{\"sample_records\":[1,2,3,4,5,6,7,8,9,10],\"pad\":\"" + "x".repeat(1500) + "\"}";
        var msg = Msg.builder()
                .role(MsgRole.TOOL)
                .content(List.of(
                        ToolResultBlock.text(largeJson).withIdAndName("c1", "ExecuteCustomerScreening")
                                .withState(ToolResultState.SUCCESS),
                        ToolResultBlock.text(largeJson).withIdAndName("c2", "SavePatrolReport")
                                .withState(ToolResultState.SUCCESS)))
                .build();
        var captured = new AtomicReference<ReasoningInput>();
        middleware.onReasoning(null, null, new ReasoningInput(List.of(msg), List.of(), null), in -> {
            captured.set(in);
            return Flux.empty();
        }).blockLast();
        assertEquals(List.of(msg), captured.get().messages());
    }

    @Test
    void publishStageResultSafelyHydratesScreeningResultJsonAndPreservesUid(@TempDir Path workDir) throws Exception {
        Files.writeString(workDir.resolve("screening_result.json"), """
                {
                  "schema_version": "screening_result_v1",
                  "formal_screening_executed": true,
                  "summary": {"total_customers": 1, "total_used_amt": 100.00},
                  "records": [{"cust_no": "C001", "conduction_type": "直接", "used_amt": 100.00}]
                }
                """, StandardCharsets.UTF_8);

        var spec = new WorkflowManifestValidator().parse("""
                ---
                workflow:
                  version: 1
                  initial: final_report_and_save
                  stages:
                    final_report_and_save:
                      terminal: true
                      exit_requires:
                        tools: [ExecuteCustomerScreening, SavePatrolReport]
                        stage_output: true
                ---
                """);
        var guard = new WorkflowGuard(spec, WorkflowState.initial("final_report_and_save"));
        var journal = mock(RuntimeJournalService.class);
        var execCtx = new RuntimeExecutionContext(
                "sess-pub", "run-pub", guard, new RuntimeStateCodec(mapper), journal, mapper,
                mapper.createObjectNode(), workDir, null, Map.of());
        var runtimeCtx = RuntimeContext.builder()
                .userId("platform").sessionId("sess-pub")
                .agentState(AgentState.builder().userId("platform").sessionId("sess-pub").build())
                .put(RuntimeExecutionContext.class, execCtx)
                .build();

        Map<String, Object> input = Map.of(
                "stage_code", "final_report_and_save",
                "stage_name", "结果产出与落库",
                "summary", "匹配宽表命中 **1 户**，合计用信 **100.00 元**，已落库。",
                "content_markdown", "### 落库回执\n落库成功。",
                "artifact_file_ref", "work/screening_result.json",
                "data", Map.of("uid", "patrol-20261220-xyz", "saveStatus", "成功"));
        ToolCallParam param = ToolCallParam.builder()
                .toolUseBlock(ToolUseBlock.builder().id("pub-1").name("PublishStageResult").input(input).build())
                .input(input)
                .runtimeContext(runtimeCtx)
                .build();

        ToolResultBlock block = new PublishStageResultTool().callAsync(param).block();
        assertEquals(ToolResultState.SUCCESS, block.getState());

        ArgumentCaptor<Object> dataCaptor = ArgumentCaptor.forClass(Object.class);
        verify(journal).persistStageResult(
                anyString(), eq("sess-pub"), eq("run-pub"), eq("final_report_and_save"),
                anyString(), anyString(), anyString(), anyString(), dataCaptor.capture(), any(), any());
        JsonNode hydratedData = mapper.valueToTree(dataCaptor.getValue());
        assertEquals("patrol-20261220-xyz", hydratedData.path("uid").asText());
        assertEquals("work/screening_result.json", hydratedData.path("artifact_file_ref").asText());
        assertEquals(1, hydratedData.path("records").size());
        assertTrue(new com.hzbank.risk.newsagent.config.platform.PlatformProperties()
                .getRuntimeAutoAllowTools().contains("SavePatrolReport"));
    }

    private ToolCallParam callParam(Path workDir, String sessionId, Map<String, Object> input) {
        var execCtx = new RuntimeExecutionContext(
                sessionId, "run-1", null, null, null, mapper, null, workDir, null, Map.of());
        var runtimeCtx = RuntimeContext.builder()
                .userId("platform").sessionId(sessionId)
                .agentState(AgentState.builder().userId("platform").sessionId(sessionId).build())
                .put(RuntimeExecutionContext.class, execCtx)
                .build();
        return ToolCallParam.builder()
                .toolUseBlock(ToolUseBlock.builder().id("call-save").name("SavePatrolReport").input(input).build())
                .input(input)
                .runtimeContext(runtimeCtx)
                .build();
    }

    private Map<String, Object> validInput() {
        return Map.of(
                "report_title", "测试排查报告",
                "report_summary", "测试摘要",
                "report_markdown", "1. **舆情事件概述**：测试。",
                "warning_date", "2026-12-20",
                "screening_result_file_ref", "work/screening_result.json");
    }

    private JngAsyncServiceJobEntity completedJob(String sha256) {
        var job = new JngAsyncServiceJobEntity();
        job.setId("ajob-1");
        job.setToolName(ExecuteCustomerScreeningJobHandler.TOOL_NAME);
        job.setResultFileRef("work/screening_result.json");
        job.setResultSha256(sha256);
        return job;
    }

    private static String sha256(byte[] bytes) throws Exception {
        return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(bytes));
    }
}
