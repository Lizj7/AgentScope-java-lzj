package com.hzbank.risk.newsagent.service.platform;

import com.hzbank.risk.newsagent.entity.platform.BsgNewsPatrolCustomersEntity;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.text.PDFTextStripper;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * 验证 {@link PatrolReportPdfService} 能通过项目内置 classpath 中文字体（{@code fonts/ArialUnicode.ttf}）
 * 按业务公文模板（一、排查摘要 → 二、分析总结 → 三、排查名单）正常渲染中文 PDF 报告并可被 PDFBox 准确提取。
 */
class PatrolReportPdfServiceTest {

    @Test
    void rendersChinesePdfUsingBundledClasspathFont() throws Exception {
        PatrolReportPdfService service = new PatrolReportPdfService();

        BsgNewsPatrolCustomersEntity customer = new BsgNewsPatrolCustomersEntity();
        customer.setCustomerCode("C100001");
        customer.setCustomerName("杭州某航运物流有限公司");
        customer.setConductionType("直接");
        customer.setBizLine("公司金融");
        customer.setIndustryAgg("水上运输业");
        customer.setNodeName("总行营业部");
        customer.setTeamName("大客户团队");
        customer.setBusiType("流动资金贷款");
        customer.setUsedAmt(new BigDecimal("12500.50"));
        customer.setGuarMode("抵押");

        byte[] pdfBytes =
                service.renderReportPdf(
                        "国际航协下调2026年全球航空业利润预测风险排查分析报告",
                        "uid-20261212-001",
                        "session-20261212-001",
                        "2026-12-12",
                        "国际航协下调2026年全球航空业利润，经四阶段全链路排查：该舆情事件置信度高、锚定航空行业客户，匹配我行信贷客户命中1户，合计用信12500.50元。",
                        "1. **舆情事件概述**：国际航空运输协会发布财务展望报告。置信度高。\n\n"
                                + "2. **舆情事件解析**：该事件为宏观市场与行业交叉事件。\n\n"
                                + "3. **风险传导分析**：使用宏观市场事件模板（04_宏观市场事件），构建三层负面因子树。",
                        List.of(customer));

        assertTrue(pdfBytes.length > 1024, "PDF 字节长度应大于 1KB");
        String header = new String(pdfBytes, 0, 5, StandardCharsets.US_ASCII);
        assertTrue("%PDF-".equals(header), "输出必须为合法 PDF 文件头");

        try (PDDocument doc = PDDocument.load(pdfBytes)) {
            String extracted = new PDFTextStripper().getText(doc);
            assertTrue(extracted.contains("国际航协下调2026年全球航空业利润预测风险排查分析报告"), "PDF 应正确渲染中文标题");
            assertTrue(extracted.contains("报告时间：2026-12-12"), "PDF 应渲染 yyyy-MM-dd 格式报告时间");
            assertTrue(extracted.contains("报告编号：uid-20261212-001"), "PDF 应渲染报告编号");
            assertFalse(extracted.contains("任务会话"), "黑白公文风不应渲染任务会话行");
            assertFalse(extracted.contains("命中客户数"), "黑白公文风不应渲染 KPI 卡片条");

            int summaryIdx = extracted.indexOf("一、排查摘要");
            int analysisIdx = extracted.indexOf("二、分析总结");
            int listIdx = extracted.indexOf("三、排查名单");
            assertTrue(summaryIdx >= 0 && analysisIdx > summaryIdx && listIdx > analysisIdx,
                    "章节顺序必须严格为：一、排查摘要 -> 二、分析总结 -> 三、排查名单");

            assertTrue(extracted.contains("序号"), "表头应包含序号");
            assertTrue(extracted.contains("客户名称"), "表头应包含客户名称");
            assertTrue(extracted.contains("客户号"), "表头应包含客户号");
            assertTrue(extracted.contains("传导类型"), "表头应包含传导类型");
            assertTrue(extracted.contains("条线"), "表头应包含条线");
            assertTrue(extracted.contains("所属机构"), "表头应包含所属机构");
            assertTrue(extracted.contains("业务品种"), "表头应包含业务品种");
            assertTrue(extracted.contains("用信余额"), "表头应包含用信余额");
            assertTrue(extracted.contains("担保方式"), "表头应包含担保方式");

            assertTrue(extracted.contains("杭州某航运物流有限公司"), "PDF 应正确渲染客户名称");
            assertTrue(extracted.contains("公司金融"), "PDF 应渲染条线字段 bizLine");
            assertTrue(extracted.contains("总行营业部"), "PDF 应渲染所属机构 nodeName");
            assertFalse(extracted.contains("大客户团队"), "所属机构列仅展示 nodeName，不应拼接 teamName");
            assertTrue(extracted.contains("舆情事件概述"), "PDF 应渲染 Markdown 分析总结正文");
        }
    }
}
