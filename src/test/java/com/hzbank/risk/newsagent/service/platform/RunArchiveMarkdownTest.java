package com.hzbank.risk.newsagent.service.platform;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.hzbank.risk.newsagent.entity.platform.JngAgentRunEventEntity;
import com.hzbank.risk.newsagent.entity.platform.JngAgentStageResultEntity;
import com.hzbank.risk.newsagent.mapper.platform.projection.AgentSessionSummaryProjection;
import org.junit.jupiter.api.Test;

import java.time.LocalDateTime;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * 验证 {@link RunArchiveService#renderProcessArchive} 输出结构化 Markdown，
 * 以及 {@link SupervisorWorkspaceService#classifyOutputCategory} 同时兼容新 {@code _分析过程.md} 与历史 {@code _分析过程.txt}。
 */
class RunArchiveMarkdownTest {

    @Test
    void rendersProcessArchiveAsStructuredMarkdown() {
        RunArchiveService service =
                new RunArchiveService(
                        null, null, null, null, null, null, null, null, new ObjectMapper(), null, null, null, null);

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
        assertEquals("ANALYSIS", workspaceService.classifyOutputCategory("恒大事件_分析过程.md"));
        assertEquals("ANALYSIS", workspaceService.classifyOutputCategory("恒大事件_分析过程.txt"));
        assertEquals("REPORT_MD", workspaceService.classifyOutputCategory("综合对比报告.md"));
        assertEquals("OUTPUT_FILE", workspaceService.classifyOutputCategory("data.csv"));
    }
}
