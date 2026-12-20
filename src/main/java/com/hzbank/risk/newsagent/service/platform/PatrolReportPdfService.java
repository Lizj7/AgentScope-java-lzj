package com.hzbank.risk.newsagent.service.platform;

import com.hzbank.risk.newsagent.util.LogSupport;

import com.hzbank.risk.newsagent.entity.platform.BsgNewsPatrolCustomersEntity;
import com.hzbank.risk.newsagent.entity.platform.BsgNewsPatrolReportEntity;
import com.openhtmltopdf.outputdevice.helper.BaseRendererBuilder.FontStyle;
import com.openhtmltopdf.pdfboxout.PdfRendererBuilder;
import lombok.extern.slf4j.Slf4j;
import org.commonmark.Extension;
import org.commonmark.ext.gfm.tables.TablesExtension;
import org.commonmark.node.Node;
import org.commonmark.parser.Parser;
import org.commonmark.renderer.html.HtmlRenderer;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.io.ClassPathResource;
import org.springframework.stereotype.Service;

import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** 使用 CommonMark 与 OpenHTMLToPDF 生成 A4 横向舆情排查公文。 */
@Slf4j
@Service
public class PatrolReportPdfService {

    private static final String CJK_FONT_FAMILY = "PatrolCJK";
    private static final Pattern NUMBERED_HEADING = Pattern.compile(
            "^(\\h*)(#{1,6})?\\h*(?:\\*\\*)?(\\d+)[.．、]\\h*(?:\\*\\*)?(.*)$");
    private static final Pattern TRANSMISSION = Pattern.compile(
            "^风险传导分析(?:\\*\\*)?(?:\\h*[:：].*|\\h*#*\\h*)$");

    private static final String STYLES = """
            @page {
                size: A4 landscape;
                margin: 22mm 16mm 18mm 16mm;
                @top-center {
                    content: "风险部预警监测中心";
                    font-family: PatrolCJK, PatrolFallback;
                    font-size: 11pt;
                    color: #1B365D;
                }
                @bottom-right {
                    content: "第 " counter(page) " 页 / 共 " counter(pages) " 页";
                    font-family: PatrolCJK, PatrolFallback;
                    font-size: 9pt;
                    color: #555555;
                }
            }
            body {
                font-family: PatrolCJK, PatrolFallback;
                font-size: 10.5pt;
                line-height: 1.6;
                color: #222222;
                margin: 0;
                word-wrap: break-word;
            }
            .header { padding-bottom: 6pt; border-bottom: 1.5pt solid #1B365D; }
            .title { font-size: 16pt; text-align: center; margin-bottom: 6pt; }
            .title, .section-title, h1, h2, h3, h4 { font-weight: bold; color: #1A1A1A; page-break-after: avoid; }
            .meta-table { width: 100%; border-collapse: collapse; font-size: 10.5pt; }
            .meta-table td { padding: 0; width: 50%; }
            .section-title {
                font-size: 13pt;
                line-height: 1.25;
                margin: 14pt 0 6pt;
                border-left: 3pt solid #1B365D;
                padding-left: 6pt;
            }
            .patrol-list-section {
                page-break-before: always;
            }
            .md-body h1, .md-body h2, .md-body h3, .md-body h4 { font-size: 11pt; margin: 6pt 0 3pt; }
            .md-body p { margin: 3pt 0 5pt; text-align: justify; }
            .summary-body p { text-indent: 2em; }
            .md-body ul, .md-body ol { margin: 3pt 0 5pt; padding-left: 20pt; }
            .md-body li { margin: 3pt 0; }
            .md-body code, .md-body pre { font-family: PatrolCJK, PatrolFallback; font-size: 9pt; }
            .md-body pre { background: #FAFBFC; padding: 5pt; white-space: pre-wrap; }
            .md-body table, .data-table {
                width: 100%;
                table-layout: fixed;
                border-collapse: collapse;
                font-size: 9pt;
                line-height: 1.4;
                -fs-table-paginate: paginate;
            }
            .data-table { width: 99.8%; }
            thead { display: table-header-group; }
            tr { page-break-inside: avoid; }
            th, .md-body td, .data-table td {
                border: 0.5pt solid #9AA5B1;
                padding: 4pt 3pt;
                vertical-align: middle;
                /* OpenHTMLToPDF 1.0.10 通过 word-wrap 处理连续长串。 */
                word-break: break-all;
                word-wrap: break-word;
            }
            th { background: #EEF2F6; font-size: 9.5pt; font-weight: bold; text-align: left; }
            .even td { background: #FAFBFC; }
            .data-table th, .data-table td, .patrol-list-section .empty-tip { text-align: left; }
            .empty-tip { color: #555555; margin: 0; }
            """;

    private final Parser markdownParser;
    private final HtmlRenderer htmlRenderer;

    @Value("${platform.pdf-font-path:}")
    private String configuredFontPath;

    @Value("${platform.pdf-font-bold-path:}")
    private String configuredBoldFontPath;

    /** 初始化支持表格和 HTML 转义的 Markdown 解析器。 */
    public PatrolReportPdfService() {
        List<Extension> extensions = List.of(TablesExtension.create());
        this.markdownParser = Parser.builder().extensions(extensions).build();
        this.htmlRenderer = HtmlRenderer.builder().extensions(extensions).escapeHtml(true).build();
    }

    /** 兼容旧调用，uid 和 sessionId 仅用于保持方法签名。 */
    public byte[] renderReportPdf(
            String reportTitle,
            String uid,
            String sessionId,
            String warningDate,
            String summaryText,
            String reportMarkdown,
            List<BsgNewsPatrolCustomersEntity> customers) {
        return renderReportPdf(reportTitle, uid, sessionId, warningDate, summaryText, reportMarkdown, customers, null);
    }

    /** 渲染带任务发起人姓名的横向公文。 */
    public byte[] renderReportPdf(
            String reportTitle,
            String uid,
            String sessionId,
            String warningDate,
            String summaryText,
            String reportMarkdown,
            List<BsgNewsPatrolCustomersEntity> customers,
            String pusherName) {
        long startNanos = System.nanoTime();
        List<BsgNewsPatrolCustomersEntity> safeCustomers = customers == null ? List.of() : customers;
        String xhtml =
                buildXhtml(
                        reportTitle,
                        pusherName,
                        warningDate,
                        summaryText,
                        reportMarkdown,
                        safeCustomers);
        try (ByteArrayOutputStream out = new ByteArrayOutputStream()) {
            PdfRendererBuilder builder = new PdfRendererBuilder();
            builder.useFastMode();
            registerCjkFont(builder);
            builder.withHtmlContent(xhtml, null);
            builder.toStream(out);
            builder.run();
            byte[] pdfBytes = out.toByteArray();
            log.info("[报告导出] 排查报告 PDF 渲染完成 sessionId={} customers={} bytes={} costMs={}",
                    sessionId == null ? "-" : sessionId, safeCustomers.size(), pdfBytes.length,
                    LogSupport.costMs(startNanos));
            return pdfBytes;
        } catch (Exception e) {
            log.error("[报告导出] 排查报告 PDF 渲染失败 sessionId={} customers={} costMs={}",
                    sessionId == null ? "-" : sessionId, safeCustomers.size(),
                    LogSupport.costMs(startNanos), e);
            throw new IllegalStateException("生成舆情排查 PDF 报告失败: " + e.getMessage(), e);
        }
    }

    /** 基于落库报表实体与客户明细渲染 PDF 报告。 */
    public byte[] renderFromEntities(
            BsgNewsPatrolReportEntity report,
            List<BsgNewsPatrolCustomersEntity> customers,
            String fallbackTitle) {
        return renderFromEntities(report, customers, fallbackTitle, null);
    }

    /** 由调用方解析发起人，避免修改历史报表和归档。 */
    public byte[] renderFromEntities(
            BsgNewsPatrolReportEntity report,
            List<BsgNewsPatrolCustomersEntity> customers,
            String fallbackTitle,
            String pusherName) {
        String title =
                report != null && report.getReportTitle() != null && !report.getReportTitle().isBlank()
                        ? report.getReportTitle()
                        : (fallbackTitle == null || fallbackTitle.isBlank() ? "舆情风险排查报告" : fallbackTitle);
        String uid = report == null ? null : report.getUid();
        String sessionId = report == null ? null : report.getSessionId();
        String warningDate =
                report != null && report.getWarningDate() != null ? report.getWarningDate().toString() : "";
        String summary = report == null ? null : report.getReportSummary();
        String markdown = report == null ? null : report.getReportMarkdown();
        return renderReportPdf(title, uid, sessionId, warningDate, summary, markdown, customers, pusherName);
    }

    /** 分别注册两个静态 TrueType 字重，最后按缺失字形回退至 Arial Unicode。 */
    private void registerCjkFont(PdfRendererBuilder builder) {
        registerWeight(builder, configuredFontPath, "fonts/NotoSerifSC-Regular.ttf", 400);
        registerWeight(builder, configuredBoldFontPath, "fonts/NotoSerifSC-Bold.ttf", 700);
        ClassPathResource fallback = new ClassPathResource("fonts/ArialUnicode.ttf");
        builder.useFont(() -> openClassPathFont(fallback), "PatrolFallback", 400, FontStyle.NORMAL, true);
    }

    /** 单个字重可独立指定外部文件，不影响其余字重。 */
    private void registerWeight(PdfRendererBuilder builder, String path, String bundledPath, int weight) {
        if (path != null && !path.isBlank()) {
            File configured = new File(path.trim());
            if (configured.isFile() && configured.canRead()) {
                builder.useFont(configured, CJK_FONT_FAMILY, weight, FontStyle.NORMAL, true);
                return;
            }
            log.warn("[PDF] 字重 {} 的外部字体不可读，使用内置字体", weight);
        }
        ClassPathResource resource = new ClassPathResource(bundledPath);
        builder.useFont(() -> openClassPathFont(resource), CJK_FONT_FAMILY, weight, FontStyle.NORMAL, true);
    }

    /** 打开 classpath 内置字体输入流（每次渲染按需打开，兼容 Fat JAR 嵌套资源）。 */
    private InputStream openClassPathFont(ClassPathResource resource) {
        try {
            return resource.getInputStream();
        } catch (IOException e) {
            throw new UncheckedIOException("读取内置 PDF 中文字体失败: " + resource.getPath(), e);
        }
    }

    /** 组装符合 XHTML 规范的横向公文 HTML 字符串。 */
    String buildXhtml(
            String reportTitle,
            String pusherName,
            String warningDate,
            String summaryText,
            String reportMarkdown,
            List<BsgNewsPatrolCustomersEntity> customers) {
        String safeTitle =
                reportTitle == null || reportTitle.isBlank() ? "舆情风险排查分析报告" : reportTitle.trim();
        String reportDate = resolveReportDate(warningDate);

        StringBuilder sb = new StringBuilder(16 * 1024);
        sb.append("<?xml version=\"1.0\" encoding=\"UTF-8\"?>\n");
        sb.append("<!DOCTYPE html PUBLIC \"-//W3C//DTD XHTML 1.0 Strict//EN\" ")
                .append("\"http://www.w3.org/TR/xhtml1/DTD/xhtml1-strict.dtd\">\n");
        sb.append("<html xmlns=\"http://www.w3.org/1999/xhtml\" lang=\"zh-CN\">\n<head>\n");
        sb.append("<meta charset=\"UTF-8\" />\n");
        sb.append("<title>").append(escapeXml(safeTitle)).append("</title>\n");
        sb.append("<style type=\"text/css\">\n");
        sb.append(STYLES);
        sb.append("</style>\n</head>\n<body>\n");

        sb.append("<div class=\"header\">\n");
        sb.append("  <div class=\"title\">").append(escapeXml(safeTitle)).append("</div>\n");
        sb.append("  <table class=\"meta-table\"><tr>\n");
        sb.append("    <td><strong>报告时间：</strong>").append(escapeXml(reportDate)).append("</td>\n");
        sb.append("    <td><strong>推送人：</strong>").append(escapeXml(orDash(pusherName))).append("</td>\n");
        sb.append("  </tr></table>\n");
        sb.append("</div>\n");

        // 一、排查摘要
        sb.append("<div class=\"section-title\">一、排查摘要</div>\n");
        if (summaryText != null && !summaryText.isBlank()) {
            sb.append("<div class=\"summary-body md-body\">")
                    .append(renderMarkdownToXhtml(summaryText))
                    .append("</div>\n");
        } else {
            sb.append("<p class=\"empty-tip\">暂无排查摘要。</p>\n");
        }

        // 二、分析总结
        sb.append("<div class=\"section-title\">二、分析总结</div>\n");
        sb.append("<div class=\"md-body\">\n");
        String analysis = withoutTransmissionSection(reportMarkdown);
        if (!analysis.isBlank()) {
            sb.append(renderMarkdownToXhtml(analysis));
        } else {
            sb.append("<p class=\"empty-tip\">暂无详细分析总结。</p>");
        }
        sb.append("\n</div>\n");

        // 三、排查名单（独立区块强制新起一页，保留章节标题原有上边距以对齐左边框）
        sb.append("<div class=\"patrol-list-section\">\n");
        sb.append("<div class=\"section-title\">三、排查名单</div>\n");
        if (customers.isEmpty()) {
            sb.append("<p class=\"empty-tip\">本次排查未命中行内有效用信客户。</p>\n");
        } else {
            sb.append("""
                    <table class="data-table">
                    <colgroup>
                        <col style="width: 4%" /><col style="width: 16%" />
                        <col style="width: 9.5%" /><col style="width: 6.5%" />
                        <col style="width: 16.5%" /><col style="width: 8%" /><col style="width: 11.5%" />
                        <col style="width: 10%" /><col style="width: 10%" /><col style="width: 8%" />
                    </colgroup>
                    <thead><tr>
                        <th>序号</th><th>客户名称</th><th>客户号</th>
                        <th>传导类型</th><th>关联关系</th><th>条线</th>
                        <th>所属机构</th><th>业务品种</th><th>用信余额（元）</th><th>担保方式</th>
                    </tr></thead><tbody>
                    """);
            int idx = 1;
            for (BsgNewsPatrolCustomersEntity c : customers) {
                String usedAmt = formatUsedAmt(c);
                sb.append(idx % 2 == 0 ? "<tr class=\"even\">" : "<tr>");
                sb.append("<td>").append(idx++).append("</td>");
                sb.append("<td>").append(escapeXml(orDash(c.getCustomerName()))).append("</td>");
                sb.append("<td>").append(escapeXml(orDash(c.getCustomerCode()))).append("</td>");
                sb.append("<td>").append(escapeXml(orDash(c.getConductionType()))).append("</td>");
                sb.append("<td>").append(escapeXml(orDash(c.getRelationDesc()))).append("</td>");
                sb.append("<td>").append(escapeXml(orDash(c.getBizLine()))).append("</td>");
                sb.append("<td>").append(escapeXml(orDash(c.getNodeName()))).append("</td>");
                sb.append("<td>").append(escapeXml(orDash(c.getBusiType()))).append("</td>");
                sb.append("<td>").append(escapeXml(usedAmt)).append("</td>");
                sb.append("<td>").append(escapeXml(orDash(c.getGuarMode()))).append("</td>");
                sb.append("</tr>\n");
            }
            sb.append("</tbody>\n</table>\n");
        }
        sb.append("</div>\n");

        sb.append("</body>\n</html>");
        return sb.toString();
    }

    /** 仅在 PDF 的分析总结中跳过第三节，保留后续同级编号标题和正文。 */
    static String withoutTransmissionSection(String markdown) {
        if (markdown == null) {
            return "";
        }
        StringBuilder kept = new StringBuilder();
        int skippedLevel = -1;
        int skippedIndent = 0;
        for (String line : markdown.split("\\R")) {
            Matcher heading = NUMBERED_HEADING.matcher(line);
            if (heading.matches()) {
                int level = heading.group(2) == null ? 0 : heading.group(2).length();
                int indent = heading.group(1).length();
                if (skippedLevel == level && indent <= skippedIndent) {
                    skippedLevel = -1;
                }
                if (skippedLevel < 0 && "3".equals(heading.group(3))
                        && TRANSMISSION.matcher(heading.group(4)).matches()) {
                    skippedLevel = level;
                    skippedIndent = indent;
                }
            }
            if (skippedLevel < 0) {
                kept.append(line).append('\n');
            }
        }
        return kept.toString();
    }

    /** 将 Markdown 文本转换为严格闭合的 XHTML 片段，保证 OpenHTMLToPDF 正常解析。 */
    private String renderMarkdownToXhtml(String markdown) {
        Node document = markdownParser.parse(markdown);
        String html = htmlRenderer.render(document);
        // CommonMark 输出的 <br> / <hr> 转换为 XHTML 自闭合标签
        return html.replace("<br>", "<br />").replace("<hr>", "<hr />");
    }

    /** 解析报告日期（固定 yyyy-MM-dd，缺省回退当日日期）。 */
    private String resolveReportDate(String warningDate) {
        if (warningDate != null && !warningDate.isBlank()) {
            String trimmed = warningDate.trim();
            return trimmed.length() >= 10 ? trimmed.substring(0, 10) : trimmed;
        }
        return LocalDate.now().toString();
    }

    /** 格式化用信余额展示值（优先保留两位小数，无值回退 "-"）。 */
    private String formatUsedAmt(BsgNewsPatrolCustomersEntity customer) {
        if (customer.getUsedAmt() != null) {
            BigDecimal scaled = customer.getUsedAmt().setScale(2, RoundingMode.HALF_UP);
            return scaled.toPlainString();
        }
        return orDash(customer.getUsedAmtStr());
    }

    /** 名单和报告头的空值占位。 */
    private String orDash(String value) {
        return value == null || value.isBlank() ? "-" : value.trim();
    }

    /** 转义插入 XHTML 的纯文本。 */
    private String escapeXml(String input) {
        if (input == null) {
            return "";
        }
        return input.replace("&", "&amp;")
                .replace("<", "&lt;")
                .replace(">", "&gt;")
                .replace("\"", "&quot;")
                .replace("'", "&#39;");
    }
}
