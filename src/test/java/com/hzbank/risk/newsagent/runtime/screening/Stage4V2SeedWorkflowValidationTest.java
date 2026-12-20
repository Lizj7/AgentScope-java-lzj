package com.hzbank.risk.newsagent.runtime.screening;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.hzbank.risk.newsagent.config.platform.OpenAIModelFactory;
import com.hzbank.risk.newsagent.config.platform.PlatformProperties;
import com.hzbank.risk.newsagent.config.platform.SandboxProperties;
import com.hzbank.risk.newsagent.mapper.platform.BsgNewsPatrolReportMapper;
import com.hzbank.risk.newsagent.repository.platform.AsyncServiceJobRepository;
import com.hzbank.risk.newsagent.repository.platform.RuntimeConfigurationRepository;
import com.hzbank.risk.newsagent.runtime.AgentScopeRuntime;
import com.hzbank.risk.newsagent.runtime.HumanInteractionContractService;
import com.hzbank.risk.newsagent.runtime.McpClientFactory;
import com.hzbank.risk.newsagent.runtime.RuntimeModels.AgentDefinition;
import com.hzbank.risk.newsagent.runtime.RuntimeModels.ExternalResult;
import com.hzbank.risk.newsagent.runtime.RuntimeModels.RuntimeCheckpoint;
import com.hzbank.risk.newsagent.runtime.RuntimeModels.SkillAsset;
import com.hzbank.risk.newsagent.runtime.RuntimeModels.SkillPackage;
import com.hzbank.risk.newsagent.runtime.RuntimeStateCodec;
import com.hzbank.risk.newsagent.runtime.SessionExecutionCoordinator;
import com.hzbank.risk.newsagent.runtime.SessionPinnedSkillRepository;
import com.hzbank.risk.newsagent.runtime.SkillAssetIntegrityValidator;
import com.hzbank.risk.newsagent.runtime.SkillPackageMaterializer;
import com.hzbank.risk.newsagent.runtime.async.AsyncServiceJobRegistry;
import com.hzbank.risk.newsagent.service.common.persistent.NewsPatrolService;
import com.hzbank.risk.newsagent.service.platform.RuntimeJournalService;
import com.hzbank.risk.newsagent.service.screening.CustomerScreeningService;
import com.hzbank.risk.newsagent.workflow.platform.WorkflowManifestValidator;
import com.hzbank.risk.newsagent.workflow.platform.WorkflowManifestValidator.WorkflowSpec;
import com.hzbank.risk.newsagent.workflow.platform.WorkflowManifestValidator.WorkflowStage;
import com.hzbank.risk.newsagent.workflow.platform.WorkflowState;
import io.agentscope.core.message.TextBlock;
import io.agentscope.core.model.ChatResponse;
import io.agentscope.core.tool.Toolkit;
import io.agentscope.extensions.model.openai.OpenAIChatModel;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.springframework.test.util.ReflectionTestUtils;
import reactor.core.publisher.Flux;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.MessageDigest;
import java.util.ArrayList;
import java.util.HexFormat;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.atomic.AtomicReference;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.when;

/** 校验阶段四 Service 化 v2 种子 SQL 的工作流 YAML、受控工具精确挂载、SKILL 正文约束与 v1 零侵入回滚能力。 */
class Stage4V2SeedWorkflowValidationTest {

    private static final Path V1_SEED_SQL = Path.of("scripts/sql/intranet_seed_agents_v1.sql");
    private static final Path V2_SEED_SQL = Path.of("scripts/sql/intranet_seed_stage4_service_v2.sql");

    private static final Pattern INSERT_SKILL_VERSION_PREFIX = Pattern.compile(
            "INSERT\\s+(?:IGNORE\\s+)?INTO\\s+`pmg_skill_version`\\s*\\([^)]+\\)\\s*VALUES\\s*\\(");

    private static final Pattern INSERT_SKILL_ASSET_PREFIX = Pattern.compile(
            "INSERT\\s+(?:IGNORE\\s+)?INTO\\s+`pmg_skill_asset`\\s*\\([^)]+\\)\\s*VALUES\\s*\\(");

    private final WorkflowManifestValidator validator = new WorkflowManifestValidator();
    private final ObjectMapper mapper = new ObjectMapper();
    private final RuntimeStateCodec codec = new RuntimeStateCodec(mapper);

    private AsyncServiceJobRegistry createRealStage4Registry() {
        var screeningHandler = new ExecuteCustomerScreeningJobHandler(mock(CustomerScreeningService.class));
        var saveProvider = new SavePatrolReportToolProvider(
                mock(NewsPatrolService.class),
                mock(AsyncServiceJobRepository.class),
                mock(BsgNewsPatrolReportMapper.class));
        return new AsyncServiceJobRegistry(List.of(screeningHandler), List.of(saveProvider));
    }

    @Test
    void v2WorkflowMatchesV1FirstThreeStagesAndOnlyChangesStage4ExitTools() throws Exception {
        Map<String, SkillVersionRow> v1Versions = extractSkillVersions(V1_SEED_SQL);
        Map<String, SkillVersionRow> v2Versions = extractSkillVersions(V2_SEED_SQL);

        SkillVersionRow v1Orch = v1Versions.get("sver-risk-patrol-orch-v1");
        SkillVersionRow v2Orch = v2Versions.get("sver-risk-patrol-orch-v2");
        assertNotNull(v1Orch, "v1 orchestrator seed must exist");
        assertNotNull(v2Orch, "v2 orchestrator seed must exist");

        // 校验 v2 所有 SKILL 正文 SHA-256 精确一致
        for (SkillVersionRow row : v2Versions.values()) {
            assertEquals(sha256Hex(row.markdown()), row.checksum(),
                    "checksum mismatch for " + row.versionId());
        }

        // 严禁在 v2 YAML 中新增自定义 builtin_tools 字段
        assertFalse(v2Orch.markdown().contains("builtin_tools"),
                "v2 orchestrator YAML must not introduce builtin_tools");

        WorkflowSpec v1Spec = validator.parse(v1Orch.markdown());
        WorkflowSpec v2Spec = validator.parse(v2Orch.markdown());

        assertEquals(v1Spec.version(), v2Spec.version());
        assertEquals(v1Spec.initial(), v2Spec.initial());
        assertEquals(
                Set.of("news_truth_verification", "event_analyze", "transmission", "final_report_and_save"),
                v2Spec.stages().keySet());
        assertEquals(v1Spec.stages().keySet(), v2Spec.stages().keySet());

        // 沿 initial -> next 遍历确认四阶段顺序链路严格为 news_truth_verification -> event_analyze -> transmission -> final_report_and_save
        List<String> traversed = new ArrayList<>();
        String cursor = v2Spec.initial();
        while (cursor != null) {
            traversed.add(cursor);
            List<String> next = v2Spec.stages().get(cursor).next();
            cursor = next.isEmpty() ? null : next.get(0);
        }
        assertEquals(
                List.of("news_truth_verification", "event_analyze", "transmission", "final_report_and_save"),
                traversed);

        // 前 3 阶段编码、流转与准出要求 100% 与 v1 一致
        for (String stageCode : List.of("news_truth_verification", "event_analyze", "transmission")) {
            assertEquals(v1Spec.stages().get(stageCode), v2Spec.stages().get(stageCode),
                    "Stage " + stageCode + " must stay identical to v1");
        }

        // 仅第 4 阶段（final_report_and_save）切换为受控工具 [ExecuteCustomerScreening, SavePatrolReport]
        WorkflowStage v1Stage4 = v1Spec.stages().get("final_report_and_save");
        WorkflowStage v2Stage4 = v2Spec.stages().get("final_report_and_save");
        assertEquals(List.of("news_save_data"), v1Stage4.exitRequires().tools());
        assertTrue(v2Stage4.terminal());
        assertTrue(v2Stage4.next().isEmpty());
        assertTrue(v2Stage4.exitRequires().stageOutput());
        assertEquals(
                List.of(ExecuteCustomerScreeningJobHandler.TOOL_NAME, SavePatrolReportTool.TOOL_NAME),
                v2Stage4.exitRequires().tools());
    }

    @Test
    void controlledToolsMountOnlyForV2AndNeverForV1OrPlainChat(@TempDir Path root) throws Exception {
        Map<String, SkillVersionRow> v1Versions = extractSkillVersions(V1_SEED_SQL);
        Map<String, SkillVersionRow> v2Versions = extractSkillVersions(V2_SEED_SQL);

        WorkflowSpec v1Spec = validator.parse(v1Versions.get("sver-risk-patrol-orch-v1").markdown());
        WorkflowSpec v2Spec = validator.parse(v2Versions.get("sver-risk-patrol-orch-v2").markdown());
        AsyncServiceJobRegistry registry = createRealStage4Registry();

        // 1. Registry 层挂载验证
        Toolkit v2Toolkit = new Toolkit();
        registry.mount(v2Toolkit, v2Spec);
        assertEquals(
                Set.of(ExecuteCustomerScreeningJobHandler.TOOL_NAME, SavePatrolReportTool.TOOL_NAME),
                Set.copyOf(v2Toolkit.getToolNames()));

        Toolkit v1Toolkit = new Toolkit();
        registry.mount(v1Toolkit, v1Spec);
        assertFalse(v1Toolkit.getToolNames().contains(ExecuteCustomerScreeningJobHandler.TOOL_NAME));
        assertFalse(v1Toolkit.getToolNames().contains(SavePatrolReportTool.TOOL_NAME));

        Toolkit plainChatToolkit = new Toolkit();
        registry.mount(plainChatToolkit, null);
        assertTrue(plainChatToolkit.getToolNames().isEmpty());

        // 2. AgentScopeRuntime 实际构建 HarnessAgent 工具箱验证（v2 挂载，v1 与自由/普通聊天均不挂载）
        Set<String> v2RuntimeTools = inspectMountedToolsInRuntime(root.resolve("v2"), registry, v2Spec);
        assertTrue(v2RuntimeTools.contains(ExecuteCustomerScreeningJobHandler.TOOL_NAME));
        assertTrue(v2RuntimeTools.contains(SavePatrolReportTool.TOOL_NAME));

        Set<String> v1RuntimeTools = inspectMountedToolsInRuntime(root.resolve("v1"), registry, v1Spec);
        assertFalse(v1RuntimeTools.contains(ExecuteCustomerScreeningJobHandler.TOOL_NAME));
        assertFalse(v1RuntimeTools.contains(SavePatrolReportTool.TOOL_NAME));

        Set<String> freeModeRuntimeTools = inspectMountedToolsInRuntime(root.resolve("free"), registry, null);
        assertFalse(freeModeRuntimeTools.contains(ExecuteCustomerScreeningJobHandler.TOOL_NAME));
        assertFalse(freeModeRuntimeTools.contains(SavePatrolReportTool.TOOL_NAME));

        // 3. 验证 v2 在 ExecuteCustomerScreening 完成后自动启用只读恢复（不再重开容器沙箱）
        var runtime = new AgentScopeRuntime(
                null, null, null, null, null, null, codec, null, null, mapper, registry);
        var resumeResult = new ExternalResult(
                null, "reply-1", "call-1", ExecuteCustomerScreeningJobHandler.TOOL_NAME,
                mapper.createObjectNode(), null, null, "final_report_and_save",
                "async_service_job", "ajob-1");
        var resumeCheckpoint = new RuntimeCheckpoint(
                "s-v2", "r-v2", "agent-risk-patrol-analyst-v2", null, null, "go",
                null, null, null, null, resumeResult);
        assertTrue(Boolean.TRUE.equals(
                ReflectionTestUtils.invokeMethod(runtime, "readOnlyResume", resumeCheckpoint, v2Spec)));
    }

    @Test
    void v2Stage4SkillInstructionsAssetIntegrityAndRollbackIsolation() throws Exception {
        String v2Sql = Files.readString(V2_SEED_SQL, StandardCharsets.UTF_8);
        Map<String, SkillVersionRow> v1Versions = extractSkillVersions(V1_SEED_SQL);
        Map<String, SkillVersionRow> v2Versions = extractSkillVersions(V2_SEED_SQL);
        Map<String, List<SkillAsset>> v1AssetsByVersion = extractSkillAssets(V1_SEED_SQL);

        SkillVersionRow saveV2 = v2Versions.get("sver-risk-patrol-save-v2");
        assertNotNull(saveV2, "v2 Stage 4 skill must exist");
        String saveMd = saveV2.markdown();

        // 1. 不包含已移除的“3. 风险传导分析”章节要求，明确要求两节结构
        assertFalse(saveMd.contains("3. 风险传导分析"),
                "v2 Stage 4 skill must not require removed section '3. 风险传导分析'");
        assertFalse(saveMd.contains("3. **风险传导分析**"),
                "v2 Stage 4 skill must not require removed section '3. **风险传导分析**'");
        assertTrue(saveMd.contains("1. **舆情事件概述**"));
        assertTrue(saveMd.contains("2. **舆情事件解析**"));

        // 2. 明确按顺序指引调用 ExecuteCustomerScreening -> SavePatrolReport -> PublishStageResult
        int idxScreen = saveMd.indexOf("ExecuteCustomerScreening");
        int idxSave = saveMd.indexOf("SavePatrolReport");
        int idxPublish = saveMd.indexOf("PublishStageResult");
        assertTrue(idxScreen > 0 && idxSave > idxScreen && idxPublish > idxSave,
                "v2 Stage 4 skill must instruct ExecuteCustomerScreening -> SavePatrolReport -> PublishStageResult");
        assertTrue(saveMd.contains("work/transmission_output.json"));
        assertTrue(saveMd.contains("work/screening_result.json"));
        assertTrue(saveMd.contains("screening_result_file_ref"));
        assertTrue(saveMd.contains("artifact_file_ref"));

        // 3. v2 种子 SQL 绝不含 UPDATE/DELETE，确保原 v1 零改动，且 MCP 权限彻底收敛为 ["bd_search"]
        assertFalse(Pattern.compile("(?im)^\\s*(UPDATE|DELETE|TRUNCATE|DROP)\\b").matcher(v2Sql).find(),
                "v2 seed SQL must be strictly additive and rollback-safe");
        assertTrue(v2Sql.contains("'agent-risk-patrol-analyst-v2'"));
        assertTrue(v2Sql.contains("'舆情风险排查（阶段四Service化）'"));
        assertTrue(v2Sql.contains("'bind-patrol-v2-mcp-common', 'agent-risk-patrol-analyst-v2', m.`id`, 1, '[\"bd_search\"]'"));

        // 4. 真实 SkillAssetIntegrityValidator 校验 v2 完整 5 个 SKILL 包（复用 v1 前 3 阶段及 15 条资产）零误报
        List<SkillPackage> v2Skills = List.of(
                new SkillPackage(
                        "skill-risk-patrol-orch-v2", "sver-risk-patrol-orch-v2", 1,
                        "risk-patrol-orchestrator-v2", "v2 orch", "orchestrator",
                        v2Versions.get("sver-risk-patrol-orch-v2").markdown(),
                        v2Versions.get("sver-risk-patrol-orch-v2").checksum(),
                        List.of()),
                new SkillPackage(
                        "skill-news-truth-verify", "sver-news-truth-verify-v1", 1,
                        "risk-news-truth-verification", "truth", "capability",
                        v1Versions.get("sver-news-truth-verify-v1").markdown(),
                        v1Versions.get("sver-news-truth-verify-v1").checksum(),
                        v1AssetsByVersion.getOrDefault("sver-news-truth-verify-v1", List.of())),
                new SkillPackage(
                        "skill-event-anayalize", "sver-event-anayalize-v1", 1,
                        "risk-event-analyze", "event", "capability",
                        v1Versions.get("sver-event-anayalize-v1").markdown(),
                        v1Versions.get("sver-event-anayalize-v1").checksum(),
                        v1AssetsByVersion.getOrDefault("sver-event-anayalize-v1", List.of())),
                new SkillPackage(
                        "skill-transmission-analysis", "sver-transmission-v1", 1,
                        "risk-transmission-analysis", "trans", "capability",
                        v1Versions.get("sver-transmission-v1").markdown(),
                        v1Versions.get("sver-transmission-v1").checksum(),
                        v1AssetsByVersion.getOrDefault("sver-transmission-v1", List.of())),
                new SkillPackage(
                        "skill-risk-patrol-save-v2", "sver-risk-patrol-save-v2", 1,
                        "risk-final-report-and-save-v2", "save v2", "capability",
                        saveV2.markdown(), saveV2.checksum(), List.of()));

        List<String> assetErrors = SkillAssetIntegrityValidator.validate(v2Skills, null, "/home/app/nas-data/workspace");
        assertTrue(assetErrors.isEmpty(), "Expected zero SKILL asset errors for v2 bundle, got: " + assetErrors);
    }

    private Set<String> inspectMountedToolsInRuntime(
            Path root, AsyncServiceJobRegistry registry, WorkflowSpec spec) throws Exception {
        Files.createDirectories(root.resolve("work"));
        var configuration = mock(RuntimeConfigurationRepository.class);
        var properties = mock(PlatformProperties.class);
        when(properties.isModelConfigured()).thenReturn(true);
        var sandbox = mock(SandboxProperties.class);
        var definition = new AgentDefinition(
                "agent-test", "agent-test", "sys", "model", 0.0, 5,
                List.of(new SkillPackage("s", "v", 1, "orch", "orch", "orchestrator", "orch", "", List.of())),
                List.of());
        var binding = mapper.createArrayNode();
        when(configuration.findPinnedAgent("agent-test", binding)).thenReturn(definition);
        var mcps = mock(McpClientFactory.class);
        when(mcps.connect(any(), any(), any(), any(), any())).thenReturn(mock(McpClientFactory.ConnectedMcps.class));
        var materializer = mock(SkillPackageMaterializer.class);
        when(materializer.resolveTaskRootDir(any(), any(), any())).thenReturn(root);
        var runtime = new AgentScopeRuntime(
                properties, sandbox, configuration, materializer,
                mock(SessionPinnedSkillRepository.class), mcps, codec,
                mock(RuntimeJournalService.class), mock(HumanInteractionContractService.class),
                mapper, registry);
        ReflectionTestUtils.setField(runtime, "executionCoordinator", mock(SessionExecutionCoordinator.class));

        var checkpoint = new RuntimeCheckpoint(
                "sess-" + root.getFileName(), "run-1", "agent-test", null, null, "hello",
                codec.emptyEnvelope(),
                spec == null ? mapper.nullNode() : mapper.valueToTree(spec),
                spec == null ? mapper.nullNode() : mapper.valueToTree(WorkflowState.initial(spec.initial())),
                binding, null);
        var model = mock(OpenAIChatModel.class);
        when(model.getModelName()).thenReturn("model");
        when(model.stream(any(), any(), any())).thenReturn(Flux.just(
                ChatResponse.builder().id("r-1").content(List.of(TextBlock.builder().text("ok").build())).build()));

        AtomicReference<Set<String>> captured = new AtomicReference<>(Set.of());
        try (var factory = mockStatic(OpenAIModelFactory.class)) {
            factory.when(() -> OpenAIModelFactory.create(properties, "model", 0.0, true, checkpoint.sessionId()))
                    .thenReturn(model);
            runtime.registeringExecute(checkpoint, agent -> captured.set(Set.copyOf(agent.getToolkit().getToolNames())));
        }
        return captured.get();
    }

    private static Map<String, SkillVersionRow> extractSkillVersions(Path sqlPath) throws IOException {
        String content = Files.readString(sqlPath, StandardCharsets.UTF_8);
        Map<String, SkillVersionRow> rows = new LinkedHashMap<>();
        Matcher matcher = INSERT_SKILL_VERSION_PREFIX.matcher(content);
        while (matcher.find()) {
            List<String> fields = parseSqlValueList(content, matcher.end());
            String versionId = fields.get(0);
            String skillId = fields.get(1);
            int versionNo = Integer.parseInt(fields.get(2));
            String markdown = fields.get(3);
            String checksum = fields.get(4);
            rows.put(versionId, new SkillVersionRow(versionId, skillId, versionNo, markdown, checksum));
        }
        return rows;
    }

    private static Map<String, List<SkillAsset>> extractSkillAssets(Path sqlPath) throws IOException {
        String content = Files.readString(sqlPath, StandardCharsets.UTF_8);
        Map<String, List<SkillAsset>> assetsByVersion = new LinkedHashMap<>();
        Matcher matcher = INSERT_SKILL_ASSET_PREFIX.matcher(content);
        while (matcher.find()) {
            List<String> fields = parseSqlValueList(content, matcher.end());
            String versionId = fields.get(1);
            String relativePath = fields.get(3);
            String body = fields.get(4);
            String mediaType = fields.get(5);
            String checksum = fields.get(7);
            byte[] bytes = body.getBytes(StandardCharsets.UTF_8);
            assetsByVersion.computeIfAbsent(versionId, ignored -> new ArrayList<>())
                    .add(new SkillAsset(relativePath, bytes, checksum, mediaType));
        }
        return assetsByVersion;
    }

    /** 线性解析 SQL VALUES(...) 中的每个标量字段，避免大正文正则回溯栈溢出。 */
    private static List<String> parseSqlValueList(String sql, int startIndex) {
        List<String> values = new ArrayList<>();
        int i = startIndex;
        int len = sql.length();
        while (i < len) {
            while (i < len && Character.isWhitespace(sql.charAt(i))) {
                i++;
            }
            if (i >= len || sql.charAt(i) == ')') {
                break;
            }
            if (sql.charAt(i) == '\'') {
                i++;
                StringBuilder sb = new StringBuilder();
                while (i < len) {
                    char ch = sql.charAt(i++);
                    if (ch == '\\' && i < len) {
                        char next = sql.charAt(i++);
                        switch (next) {
                            case 'n' -> sb.append('\n');
                            case 'r' -> sb.append('\r');
                            case 't' -> sb.append('\t');
                            case '\'' -> sb.append('\'');
                            case '"' -> sb.append('"');
                            case '\\' -> sb.append('\\');
                            default -> {
                                sb.append('\\');
                                sb.append(next);
                            }
                        }
                    } else if (ch == '\'') {
                        if (i < len && sql.charAt(i) == '\'') {
                            sb.append('\'');
                            i++;
                        } else {
                            break;
                        }
                    } else {
                        sb.append(ch);
                    }
                }
                values.add(sb.toString());
            } else {
                int tokenStart = i;
                while (i < len && sql.charAt(i) != ',' && sql.charAt(i) != ')') {
                    i++;
                }
                values.add(sql.substring(tokenStart, i).trim());
            }
            while (i < len && Character.isWhitespace(sql.charAt(i))) {
                i++;
            }
            if (i < len && sql.charAt(i) == ',') {
                i++;
            } else if (i < len && sql.charAt(i) == ')') {
                break;
            }
        }
        return values;
    }

    private static String sha256Hex(String text) throws Exception {
        MessageDigest md = MessageDigest.getInstance("SHA-256");
        return HexFormat.of().formatHex(md.digest(text.getBytes(StandardCharsets.UTF_8)));
    }

    private record SkillVersionRow(
            String versionId, String skillId, int versionNo, String markdown, String checksum) {}
}
