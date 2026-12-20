package com.hzbank.risk.newsagent.runtime.screening;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.hzbank.risk.newsagent.common.platform.constant.RecordStatus;
import com.hzbank.risk.newsagent.config.platform.OpenAIModelFactory;
import com.hzbank.risk.newsagent.config.platform.PlatformProperties;
import com.hzbank.risk.newsagent.config.platform.SandboxProperties;
import com.hzbank.risk.newsagent.config.platform.ScreeningProperties;
import com.hzbank.risk.newsagent.dto.tripartite.newspatrol.NewsPatrolReportCreateRequest;
import com.hzbank.risk.newsagent.dto.tripartite.newsupdown.NewsCustUpdownRelationItem;
import com.hzbank.risk.newsagent.dto.tripartite.relaatlas.RelaAtlasNode;
import com.hzbank.risk.newsagent.dto.tripartite.relaatlas.RelaAtlasReturnObject;
import com.hzbank.risk.newsagent.dto.tripartite.riskprofile.RiskProfileBatchCustInfoResult;
import com.hzbank.risk.newsagent.dto.tripartite.riskprofile.RiskProfileCustInfo;
import com.hzbank.risk.newsagent.entity.platform.BsgNewsPatrolReportEntity;
import com.hzbank.risk.newsagent.entity.platform.JngAsyncServiceJobEntity;
import com.hzbank.risk.newsagent.mapper.platform.BsgNewsPatrolReportMapper;
import com.hzbank.risk.newsagent.repository.platform.AsyncServiceJobRepository;
import com.hzbank.risk.newsagent.repository.platform.RuntimeConfigurationRepository;
import com.hzbank.risk.newsagent.runtime.AgentScopeRuntime;
import com.hzbank.risk.newsagent.runtime.HumanInteractionContractService;
import com.hzbank.risk.newsagent.runtime.McpClientFactory;
import com.hzbank.risk.newsagent.runtime.RuntimeModels.AgentDefinition;
import com.hzbank.risk.newsagent.runtime.RuntimeModels.ExternalResult;
import com.hzbank.risk.newsagent.runtime.RuntimeModels.RuntimeCheckpoint;
import com.hzbank.risk.newsagent.runtime.RuntimeModels.RuntimeResult;
import com.hzbank.risk.newsagent.runtime.RuntimeModels.SkillPackage;
import com.hzbank.risk.newsagent.runtime.RuntimeStateCodec;
import com.hzbank.risk.newsagent.runtime.SessionExecutionCoordinator;
import com.hzbank.risk.newsagent.runtime.SessionPinnedSkillRepository;
import com.hzbank.risk.newsagent.runtime.SkillPackageMaterializer;
import com.hzbank.risk.newsagent.runtime.async.AsyncJobContext;
import com.hzbank.risk.newsagent.runtime.async.AsyncJobOutcome;
import com.hzbank.risk.newsagent.runtime.async.AsyncServiceJobRegistry;
import com.hzbank.risk.newsagent.service.common.persistent.NewsCustUpdownRelationService;
import com.hzbank.risk.newsagent.service.common.persistent.NewsPatrolService;
import com.hzbank.risk.newsagent.service.common.persistent.RiskProfileSnapshotService;
import com.hzbank.risk.newsagent.service.platform.RuntimeJournalService;
import com.hzbank.risk.newsagent.service.screening.CustomerLookupAdapter;
import com.hzbank.risk.newsagent.service.screening.CustomerLookupAdapter.LookupResult;
import com.hzbank.risk.newsagent.service.screening.CustomerScreeningService;
import com.hzbank.risk.newsagent.service.screening.RelationAtlasAdapter;
import com.hzbank.risk.newsagent.workflow.platform.WorkflowManifestValidator;
import com.hzbank.risk.newsagent.workflow.platform.WorkflowState;
import io.agentscope.core.message.TextBlock;
import io.agentscope.core.message.ToolUseBlock;
import io.agentscope.core.model.ChatResponse;
import io.agentscope.core.tool.Toolkit;
import io.agentscope.extensions.model.openai.OpenAIChatModel;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.mockito.ArgumentCaptor;
import org.springframework.test.util.ReflectionTestUtils;
import reactor.core.publisher.Flux;

import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicReference;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/** 阶段四受控按需挂载与端到端 Mock Harness 异步挂起 → 排查落盘 → 恢复落库闭环验证。 */
class Stage4ScreeningHarnessE2ETest {

    private final ObjectMapper mapper = new ObjectMapper();
    private final RuntimeStateCodec codec = new RuntimeStateCodec(mapper);

    private final WorkflowManifestValidator.WorkflowSpec stage4Spec = new WorkflowManifestValidator().parse("""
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

    private final WorkflowManifestValidator.WorkflowSpec undeclaredSpec = new WorkflowManifestValidator().parse("""
            ---
            workflow:
              version: 1
              initial: plain
              stages:
                plain:
                  terminal: true
                  exit_requires:
                    tools: [bd_search]
                    stage_output: true
            ---
            """);

    @Test
    void controlledToolsAreMountedOnlyWhenDeclaredInExitRequires() {
        var screeningHandler = new ExecuteCustomerScreeningJobHandler(mock(CustomerScreeningService.class));
        var saveProvider = new SavePatrolReportToolProvider(
                mock(NewsPatrolService.class),
                mock(AsyncServiceJobRepository.class),
                mock(BsgNewsPatrolReportMapper.class));
        var registry = new AsyncServiceJobRegistry(List.of(screeningHandler), List.of(saveProvider));

        Toolkit undeclared = new Toolkit();
        registry.mount(undeclared, undeclaredSpec);
        assertFalse(undeclared.getToolNames().contains("ExecuteCustomerScreening"));
        assertFalse(undeclared.getToolNames().contains("SavePatrolReport"));

        Toolkit freeMode = new Toolkit();
        registry.mount(freeMode, null);
        assertTrue(freeMode.getToolNames().isEmpty());

        Toolkit declared = new Toolkit();
        registry.mount(declared, stage4Spec);
        assertEquals(Set.of("ExecuteCustomerScreening", "SavePatrolReport"), Set.copyOf(declared.getToolNames()));
    }

    @Test
    void endToEndMockHarnessSuspendsExecutesScreeningAndResumesToSavePatrolReport(@TempDir Path root)
            throws Exception {
        Path workDir = root.resolve("work");
        Files.createDirectories(workDir);
        Files.writeString(workDir.resolve("transmission_output.json"), """
                {
                  "analysis_status": "完成",
                  "results": [
                    {
                      "source_card_id": "ev-1",
                      "formal_screening_allowed": true,
                      "affected_enterprises": [
                        {
                          "identification_status": "具名",
                          "canonical_name": "甲核心企业",
                          "name": "甲核心企业",
                          "impact_degree": "直接",
                          "chain": {"steps": ["事件触发", "甲核心企业违约"]}
                        }
                      ],
                      "affected_industries": []
                    }
                  ]
                }
                """, StandardCharsets.UTF_8);

        // 装配真实 CustomerScreeningService + ExecuteCustomerScreeningJobHandler + SavePatrolReportToolProvider
        var lookup = mock(CustomerLookupAdapter.class);
        when(lookup.lookupByName("甲核心企业")).thenReturn(Optional.of(new LookupResult("C001", "甲核心企业")));
        var snapshot = mock(RiskProfileSnapshotService.class);
        when(snapshot.batchQueryCustInfoByCustNos(anyList())).thenReturn(RiskProfileBatchCustInfoResult.builder()
                .requestedCount(2).foundCount(2)
                .records(List.of(
                        RiskProfileCustInfo.builder().custNo("C001").custName("甲核心企业")
                                .usedAmt(new BigDecimal("1000.00")).build(),
                        RiskProfileCustInfo.builder().custNo("C002").custName("乙关联企业")
                                .usedAmt(new BigDecimal("500.50")).build()))
                .notFoundCustNos(List.of())
                .build());
        var updown = mock(NewsCustUpdownRelationService.class);
        when(updown.queryByCustNos(anyList())).thenReturn(List.of(
                NewsCustUpdownRelationItem.builder()
                        .custNo("C001").custName("甲核心企业")
                        .relatedCompanyCustNo("C002").relatedCompanyName("乙关联企业")
                        .relationTypeName("上游供应商").build()));
        var atlas = mock(RelationAtlasAdapter.class);
        when(atlas.queryRelaData("C001")).thenReturn(RelaAtlasReturnObject.builder()
                .nodes(List.of(RelaAtlasNode.builder().custNo("C001").hopDistance(0).build()))
                .edges(List.of()).build());

        var screeningService = new CustomerScreeningService(
                new ScreeningProperties(), new SandboxProperties(), lookup, snapshot, updown, atlas, mapper);
        var screeningHandler = new ExecuteCustomerScreeningJobHandler(screeningService);

        var patrolService = mock(NewsPatrolService.class);
        when(patrolService.saveData(any())).thenReturn("patrol-20261220-e2e");
        var jobRepo = mock(AsyncServiceJobRepository.class);
        var reportMapper = mock(BsgNewsPatrolReportMapper.class);
        when(reportMapper.selectOne(any())).thenReturn(null);
        var saveProvider = new SavePatrolReportToolProvider(patrolService, jobRepo, reportMapper);
        var registry = new AsyncServiceJobRegistry(List.of(screeningHandler), List.of(saveProvider));

        // 装配真实 AgentScopeRuntime
        var properties = new PlatformProperties();
        properties.setLlmApiKey("test-key");
        properties.setLlmModel("model");
        var sandbox = mock(SandboxProperties.class);
        var configuration = mock(RuntimeConfigurationRepository.class);
        var definition = new AgentDefinition("agent-stage4", "stage4", "rules", "model", 0.0, 10,
                List.of(new SkillPackage("s", "v", 1, "flow", "flow", "orchestrator", "flow", "", List.of())),
                List.of());
        var binding = mapper.createArrayNode();
        when(configuration.findPinnedAgent("agent-stage4", binding)).thenReturn(definition);
        var materializer = mock(SkillPackageMaterializer.class);
        when(materializer.resolveTaskRootDir(any(), any(), any())).thenReturn(root);
        var mcps = mock(McpClientFactory.class);
        var connected = mock(McpClientFactory.ConnectedMcps.class);
        when(mcps.connect(any(), any(), any(), any(), any())).thenReturn(connected);
        var journal = mock(RuntimeJournalService.class);
        var runtime = new AgentScopeRuntime(properties, sandbox, configuration, materializer,
                mock(SessionPinnedSkillRepository.class), mcps, codec, journal,
                mock(HumanInteractionContractService.class), mapper, registry);
        ReflectionTestUtils.setField(runtime, "executionCoordinator", mock(SessionExecutionCoordinator.class));

        // 构造 Mock LLM：
        // Call 1 -> 调用 ExecuteCustomerScreening（触发异步挂起）
        // Call 2 -> 恢复轮收到排查摘要后调用 SavePatrolReport
        // Call 3 -> 收到落库 uid 后调用 PublishStageResult(artifact_file_ref="work/screening_result.json")
        // Call 4 -> 输出最终答复
        var model = mock(OpenAIChatModel.class);
        when(model.getModelName()).thenReturn("model");
        AtomicInteger callSeq = new AtomicInteger(0);
        when(model.stream(any(), any(), any())).thenAnswer(inv -> {
            int step = callSeq.incrementAndGet();
            if (step == 1) {
                var call = ToolUseBlock.builder().id("call-screen").name("ExecuteCustomerScreening")
                        .input(Map.of("transmission_artifact_ref", "work/transmission_output.json"))
                        .content("{\"transmission_artifact_ref\":\"work/transmission_output.json\"}").build();
                return Flux.just(ChatResponse.builder().id("reply-1").content(List.of(call)).build());
            }
            if (step == 2) {
                Map<String, Object> saveArgs = Map.of(
                        "report_title", "甲核心企业风险排查分析报告",
                        "report_summary", "匹配我行信贷客户命中2户，合计用信1500.50元。",
                        "report_markdown", "1. **舆情事件概述**：甲核心企业违约。",
                        "warning_date", "2026-12-20",
                        "screening_result_file_ref", "work/screening_result.json");
                var call = ToolUseBlock.builder().id("call-save").name("SavePatrolReport")
                        .input(saveArgs).content(mapper.writeValueAsString(saveArgs)).build();
                return Flux.just(ChatResponse.builder().id("reply-2").content(List.of(call)).build());
            }
            if (step == 3) {
                Map<String, Object> pubArgs = Map.of(
                        "stage_code", "final_report_and_save",
                        "stage_name", "结果产出与落库",
                        "summary", "匹配宽表命中 **2 户**，合计用信 **1500.50 元**，已落库。",
                        "content_markdown", "### 落库回执\nUID: patrol-20261220-e2e",
                        "artifact_file_ref", "work/screening_result.json",
                        "data", Map.of("uid", "patrol-20261220-e2e", "saveStatus", "成功"));
                var call = ToolUseBlock.builder().id("call-pub").name("PublishStageResult")
                        .input(pubArgs).content(mapper.writeValueAsString(pubArgs)).build();
                return Flux.just(ChatResponse.builder().id("reply-3").content(List.of(call)).build());
            }
            return Flux.just(ChatResponse.builder().id("reply-4")
                    .content(List.of(TextBlock.builder().text("排查与落库全部完成。").build())).build());
        });

        try (var factory = mockStatic(OpenAIModelFactory.class)) {
            factory.when(() -> OpenAIModelFactory.create(properties, "model", 0.0, true, "sess-e2e"))
                    .thenReturn(model);

            // 1. 首轮执行：模型发起 ExecuteCustomerScreening 后进入 WAITING_ASYNC_JOB
            var initialCheckpoint = new RuntimeCheckpoint(
                    "sess-e2e", "run-1", "agent-stage4", null, null, "开始阶段四排查",
                    codec.emptyEnvelope(), mapper.valueToTree(stage4Spec),
                    mapper.valueToTree(WorkflowState.initial("final_report_and_save")), binding, null);
            RuntimeResult paused = runtime.registeringExecute(initialCheckpoint, agent -> {
                assertTrue(agent.getToolkit().getToolNames().contains("ExecuteCustomerScreening"));
                assertTrue(agent.getToolkit().getToolNames().contains("SavePatrolReport"));
            });
            assertEquals(RecordStatus.WAITING_ASYNC_JOB, paused.status());
            assertNotNull(paused.pendingAsyncJob());
            assertEquals("ExecuteCustomerScreening", paused.pendingAsyncJob().toolName());
            verify(connected).close();

            // 2. 后台执行真实 ExecuteCustomerScreeningJobHandler，落盘 work/screening_result.json 并产生 SHA-256
            AsyncJobOutcome outcome = screeningHandler.execute(new AsyncJobContext() {
                @Override
                public String jobId() {
                    return "ajob-e2e";
                }

                @Override
                public String sessionId() {
                    return "sess-e2e";
                }

                @Override
                public String runId() {
                    return "run-1";
                }

                @Override
                public Path taskWorkDir() {
                    return workDir;
                }

                @Override
                public void reportProgress(String step, int completed, int total, String message) {
                }

                @Override
                public boolean isCancelled() {
                    return false;
                }
            }, paused.pendingAsyncJob().request());

            assertEquals("work/screening_result.json", outcome.resultFileRef());
            assertTrue(Files.isRegularFile(workDir.resolve("screening_result.json")));

            // 模拟已完成异步作业记录入库，供恢复轮 SavePatrolReport 做 SHA-256 核对
            var completedJob = new JngAsyncServiceJobEntity();
            completedJob.setId("ajob-e2e");
            completedJob.setSessionId("sess-e2e");
            completedJob.setToolName(ExecuteCustomerScreeningJobHandler.TOOL_NAME);
            completedJob.setStatus(RecordStatus.COMPLETED);
            completedJob.setResultFileRef(outcome.resultFileRef());
            completedJob.setResultSha256(outcome.resultSha256());
            when(jobRepo.findLatestCompleted("sess-e2e", ExecuteCustomerScreeningJobHandler.TOOL_NAME))
                    .thenReturn(completedJob);

            // 3. 恢复轮执行（即使 sandbox.isEnabled=true 也自动以只读模式恢复，不建容器）
            when(sandbox.isEnabled()).thenReturn(true);
            var receiptJson = mapper.createObjectNode()
                    .put("job_id", "ajob-e2e")
                    .put("result_file_ref", outcome.resultFileRef())
                    .put("result_sha256", outcome.resultSha256());
            receiptJson.set("summary_json", outcome.summaryJson());
            var externalResult = new ExternalResult(
                    null, paused.pendingAsyncJob().replyId(), paused.pendingAsyncJob().toolCallId(),
                    "ExecuteCustomerScreening", receiptJson, paused.stateJson(), paused.workflowStateJson(),
                    "final_report_and_save", "async_service_job", "ajob-e2e");
            var resumeCheckpoint = new RuntimeCheckpoint(
                    "sess-e2e", "run-2", "agent-stage4", null, null, "开始阶段四排查",
                    paused.stateJson(), initialCheckpoint.workflowSpec(), paused.workflowStateJson(),
                    binding, externalResult);

            RuntimeResult finished = runtime.registeringExecute(resumeCheckpoint, agent -> {
                Set<String> tools = Set.copyOf(agent.getToolkit().getToolNames());
                assertTrue(tools.contains("SavePatrolReport"));
                assertTrue(tools.contains("read_file"));
                assertFalse(tools.contains("execute"));
            });

            assertEquals(RecordStatus.SUCCEEDED, finished.status());
            assertEquals("排查与落库全部完成。", finished.outputText());

            // 验证 SavePatrolReport 自动从磁盘读出全部 2 户客户并携带 sessionId、relationDesc 与 conductionPath 落库
            ArgumentCaptor<NewsPatrolReportCreateRequest> saveCaptor =
                    ArgumentCaptor.forClass(NewsPatrolReportCreateRequest.class);
            verify(patrolService).saveData(saveCaptor.capture());
            assertEquals("sess-e2e", saveCaptor.getValue().getSessionId());
            assertEquals(2, saveCaptor.getValue().getCustomers().size());
            assertTrue(saveCaptor.getValue().getCustomers().get(0).getRelationDesc().contains("舆情直接提及企业"));
            assertTrue(saveCaptor.getValue().getCustomers().get(0).getConductionPath().contains("甲核心企业违约"));
            assertTrue(saveCaptor.getValue().getCustomers().get(1).getRelationDesc().contains("甲核心企业的上游供应商"));
            assertTrue(saveCaptor.getValue().getCustomers().get(1).getConductionPath().contains("乙关联企业"));

            // 验证终态 PublishStageResult 水合了 screening_result.json 且保留 uid
            ArgumentCaptor<Object> stageDataCaptor = ArgumentCaptor.forClass(Object.class);
            verify(journal).persistStageResult(
                    anyString(), eq("sess-e2e"), eq("run-2"), eq("final_report_and_save"),
                    anyString(), anyString(), anyString(), anyString(), stageDataCaptor.capture(), any(), any());
            JsonNode stageData = mapper.valueToTree(stageDataCaptor.getValue());
            assertEquals("patrol-20261220-e2e", stageData.path("uid").asText());
            assertEquals(2, stageData.path("records").size());
        }
    }

    @Test
    void resumeRetryAfterSaveSucceedsIdempotentlyWithoutDuplicateWriteAndFinishesWorkflow(@TempDir Path root)
            throws Exception {
        Path workDir = root.resolve("work");
        Files.createDirectories(workDir);
        Files.writeString(workDir.resolve("transmission_output.json"), """
                {
                  "analysis_status": "完成",
                  "results": [
                    {
                      "source_card_id": "ev-retry",
                      "formal_screening_allowed": true,
                      "affected_enterprises": [
                        {
                          "identification_status": "具名",
                          "canonical_name": "重试核心企业",
                          "name": "重试核心企业",
                          "impact_degree": "直接",
                          "chain": {"steps": ["舆情爆发", "重试核心企业承压"]}
                        }
                      ],
                      "affected_industries": []
                    }
                  ]
                }
                """, StandardCharsets.UTF_8);

        var lookup = mock(CustomerLookupAdapter.class);
        when(lookup.lookupByName("重试核心企业")).thenReturn(Optional.of(new LookupResult("C101", "重试核心企业")));
        var snapshot = mock(RiskProfileSnapshotService.class);
        when(snapshot.batchQueryCustInfoByCustNos(anyList())).thenReturn(RiskProfileBatchCustInfoResult.builder()
                .requestedCount(1).foundCount(1)
                .records(List.of(RiskProfileCustInfo.builder()
                        .custNo("C101").custName("重试核心企业").usedAmt(new BigDecimal("888.88")).build()))
                .notFoundCustNos(List.of()).build());
        var updown = mock(NewsCustUpdownRelationService.class);
        when(updown.queryByCustNos(anyList())).thenReturn(List.of());
        var atlas = mock(RelationAtlasAdapter.class);
        when(atlas.queryRelaData("C101")).thenReturn(RelaAtlasReturnObject.builder()
                .nodes(List.of()).edges(List.of()).build());

        var screeningService = new CustomerScreeningService(
                new ScreeningProperties(), new SandboxProperties(), lookup, snapshot, updown, atlas, mapper);
        var screeningHandler = new ExecuteCustomerScreeningJobHandler(screeningService);

        // 模拟真实数据库表状态：首次 saveData 后保存记录，重试恢复轮查表即可命中已落库记录
        AtomicReference<BsgNewsPatrolReportEntity> persistedReport = new AtomicReference<>();
        var patrolService = mock(NewsPatrolService.class);
        when(patrolService.saveData(any())).thenAnswer(inv -> {
            NewsPatrolReportCreateRequest req = inv.getArgument(0);
            var entity = new BsgNewsPatrolReportEntity();
            entity.setUid("patrol-20261220-retry-uid");
            entity.setSessionId(req.getSessionId());
            entity.setWarningDate(req.getWarningDate());
            persistedReport.set(entity);
            return entity.getUid();
        });
        var reportMapper = mock(BsgNewsPatrolReportMapper.class);
        when(reportMapper.selectOne(any())).thenAnswer(inv -> persistedReport.get());
        var jobRepo = mock(AsyncServiceJobRepository.class);
        var saveProvider = new SavePatrolReportToolProvider(patrolService, jobRepo, reportMapper);
        var registry = new AsyncServiceJobRegistry(List.of(screeningHandler), List.of(saveProvider));

        var properties = new PlatformProperties();
        properties.setLlmApiKey("test-key");
        properties.setLlmModel("model");
        var sandbox = mock(SandboxProperties.class);
        var configuration = mock(RuntimeConfigurationRepository.class);
        var definition = new AgentDefinition("agent-retry", "stage4", "rules", "model", 0.0, 10,
                List.of(new SkillPackage("s", "v", 1, "flow", "flow", "orchestrator", "flow", "", List.of())),
                List.of());
        var binding = mapper.createArrayNode();
        when(configuration.findPinnedAgent("agent-retry", binding)).thenReturn(definition);
        var materializer = mock(SkillPackageMaterializer.class);
        when(materializer.resolveTaskRootDir(any(), any(), any())).thenReturn(root);
        var mcps = mock(McpClientFactory.class);
        when(mcps.connect(any(), any(), any(), any(), any())).thenReturn(mock(McpClientFactory.ConnectedMcps.class));
        var journal = mock(RuntimeJournalService.class);
        var runtime = new AgentScopeRuntime(properties, sandbox, configuration, materializer,
                mock(SessionPinnedSkillRepository.class), mcps, codec, journal,
                mock(HumanInteractionContractService.class), mapper, registry);
        ReflectionTestUtils.setField(runtime, "executionCoordinator", mock(SessionExecutionCoordinator.class));

        Map<String, Object> saveArgs = Map.of(
                "report_title", "重试核心企业风险排查分析报告",
                "report_summary", "匹配我行信贷客户命中1户，合计用信888.88元。",
                "report_markdown", "1. **舆情事件概述**：重试验证。",
                "warning_date", "2026-12-20",
                "screening_result_file_ref", "work/screening_result.json");
        Map<String, Object> pubArgs = Map.of(
                "stage_code", "final_report_and_save",
                "stage_name", "结果产出与落库",
                "summary", "匹配宽表命中 **1 户**，合计用信 **888.88 元**，已落库。",
                "content_markdown", "### 落库回执\nUID: patrol-20261220-retry-uid",
                "artifact_file_ref", "work/screening_result.json",
                "data", Map.of("uid", "patrol-20261220-retry-uid", "saveStatus", "已存在（幂等复用）"));

        // 1. 首轮调用 ExecuteCustomerScreening 挂起，并执行异步排查落盘
        var model = mock(OpenAIChatModel.class);
        when(model.getModelName()).thenReturn("model");
        AtomicInteger callSeq = new AtomicInteger(0);
        when(model.stream(any(), any(), any())).thenAnswer(inv -> {
            int step = callSeq.incrementAndGet();
            if (step == 1) {
                var call = ToolUseBlock.builder().id("call-screen").name("ExecuteCustomerScreening")
                        .input(Map.of()).content("{}").build();
                return Flux.just(ChatResponse.builder().id("r1").content(List.of(call)).build());
            }
            if (step == 2) {
                // 第 1 次恢复轮：调用 SavePatrolReport 落库成功
                var call = ToolUseBlock.builder().id("call-save-1").name("SavePatrolReport")
                        .input(saveArgs).content(mapper.writeValueAsString(saveArgs)).build();
                return Flux.just(ChatResponse.builder().id("r2").content(List.of(call)).build());
            }
            if (step == 3) {
                // 第 1 次恢复轮在落库后发生模型中断失败
                return Flux.error(new IllegalStateException("LLM gateway transient failure"));
            }
            if (step == 4) {
                // 第 2 次重试恢复轮（从检查点重放）：再次调用 SavePatrolReport，应幂等返回 SUCCESS 且不二次写库
                var call = ToolUseBlock.builder().id("call-save-2").name("SavePatrolReport")
                        .input(saveArgs).content(mapper.writeValueAsString(saveArgs)).build();
                return Flux.just(ChatResponse.builder().id("r4").content(List.of(call)).build());
            }
            if (step == 5) {
                var call = ToolUseBlock.builder().id("call-pub").name("PublishStageResult")
                        .input(pubArgs).content(mapper.writeValueAsString(pubArgs)).build();
                return Flux.just(ChatResponse.builder().id("r5").content(List.of(call)).build());
            }
            return Flux.just(ChatResponse.builder().id("r6")
                    .content(List.of(TextBlock.builder().text("重试恢复后幂等完成。").build())).build());
        });

        try (var factory = mockStatic(OpenAIModelFactory.class)) {
            factory.when(() -> OpenAIModelFactory.create(properties, "model", 0.0, true, "sess-retry"))
                    .thenReturn(model);

            var initCheckpoint = new RuntimeCheckpoint(
                    "sess-retry", "run-1", "agent-retry", null, null, "排查",
                    codec.emptyEnvelope(), mapper.valueToTree(stage4Spec),
                    mapper.valueToTree(WorkflowState.initial("final_report_and_save")), binding, null);
            RuntimeResult paused = runtime.registeringExecute(initCheckpoint, agent -> {});
            assertEquals(RecordStatus.WAITING_ASYNC_JOB, paused.status());

            AsyncJobOutcome outcome = screeningHandler.execute(new AsyncJobContext() {
                @Override
                public String jobId() {
                    return "ajob-retry";
                }

                @Override
                public String sessionId() {
                    return "sess-retry";
                }

                @Override
                public String runId() {
                    return "run-1";
                }

                @Override
                public Path taskWorkDir() {
                    return workDir;
                }

                @Override
                public void reportProgress(String step, int completed, int total, String message) {
                }

                @Override
                public boolean isCancelled() {
                    return false;
                }
            }, paused.pendingAsyncJob().request());

            var completedJob = new JngAsyncServiceJobEntity();
            completedJob.setId("ajob-retry");
            completedJob.setSessionId("sess-retry");
            completedJob.setToolName(ExecuteCustomerScreeningJobHandler.TOOL_NAME);
            completedJob.setStatus(RecordStatus.COMPLETED);
            completedJob.setResultFileRef(outcome.resultFileRef());
            completedJob.setResultSha256(outcome.resultSha256());
            when(jobRepo.findLatestCompleted("sess-retry", ExecuteCustomerScreeningJobHandler.TOOL_NAME))
                    .thenReturn(completedJob);

            var receiptJson = mapper.createObjectNode()
                    .put("job_id", "ajob-retry")
                    .put("result_file_ref", outcome.resultFileRef())
                    .put("result_sha256", outcome.resultSha256());
            receiptJson.set("summary_json", outcome.summaryJson());
            var externalResult = new ExternalResult(
                    null, paused.pendingAsyncJob().replyId(), paused.pendingAsyncJob().toolCallId(),
                    "ExecuteCustomerScreening", receiptJson, paused.stateJson(), paused.workflowStateJson(),
                    "final_report_and_save", "async_service_job", "ajob-retry");

            // 2. 第 1 次恢复轮：SavePatrolReport 成功落库后，在 PublishStageResult 前因瞬时错误中断
            var firstResume = new RuntimeCheckpoint(
                    "sess-retry", "run-2", "agent-retry", null, null, "排查",
                    paused.stateJson(), initCheckpoint.workflowSpec(), paused.workflowStateJson(),
                    binding, externalResult);
            assertThrows(IllegalStateException.class, () -> runtime.registeringExecute(firstResume, agent -> {}));
            assertNotNull(persistedReport.get());
            assertEquals(LocalDate.of(2026, 12, 20), persistedReport.get().getWarningDate());
            verify(patrolService, times(1)).saveData(any());

            // 3. 第 2 次重试恢复轮（从相同异步检查点续跑）：SavePatrolReport 幂等返回 SUCCESS 不二次写库，WorkflowGuard 顺利收敛
            var retryResume = new RuntimeCheckpoint(
                    "sess-retry", "run-3", "agent-retry", null, null, "排查",
                    paused.stateJson(), initCheckpoint.workflowSpec(), paused.workflowStateJson(),
                    binding, externalResult);
            RuntimeResult finished = runtime.registeringExecute(retryResume, agent -> {});

            assertEquals(RecordStatus.SUCCEEDED, finished.status());
            assertEquals("重试恢复后幂等完成。", finished.outputText());
            verify(patrolService, times(1)).saveData(any());
        }
    }
}
