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
import java.sql.DriverManager;
import java.util.ArrayList;
import java.util.HexFormat;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicReference;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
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
            "INSERT\\s+(?:IGNORE\\s+)?INTO\\s+`pmg_skill_version`\\s*\\([^)]+\\)\\s*(?:VALUES\\s*\\(|SELECT\\s+)");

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
    void v2RequiresSearchOnlyInVerificationAndKeepsAllStageOutputs() throws Exception {
        Map<String, SkillVersionRow> v1Versions = extractSkillVersions(V1_SEED_SQL);
        Map<String, SkillVersionRow> v2Versions = extractSkillVersions(V2_SEED_SQL);

        SkillVersionRow v1Orch = v1Versions.get("sver-risk-patrol-orch-v1");
        SkillVersionRow v2Orch = v2Versions.get("sver-risk-patrol-orch-v2-r2");
        assertNotNull(v1Orch, "v1 orchestrator seed must exist");
        assertNotNull(v2Orch, "v2 orchestrator seed must exist");

        assertEquals(Set.of("sver-risk-patrol-orch-v2-r2", "sver-news-truth-verify-v2", "sver-event-anayalize-v2",
                        "sver-transmission-v2", "sver-risk-patrol-save-v2-r2"),
                v2Versions.values().stream().filter(row -> row.versionNo() == 2)
                        .map(SkillVersionRow::versionId).collect(java.util.stream.Collectors.toSet()));
        assertEquals(7, v2Versions.size());
        assertTrue(java.util.Collections.disjoint(v1Versions.keySet(), v2Versions.keySet()));
        // 包括为历史快照保留的两个初始版本。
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

        assertTrue(v2Spec.stages().values().stream().allMatch(stage -> stage.exitRequires().stageOutput()));
        assertEquals(List.of("bd_search"), v2Spec.stages().get("news_truth_verification").exitRequires().tools());
        assertEquals(List.of("bd_search"), v1Spec.stages().get("event_analyze").exitRequires().tools());
        assertTrue(v2Spec.stages().get("event_analyze").exitRequires().tools().isEmpty());
        assertTrue(v2Spec.stages().get("transmission").exitRequires().tools().isEmpty());
        for (String stageCode : List.of("news_truth_verification", "transmission")) {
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
        WorkflowSpec v2Spec = validator.parse(v2Versions.get("sver-risk-patrol-orch-v2-r2").markdown());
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
        Map<String, SkillVersionRow> v2Versions = extractSkillVersions(V2_SEED_SQL);
        var assets = copyAssetsInH2(v2Sql);

        SkillVersionRow saveV2 = v2Versions.get("sver-risk-patrol-save-v2-r2");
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
        assertFalse(saveMd.contains("task_read_json_page"));
        assertTrue(saveMd.contains("仅保存和发布的文件引用保留 `work/` 前缀"));
        assertTrue(saveMd.contains("artifact_file_ref"));

        // 3. 仅允许定向切换 v2 智能体与其两个专用 SKILL。
        assertFalse(Pattern.compile("(?im)^\\s*(DELETE|TRUNCATE|DROP|REPLACE)\\b").matcher(v2Sql).find());
        List<String> updates = Pattern.compile("(?ims)^UPDATE\\s+[^;]+;").matcher(v2Sql).results()
                .map(java.util.regex.MatchResult::group).toList();
        assertEquals(2, updates.size());
        assertTrue(updates.get(0).startsWith("UPDATE `pmg_agent_skill_binding` b"));
        assertTrue(updates.get(0).contains("WHERE b.`agent_id` = 'agent-risk-patrol-analyst-v2' AND"));
        assertTrue(updates.get(1).startsWith("UPDATE `pmg_skill` s"));
        assertTrue(updates.get(1).contains("WHERE s.`id` IN ('skill-risk-patrol-orch-v2', 'skill-risk-patrol-save-v2') AND"));
        assertTrue(v2Sql.contains("'agent-risk-patrol-analyst-v2'"));
        assertTrue(v2Sql.contains("'舆情风险排查（阶段四Service化）'"));
        assertTrue(v2Sql.contains("'bind-patrol-v2-mcp-common', 'agent-risk-patrol-analyst-v2', m.`id`, 1, '[\"bd_search\"]'"));

        String truth = v2Versions.get("sver-news-truth-verify-v2").markdown();
        assertFalse(truth.contains("recency"));
        for (String required : List.of("1 轮并行", "2~3", "3~5", "≤25", "verified_sources",
                "title", "date", "source_level", "url", "key_fact")) {
            assertTrue(truth.contains(required), required);
        }
        String event = v2Versions.get("sver-event-anayalize-v2").markdown();
        assertTrue(event.contains("verified_sources") && event.contains("0~2") && event.contains("get_current_time"));
        String transmission = v2Versions.get("sver-transmission-v2").markdown();
        assertTrue(transmission.contains("data.anchor") && transmission.contains("core_chains"));
        assertTrue(transmission.contains("不调用任何外部业务 MCP 工具"));
        for (String md : List.of(v2Versions.get("sver-risk-patrol-orch-v2-r2").markdown(), event, transmission)) {
            assertTrue(md.contains("禁止读取 `validate_output.py` 源码"));
            assertTrue(md.contains("; echo") && md.contains("working_directory"));
        }
        for (String field : List.of("tier_summary", "industry_distribution", "branch_distribution",
                "sample_records", "previous_stage_results", "ReadStageResult")) {
            assertTrue(saveMd.contains(field), field);
        }

        // 4. 真实 SkillAssetIntegrityValidator 校验五个优化版本及复制出的全部资产。
        List<SkillPackage> v2Skills = List.of(
                skill(v2Versions, "sver-risk-patrol-orch-v2-r2", "risk-patrol-orchestrator-v2", List.of()),
                skill(v2Versions, "sver-news-truth-verify-v2", "risk-news-truth-verification", List.of()),
                skill(v2Versions, "sver-event-anayalize-v2", "risk-event-analyze", assets.get("sver-event-anayalize-v2")),
                skill(v2Versions, "sver-transmission-v2", "risk-transmission-analysis", assets.get("sver-transmission-v2")),
                skill(v2Versions, "sver-risk-patrol-save-v2-r2", "risk-final-report-and-save-v2", List.of()));

        List<String> assetErrors = SkillAssetIntegrityValidator.validate(v2Skills, null, "/home/app/nas-data/workspace");
        assertTrue(assetErrors.isEmpty(), "Expected zero SKILL asset errors for v2 bundle, got: " + assetErrors);
    }

    private static SkillPackage skill(Map<String, SkillVersionRow> versions, String id, String name,
            List<SkillAsset> assets) {
        var row = versions.get(id);
        String role = name.equals("risk-patrol-orchestrator-v2") ? "orchestrator" : "capability";
        return new SkillPackage(row.skillId(), id, row.versionNo(), name, name, role,
                row.markdown(), row.checksum(), assets);
    }

    /** 使用实际 v1 附件正文执行种子中的 INSERT SELECT，按路径逐字节核验复制结果。 */
    private static Map<String, List<SkillAsset>> copyAssetsInH2(String sql) throws Exception {
        var source = extractSkillAssets(V1_SEED_SQL);
        Map<String, List<SkillAsset>> copies = new LinkedHashMap<>();
        try (var db = DriverManager.getConnection("jdbc:h2:mem:" + UUID.randomUUID() + ";MODE=MySQL");
                var statement = db.createStatement()) {
            statement.execute("""
                    CREATE TABLE pmg_skill_version(id varchar PRIMARY KEY, skill_id varchar, version_no int);
                    CREATE TABLE pmg_skill_asset(id varchar PRIMARY KEY, skill_version_id varchar, resource_type varchar,
                        relative_path varchar, content varchar, media_type varchar, size_bytes int, checksum varchar,
                        created_at timestamp, updated_at timestamp, object_key varchar, UNIQUE(skill_version_id, relative_path));
                    """);
            var versions = extractSkillVersions(V1_SEED_SQL);
            versions.putAll(extractSkillVersions(V2_SEED_SQL));
            try (var version = db.prepareStatement("INSERT INTO pmg_skill_version VALUES (?,?,?)");
                    var asset = db.prepareStatement("""
                            INSERT INTO pmg_skill_asset(id,skill_version_id,relative_path,content,media_type,size_bytes,checksum)
                            VALUES (UUID(),?,?,?,?,?,?)
                            """)) {
                for (var entry : source.entrySet()) {
                    String id = entry.getKey();
                    for (String versionId : List.of(id, id.replace("-v1", "-v2"))) {
                        var row = versions.get(versionId);
                        version.setString(1, row.versionId());
                        version.setString(2, row.skillId());
                        version.setInt(3, row.versionNo());
                        version.executeUpdate();
                    }
                    for (var item : entry.getValue()) {
                        asset.setString(1, id);
                        asset.setString(2, item.relativePath());
                        asset.setString(3, new String(item.bytes(), StandardCharsets.UTF_8));
                        asset.setString(4, item.mediaType());
                        asset.setInt(5, item.bytes().length);
                        asset.setString(6, item.checksum());
                        asset.executeUpdate();
                    }
                }
            }
            int start = sql.indexOf("INSERT IGNORE INTO `pmg_skill_asset`");
            String copy = sql.substring(start, sql.indexOf(';', start));
            assertEquals(15, statement.executeUpdate(copy));
            assertEquals(0, statement.executeUpdate(copy));
            try (var rows = statement.executeQuery("SELECT * FROM pmg_skill_asset WHERE skill_version_id LIKE '%-v2'")) {
                while (rows.next()) {
                    String id = rows.getString("skill_version_id");
                    String path = rows.getString("relative_path");
                    var original = source.get(id.replace("-v2", "-v1")).stream()
                            .filter(a -> a.relativePath().equals(path)).findFirst().orElseThrow();
                    var content = rows.getString("content").getBytes(StandardCharsets.UTF_8);
                    assertArrayEquals(original.bytes(), content);
                    assertEquals(content.length, rows.getInt("size_bytes"));
                    assertEquals(original.checksum(), rows.getString("checksum"));
                    assertEquals(original.mediaType(), rows.getString("media_type"));
                    copies.computeIfAbsent(id, ignored -> new ArrayList<>())
                            .add(new SkillAsset(path, content, original.checksum(), original.mediaType()));
                }
            }
        }
        assertEquals(5, copies.get("sver-event-anayalize-v2").size());
        assertEquals(10, copies.get("sver-transmission-v2").size());
        return copies;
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
            assertEquals("published", fields.get(5));
            if (sqlPath.equals(V2_SEED_SQL) && "s.`id`".equals(skillId)) {
                // 共享能力由 SELECT 按内部名解析，名称必须和新正文、原始种子三方一致。
                String name = markdown.lines().skip(1).findFirst().orElseThrow().substring("name: ".length());
                int from = content.indexOf("\nFROM ", matcher.end());
                assertTrue(content.startsWith("\nFROM `pmg_skill` s WHERE s.`name` = '" + name + "';", from));
                SkillVersionRow original = extractSkillVersions(V1_SEED_SQL).get(versionId.replace("-v2", "-v1"));
                assertTrue(original.markdown().startsWith("---\nname: " + name + "\n"));
                skillId = original.skillId();
            }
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
