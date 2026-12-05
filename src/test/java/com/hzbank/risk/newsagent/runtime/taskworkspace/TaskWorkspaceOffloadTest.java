package com.hzbank.risk.newsagent.runtime.taskworkspace;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import io.agentscope.core.message.Msg;
import io.agentscope.core.message.MsgRole;
import io.agentscope.core.message.TextBlock;
import io.agentscope.core.message.ToolResultBlock;
import io.agentscope.core.message.ToolResultState;
import io.agentscope.core.middleware.ReasoningInput;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import reactor.core.publisher.Flux;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.atomic.AtomicReference;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** 验证结构化大工具结果自动落盘中间件及任务工作区分页、过滤与 100% 覆盖率台账核对能力。 */
class TaskWorkspaceOffloadTest {

    private final ObjectMapper objectMapper = new ObjectMapper();

    @Test
    void offloadsLargeJsonArrayAndSupportsExhaustivePaginationAndLedgerVerification(@TempDir Path workDir)
            throws Exception {
        // 1. 构造 40 条行业检索大结果（单行紧凑 JSON）
        List<Map<String, Object>> customers = new ArrayList<>();
        for (int i = 1; i <= 40; i++) {
            Map<String, Object> item = new LinkedHashMap<>();
            item.put("custNo", String.format("C%04d", i));
            item.put("custName", i % 5 == 0 ? "杭州某银行分支机构" + i : "杭州某房地产开发有限公司" + i);
            item.put("industryAgg", i % 5 == 0 ? "货币金融服务" : "房地产业；建筑装饰");
            customers.add(item);
        }
        String compactJson =
                objectMapper.writeValueAsString(Map.of("success", true, "result", customers));

        StructuredToolResultOffloadMiddleware middleware =
                new StructuredToolResultOffloadMiddleware(workDir, objectMapper, 6000, 15, 5);

        Msg toolMsg =
                Msg.builder()
                        .role(MsgRole.TOOL)
                        .name("tool")
                        .content(
                                ToolResultBlock.builder()
                                        .id("call_ind_001")
                                        .name("search_risk_profile_by_industry")
                                        .output(TextBlock.builder().text(compactJson).build())
                                        .state(ToolResultState.SUCCESS)
                                        .build())
                        .build();

        // 2. 首次推理前触发卸载
        AtomicReference<ReasoningInput> captured = new AtomicReference<>();
        middleware
                .onReasoning(
                        null,
                        null,
                        new ReasoningInput(List.of(toolMsg), List.of(), null),
                        input -> {
                            captured.set(input);
                            return Flux.empty();
                        })
                .blockLast();

        assertNotNull(captured.get());
        ToolResultBlock replaced =
                (ToolResultBlock) captured.get().messages().get(0).getContent().get(0);
        assertEquals(
                Boolean.TRUE,
                replaced.getMetadata().get(StructuredToolResultOffloadMiddleware.OFFLOADED_METADATA_KEY));

        JsonNode summary =
                objectMapper.readTree(((TextBlock) replaced.getOutput().get(0)).getText());
        assertTrue(summary.get("offloaded").asBoolean());
        assertEquals(40, summary.get("primary_total_items").asInt());
        assertEquals(5, summary.get("sample_items").size());
        String fileRef = summary.get("file_ref").asText();
        Path offloadedFile = workDir.resolve(fileRef);
        assertTrue(Files.isRegularFile(offloadedFile));
        // 落盘文件为 pretty-print 多行 JSON，兼容原生 read_file 按行分页
        assertTrue(Files.readAllLines(offloadedFile).size() > 100);

        // 3. 重复推理调用不会重复写盘（幂等）
        middleware
                .onReasoning(
                        null,
                        null,
                        new ReasoningInput(List.of(toolMsg), List.of(), null),
                        input -> Flux.empty())
                .blockLast();
        long fileCount = Files.list(workDir.resolve("tool_results")).count();
        assertEquals(1L, fileCount);

        // 4. 分页读取全部 40 条记录（25 + 15）
        TaskWorkspaceDataService dataService = new TaskWorkspaceDataService(objectMapper);
        Map<String, Object> page1 = dataService.readJsonPage(workDir, fileRef, "result", 0, 25);
        assertEquals(40, page1.get("total"));
        assertEquals(25, page1.get("returned"));
        assertEquals(true, page1.get("has_more"));
        assertEquals(25, page1.get("next_offset"));

        Map<String, Object> page2 = dataService.readJsonPage(workDir, fileRef, "result", 25, 25);
        assertEquals(15, page2.get("returned"));
        assertEquals(false, page2.get("has_more"));

        // 5. 确定性过滤（仅保留房地产业并排除银行）
        Map<String, Object> filtered =
                dataService.filterJson(
                        workDir,
                        fileRef,
                        "result",
                        List.of("industryAgg", "custName"),
                        List.of("房地产"),
                        List.of("银行"),
                        "filtered_re");
        assertEquals(40, filtered.get("total_items"));
        assertEquals(32, filtered.get("matched_count"));
        assertEquals(8, filtered.get("excluded_count"));
        assertEquals("tool_results/filtered_re.json", filtered.get("saved_file_ref"));

        // 6. 台账录入 + 漏审检测 + 优先级合并（直接 > 间接 > 传导）
        List<Map<String, Object>> firstBatch = new ArrayList<>();
        for (int i = 1; i <= 35; i++) {
            boolean isBank = i % 5 == 0;
            Map<String, Object> d = new LinkedHashMap<>();
            d.put("id", String.format("C%04d", i));
            d.put("decision", isBank ? "exclude" : "retain");
            d.put("conduction_type", isBank ? "" : "传导");
            d.put("reason", isBank ? "金融同业" : "房地产行业传导");
            firstBatch.add(d);
        }
        dataService.recordScreeningDecisions(workDir, "main", fileRef, "result", "custNo", firstBatch);

        // 此时漏了 C0036..C0040 共 5 条，verify 必须报 incomplete
        Map<String, Object> verifyIncomplete =
                dataService.verifyScreeningLedger(workDir, "main", fileRef, "result", "custNo");
        assertEquals(false, verifyIncomplete.get("coverage_complete"));
        assertEquals(5, verifyIncomplete.get("missing_count"));

        // 补齐剩余 5 条
        List<Map<String, Object>> secondBatch = new ArrayList<>();
        for (int i = 36; i <= 40; i++) {
            boolean isBank = i % 5 == 0;
            Map<String, Object> d = new LinkedHashMap<>();
            d.put("id", String.format("C%04d", i));
            d.put("decision", isBank ? "exclude" : "retain");
            d.put("conduction_type", isBank ? "" : "传导");
            d.put("reason", isBank ? "金融同业" : "房地产行业传导");
            secondBatch.add(d);
        }
        dataService.recordScreeningDecisions(workDir, "main", fileRef, "result", "custNo", secondBatch);

        // 另一来源（关联图谱）将 C0001 提升为“间接”，验证跨来源优先级升级
        dataService.recordScreeningDecisions(
                workDir,
                "main",
                "tool_results/graph.json",
                null,
                "custNo",
                List.of(Map.of("id", "C0001", "decision", "retain", "conduction_type", "间接", "reason", "1跳子公司")));

        Map<String, Object> verifyComplete =
                dataService.verifyScreeningLedger(workDir, "main", fileRef, "result", "custNo");
        assertEquals(true, verifyComplete.get("coverage_complete"));
        assertEquals(0, verifyComplete.get("missing_count"));
        assertEquals(32, verifyComplete.get("retained_count"));
        assertEquals(8, verifyComplete.get("excluded_count"));

        @SuppressWarnings("unchecked")
        List<Map<String, Object>> retained =
                (List<Map<String, Object>>) verifyComplete.get("retained_items");
        assertEquals("C0001", retained.get(0).get("id"));
        assertEquals("间接", retained.get(0).get("conduction_type"));
    }

    @Test
    void rejectsPathTraversalAttemptsAndNeverOffloadsExcludedTools(@TempDir Path workDir) {
        TaskWorkspaceDataService dataService = new TaskWorkspaceDataService(objectMapper);
        assertThrows(
                IllegalArgumentException.class,
                () -> dataService.readJsonPage(workDir, "../outside.json", null, 0, 10));
        assertThrows(
                IllegalArgumentException.class,
                () -> dataService.readJsonPage(workDir, "/etc/passwd", null, 0, 10));

        StructuredToolResultOffloadMiddleware middleware =
                new StructuredToolResultOffloadMiddleware(workDir, objectMapper, 1000, 5, 2);
        String bigExcludedText = "x".repeat(5000);
        Msg excludedMsg =
                Msg.builder()
                        .role(MsgRole.TOOL)
                        .name("tool")
                        .content(
                                ToolResultBlock.builder()
                                        .id("call_page_1")
                                        .name("task_read_json_page")
                                        .output(TextBlock.builder().text(bigExcludedText).build())
                                        .state(ToolResultState.SUCCESS)
                                        .build())
                        .build();

        AtomicReference<ReasoningInput> captured = new AtomicReference<>();
        middleware
                .onReasoning(
                        null,
                        null,
                        new ReasoningInput(List.of(excludedMsg), List.of(), null),
                        input -> {
                            captured.set(input);
                            return Flux.empty();
                        })
                .blockLast();

        ToolResultBlock unchanged =
                (ToolResultBlock) captured.get().messages().get(0).getContent().get(0);
        assertFalse(
                Boolean.TRUE.equals(
                        unchanged.getMetadata() == null
                                ? null
                                : unchanged.getMetadata().get(
                                        StructuredToolResultOffloadMiddleware.OFFLOADED_METADATA_KEY)));
        assertEquals(bigExcludedText, ((TextBlock) unchanged.getOutput().get(0)).getText());
    }
}
