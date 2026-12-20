package com.hzbank.risk.newsagent.service.platform;

import com.hzbank.risk.newsagent.entity.platform.BsgNewsPatrolCustomersEntity;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.text.PDFTextStripper;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.regex.Pattern;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** 验证实际生成的横向 PDF、中文静态字体、分页及章节过滤。 */
class PatrolReportPdfServiceTest {

    private static final String HEADERS = "序号 客户名称 客户号 传导类型 关联关系 条线 所属机构 业务品种 用信余额（元） 担保方式";

    @Test
    void leftAlignsAllPatrolHeadersDataAndEmptyListTip() {
        var service = new PatrolReportPdfService();
        var customer = new BsgNewsPatrolCustomersEntity();
        customer.setConductionType("直接");
        customer.setUsedAmt(new BigDecimal("12500.50"));
        String xhtml = service.buildXhtml("排查报告", "张晓宁", "2026-12-20", "", "",
                List.of(customer, new BsgNewsPatrolCustomersEntity()));

        assertTrue(xhtml.contains(
                ".data-table th, .data-table td, .patrol-list-section .empty-tip { text-align: left; }"));
        String table = xhtml.substring(xhtml.indexOf("<table class=\"data-table\">"), xhtml.lastIndexOf("</table>"));
        // 只匹配无属性的单元格，避免列级 class、style 或 align 覆盖统一的左对齐规则。
        var headers = Pattern.compile("<th>([^<]*)</th>").matcher(table).results().map(m -> m.group(1)).toList();
        assertEquals(List.of(HEADERS.split(" ")), headers);
        var cells = Pattern.compile("<td>([^<]*)</td>").matcher(table).results().map(m -> m.group(1)).toList();
        assertEquals(List.of("1", "-", "-", "直接", "-", "-", "-", "-", "12500.50", "-",
                "2", "-", "-", "-", "-", "-", "-", "-", "-", "-"), cells);

        String empty = service.buildXhtml("排查报告", "张晓宁", "2026-12-20", "", "", List.of());
        assertTrue(empty.contains("<p class=\"empty-tip\">本次排查未命中行内有效用信客户。</p>"));
    }

    @Test
    void rendersChinesePdfUsingBundledClasspathFont() throws Exception {
        PatrolReportPdfService service = new PatrolReportPdfService();

        BsgNewsPatrolCustomersEntity customer = new BsgNewsPatrolCustomersEntity();
        customer.setCustomerCode("C100001");
        customer.setCustomerName("杭州某航运物流有限公司");
        customer.setConductionType("直接");
        customer.setRelationDesc("航空公司的上游供应商");
        customer.setConductionPath("仅在传导路径列展示");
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
                        List.of(customer), "张晓宁");

        assertTrue(pdfBytes.length > 1024, "PDF 字节长度应大于 1KB");
        String header = new String(pdfBytes, 0, 5, StandardCharsets.US_ASCII);
        assertTrue("%PDF-".equals(header), "输出必须为合法 PDF 文件头");

        try (PDDocument doc = PDDocument.load(pdfBytes)) {
            assertEquals(2, doc.getNumberOfPages(), "单户排查报告应占 2 页：第 1 页摘要与分析，第 2 页排查名单");
            String page1 = extractPageText(doc, 1);
            String page2 = extractPageText(doc, 2);
            assertTrue(page1.contains("一、排查摘要"), "第 1 页应包含一、排查摘要");
            assertTrue(page1.contains("二、分析总结"), "第 1 页应包含二、分析总结");
            assertFalse(page1.contains("三、排查名单"), "第 1 页不应包含三、排查名单");
            assertFalse(page1.lines().anyMatch(HEADERS::equals), "第 1 页不应包含排查名单表头");
            assertTrue(page2.contains("三、排查名单"), "第 2 页应包含三、排查名单标题");
            assertTrue(page2.lines().anyMatch(HEADERS::equals), "第 2 页应包含 10 列表头");
            assertTrue(page2.contains("杭州某航运物流有限公司"), "第 2 页应渲染客户名称");

            String extracted = new PDFTextStripper().getText(doc);
            assertTrue(extracted.contains("国际航协下调2026年全球航空业利润预测风险排查分析报告"), "PDF 应正确渲染中文标题");
            assertTrue(extracted.contains("报告时间：2026-12-12"), "PDF 应渲染 yyyy-MM-dd 格式报告时间");
            assertTrue(extracted.contains("推送人：张晓宁"));
            assertFalse(extracted.contains("报告编号"));
            assertFalse(extracted.contains("uid-20261212-001"));
            assertFalse(extracted.contains("□"));
            assertFalse(extracted.contains("风险传导分析"));
            assertFalse(extracted.contains("三层负面因子树"));
            assertTrue(extracted.contains("舆情事件解析"));
            assertTrue(extracted.contains("航空公司的上游供应商"));
            assertFalse(extracted.contains("传导路径"));
            Set<String> fonts = new HashSet<>();
            var resources = doc.getPage(0).getResources();
            for (var name : resources.getFontNames()) {
                var font = resources.getFont(name);
                assertTrue(font.isEmbedded());
                fonts.add(font.getName().replaceFirst("^[A-Z]{6}\\+", ""));
            }
            assertTrue(fonts.containsAll(Set.of("NotoSerifSC-Regular", "NotoSerifSC-Bold")));
            assertFalse(extracted.contains("任务会话"), "报告不应渲染任务会话行");
            assertFalse(extracted.contains("命中客户数"), "报告不应渲染 KPI 卡片条");

            int summaryIdx = extracted.indexOf("一、排查摘要");
            int analysisIdx = extracted.indexOf("二、分析总结");
            int listIdx = extracted.indexOf("三、排查名单");
            assertTrue(summaryIdx >= 0 && analysisIdx > summaryIdx && listIdx > analysisIdx,
                    "章节顺序必须严格为：一、排查摘要 -> 二、分析总结 -> 三、排查名单");

            assertTrue(extracted.lines().anyMatch(HEADERS::equals));
            assertTrue(extracted.contains("杭州某航运物流有限公司"), "PDF 应正确渲染客户名称");
            assertTrue(extracted.contains("公司金融"), "PDF 应渲染条线字段 bizLine");
            assertTrue(extracted.contains("总行营业部"), "PDF 应渲染所属机构 nodeName");
            assertFalse(extracted.contains("大客户团队"), "所属机构列仅展示 nodeName，不应拼接 teamName");
            assertTrue(extracted.contains("舆情事件概述"), "PDF 应渲染 Markdown 分析总结正文");
        }
    }

    @Test
    void paginatesLandscapeTableWithRepeatedHeadersAndMissingValues() throws Exception {
        List<BsgNewsPatrolCustomersEntity> customers = new ArrayList<>();
        for (int i = 0; i < 30; i++) {
            var customer = new BsgNewsPatrolCustomersEntity();
            customer.setCustomerCode("C1000" + (10 + i));
            if (i > 0) {
                customer.setRelationDesc("长期为航空公司提供飞机零部件维修及配套技术服务的上游供应商");
            }
            customers.add(customer);
        }
        byte[] bytes = new PatrolReportPdfService().renderReportPdf(
                "排查报告", "uid", "session", "2026-12-20", "排查摘要", "分析总结", customers);
        try (var doc = PDDocument.load(bytes)) {
            int totalPages = doc.getNumberOfPages();
            assertTrue(totalPages >= 3 && totalPages <= 5, "30 户横向名单总页数应合理，实际为 " + totalPages);
            StringBuilder text = new StringBuilder();
            for (int i = 1; i <= totalPages; i++) {
                var box = doc.getPage(i - 1).getMediaBox();
                assertTrue(box.getWidth() > box.getHeight());
                assertEquals(841.9, box.getWidth(), 0.2);
                assertEquals(595.3, box.getHeight(), 0.2);
                String page = extractPageText(doc, i);
                assertTrue(page.contains("风险部预警监测中心"));
                assertTrue(page.contains("第 " + i + " 页 / 共 " + totalPages + " 页"));
                assertFalse(stripHeaderAndFooter(page).isEmpty(), "第 " + i + " 页不应为空白页");
                assertFalse(page.contains("传导路径"));
                if (i == 1) {
                    assertTrue(page.contains("一、排查摘要"));
                    assertTrue(page.contains("二、分析总结"));
                    assertFalse(page.contains("三、排查名单"));
                    assertFalse(page.lines().anyMatch(HEADERS::equals));
                } else {
                    assertEquals(i == 2, page.contains("三、排查名单"), "仅第 2 页应展示三、排查名单标题");
                    assertTrue(page.lines().anyMatch(HEADERS::equals), "名单各页均应重复渲染 10 列表头");
                }
                text.append(page);
            }
            assertTrue(text.toString().contains("推送人：-"));
            assertTrue(text.toString().contains("1 - C100010 - - - - - - -"));
            for (var customer : customers) {
                assertEquals(2, text.toString().split(customer.getCustomerCode(), -1).length);
            }
        }
    }

    @Test
    void startsPatrolListOnNewPageForEmptyListAndFilledFirstPage() throws Exception {
        PatrolReportPdfService service = new PatrolReportPdfService();

        // 空名单场景：第 1 页摘要与分析，第 2 页三、排查名单空提示，无多余空白页
        byte[] emptyBytes = service.renderReportPdf(
                "空名单排查报告", "uid-empty", "session-empty", "2026-12-20",
                "本次排查未发现受影响客户。", "1. **舆情事件概述**：事件影响有限。", List.of(), "张晓宁");
        try (PDDocument doc = PDDocument.load(emptyBytes)) {
            assertEquals(2, doc.getNumberOfPages(), "空名单报告应恰好 2 页，无多余空白页");
            String page1 = extractPageText(doc, 1);
            String page2 = extractPageText(doc, 2);
            assertTrue(page1.contains("一、排查摘要"));
            assertTrue(page1.contains("二、分析总结"));
            assertFalse(page1.contains("三、排查名单"));
            assertTrue(page2.contains("三、排查名单"));
            assertTrue(page2.contains("本次排查未命中行内有效用信客户。"));
            assertFalse(stripHeaderAndFooter(page1).isEmpty());
            assertFalse(stripHeaderAndFooter(page2).isEmpty());
        }

        // 第 1 页恰好填满与刚溢出到第 2 页的临界场景：均不应产生多余空白页
        BsgNewsPatrolCustomersEntity customer = new BsgNewsPatrolCustomersEntity();
        customer.setCustomerCode("001000011");
        customer.setCustomerName("杭州云帆航空服务有限公司");
        customer.setConductionType("直接");
        customer.setRelationDesc("涉险航空公司的上游供应商");
        customer.setBizLine("公司金融");
        customer.setNodeName("杭州分行营业部");
        customer.setBusiType("流动资金贷款");
        customer.setUsedAmt(new BigDecimal("2500000.00"));
        customer.setGuarMode("抵押");

        String filledPageOneMarkdown = buildNumberedParagraphs(15);
        byte[] filledBytes = service.renderReportPdf(
                "排查报告测试", "u", "s", "2026-12-20", "排查摘要内容。",
                filledPageOneMarkdown, List.of(customer), "张晓宁");
        try (PDDocument doc = PDDocument.load(filledBytes)) {
            assertEquals(2, doc.getNumberOfPages(), "第 1 页恰好填满时三、排查名单应在第 2 页且无空白页");
            String page1 = extractPageText(doc, 1);
            String page2 = extractPageText(doc, 2);
            assertTrue(page1.contains("一、排查摘要") && page1.contains("二、分析总结"));
            assertTrue(page1.contains("分析条目15"));
            assertFalse(page1.contains("三、排查名单"));
            assertTrue(page2.contains("三、排查名单"));
            assertTrue(page2.lines().anyMatch(HEADERS::equals));
            assertFalse(stripHeaderAndFooter(page2).isEmpty());
        }

        String overflowMarkdown = buildNumberedParagraphs(16);
        byte[] overflowBytes = service.renderReportPdf(
                "排查报告测试", "u", "s", "2026-12-20", "排查摘要内容。",
                overflowMarkdown, List.of(customer), "张晓宁");
        try (PDDocument doc = PDDocument.load(overflowBytes)) {
            assertEquals(3, doc.getNumberOfPages(), "分析总结溢出至第 2 页时三、排查名单应在第 3 页且无空白页");
            String page1 = extractPageText(doc, 1);
            String page2 = extractPageText(doc, 2);
            String page3 = extractPageText(doc, 3);
            assertTrue(page1.contains("一、排查摘要") && page1.contains("二、分析总结"));
            assertFalse(page1.contains("三、排查名单"));
            assertTrue(page2.contains("分析条目16"));
            assertFalse(page2.contains("三、排查名单"));
            assertTrue(page3.contains("三、排查名单"));
            assertTrue(page3.lines().anyMatch(HEADERS::equals));
            assertFalse(stripHeaderAndFooter(page1).isEmpty());
            assertFalse(stripHeaderAndFooter(page2).isEmpty());
            assertFalse(stripHeaderAndFooter(page3).isEmpty());
        }
    }

    private static String extractPageText(PDDocument doc, int page) throws Exception {
        PDFTextStripper stripper = new PDFTextStripper();
        stripper.setStartPage(page);
        stripper.setEndPage(page);
        return stripper.getText(doc);
    }

    private static String stripHeaderAndFooter(String pageText) {
        return pageText.replace("风险部预警监测中心", "")
                .replaceAll("第\\s*\\d+\\s*页\\s*/\\s*共\\s*\\d+\\s*页", "")
                .trim();
    }

    private static String buildNumberedParagraphs(int count) {
        StringBuilder sb = new StringBuilder();
        for (int i = 1; i <= count; i++) {
            sb.append(i).append(". **分析条目").append(i)
                    .append("**：这是一段用于测试页面填充边界的分析正文内容。\n\n");
        }
        return sb.toString();
    }

    @Test
    void stripsOnlyTransmissionSectionInCommonMarkdownFormats() {
        for (String title : List.of("### 3. 风险传导分析", "## 3. 风险传导分析", "3. 风险传导分析",
                "**3. 风险传导分析**", "3. **风险传导分析**：旧正文", "3、风险传导分析")) {
            String prefix = title.startsWith("###") ? "### " : (title.startsWith("##") ? "## " : "");
            String before = "1. 舆情事件概述\n2. 舆情事件解析\n正文提到风险传导分析。\n";
            String after = prefix + "4. 后续建议\n保留正文\n";
            String markdown = before + title + "\r\n删除正文\n#### 1. 下级标题\n    1. 下级列表\n";
            assertEquals(before, PatrolReportPdfService.withoutTransmissionSection(markdown));
            assertEquals(before + after, PatrolReportPdfService.withoutTransmissionSection(markdown + after));
        }
    }
}
