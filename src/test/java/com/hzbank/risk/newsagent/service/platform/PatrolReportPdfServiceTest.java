package com.hzbank.risk.newsagent.service.platform;

import com.hzbank.risk.newsagent.entity.platform.BsgNewsPatrolCustomersEntity;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.text.PDFTextStripper;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * 验证 {@link PatrolReportPdfService} 能通过项目内置 classpath 中文字体（{@code fonts/ArialUnicode.ttf}）
 * 正常渲染中文 PDF 报告并可被 PDFBox 准确提取中文内容。
 */
class PatrolReportPdfServiceTest {

    @Test
    void rendersChinesePdfUsingBundledClasspathFont() throws Exception {
        PatrolReportPdfService service = new PatrolReportPdfService();

        BsgNewsPatrolCustomersEntity customer = new BsgNewsPatrolCustomersEntity();
        customer.setCustomerCode("C100001");
        customer.setCustomerName("杭州某航运物流有限公司");
        customer.setConductionType("直接");
        customer.setIndustryAgg("水上运输业");
        customer.setNodeName("总行营业部");
        customer.setTeamName("大客户团队");
        customer.setBusiType("流动资金贷款");
        customer.setUsedAmt(new BigDecimal("12500.50"));
        customer.setGuarMode("抵押");

        byte[] pdfBytes =
                service.renderReportPdf(
                        "霍尔木兹海峡封闭风险排查报告",
                        "uid-20261208-001",
                        "session-20261208-001",
                        "2026-12-08",
                        "本次排查共命中 **1 家**直接相关授信客户。",
                        "## 核心结论\n\n- 航运绕行导致运价上涨与交付延误。\n\n| 维度 | 结论 |\n| --- | --- |\n| 风险等级 | 高 |",
                        List.of(customer));

        assertTrue(pdfBytes.length > 1024, "PDF 字节长度应大于 1KB");
        String header = new String(pdfBytes, 0, 5, StandardCharsets.US_ASCII);
        assertTrue("%PDF-".equals(header), "输出必须为合法 PDF 文件头");

        try (PDDocument doc = PDDocument.load(pdfBytes)) {
            String extracted = new PDFTextStripper().getText(doc);
            assertTrue(extracted.contains("霍尔木兹海峡封闭风险排查报告"), "PDF 应正确嵌入并渲染中文标题");
            assertTrue(extracted.contains("杭州某航运物流有限公司"), "PDF 应正确渲染中文客户名称");
            assertTrue(extracted.contains("水上运输业"), "PDF 应正确渲染中文行业字段");
            assertTrue(extracted.contains("核心结论"), "PDF 应正确渲染 Markdown 中文正文");
        }
    }
}
