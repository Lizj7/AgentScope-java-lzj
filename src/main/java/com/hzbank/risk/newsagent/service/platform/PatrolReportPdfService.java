package com.hzbank.risk.newsagent.service.platform;

import com.hzbank.risk.newsagent.entity.platform.BsgNewsPatrolCustomersEntity;
import com.hzbank.risk.newsagent.entity.platform.BsgNewsPatrolReportEntity;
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
import java.util.Locale;

/**
 * 舆情排查报告 PDF 生成服务：按业务公文模板将「一、排查摘要 → 二、分析总结 → 三、排查名单」
 * 渲染为黑白简洁风格、带中文排版与页码的 PDF 字节流。
 *
 * <p>基于 CommonMark（Markdown → XHTML）+ OpenHTMLToPDF（XHTML/CSS → PDF），自动探测本地/服务器中文字体
 * （支持通过 {@code platform.pdf-font-path} 显式覆盖），避免中文乱码。
 */
@Slf4j
@Service
public class PatrolReportPdfService {

    private static final String CJK_FONT_FAMILY = "PatrolCJK";

    /** 项目内置中文字体 classpath 路径（随 JAR 打包，解决内网 Linux 容器无中文字体问题）。 */
    private static final String BUNDLED_FONT_CLASSPATH = "fonts/ArialUnicode.ttf";

    private static final List<String> DEFAULT_FONT_CANDIDATES =
            List.of(
                    "/System/Library/Fonts/Supplemental/Arial Unicode.ttf",
                    "/Library/Fonts/Arial Unicode.ttf",
                    "/usr/share/fonts/truetype/wqy/wqy-zenhei.ttc",
                    "/usr/share/fonts/truetype/wqy/wqy-microhei.ttc",
                    "/usr/share/fonts/truetype/noto/NotoSansCJK-Regular.ttc",
                    "/usr/share/fonts/opentype/noto/NotoSansCJK-Regular.ttc",
                    "/usr/share/fonts/truetype/droid/DroidSansFallbackFull.ttf");

    private final Parser markdownParser;
    private final HtmlRenderer htmlRenderer;

    @Value("${platform.pdf-font-path:}")
    private String configuredFontPath;

    public PatrolReportPdfService() {
        List<Extension> extensions = List.of(TablesExtension.create());
        this.markdownParser = Parser.builder().extensions(extensions).build();
        this.htmlRenderer = HtmlRenderer.builder().extensions(extensions).escapeHtml(true).build();
    }

    /**
     * 渲染完整的舆情排查 PDF 报告（黑白简洁公文风：报告头、一、排查摘要、二、分析总结、三、排查名单）。
     *
     * @param reportTitle    报告标题
     * @param uid            排查批次 UID（可空，用作报告编号）
     * @param sessionId      任务会话 ID（保留入参兼容，公文模板正文不展示）
     * @param warningDate    报告日期（yyyy-MM-dd，可空，空时取当前日期）
     * @param summaryText    排查摘要文本（可空）
     * @param reportMarkdown 分析总结 Markdown 正文（可空）
     * @param customers      排查客户明细列表（可空）
     * @return PDF 二进制字节数组
     */
    public byte[] renderReportPdf(
            String reportTitle,
            String uid,
            String sessionId,
            String warningDate,
            String summaryText,
            String reportMarkdown,
            List<BsgNewsPatrolCustomersEntity> customers) {
        String xhtml =
                buildXhtml(
                        reportTitle,
                        uid,
                        sessionId,
                        warningDate,
                        summaryText,
                        reportMarkdown,
                        customers == null ? List.of() : customers);
        try (ByteArrayOutputStream out = new ByteArrayOutputStream()) {
            PdfRendererBuilder builder = new PdfRendererBuilder();
            builder.useFastMode();
            registerCjkFont(builder);
            builder.withHtmlContent(xhtml, null);
            builder.toStream(out);
            builder.run();
            return out.toByteArray();
        } catch (Exception e) {
            throw new IllegalStateException("生成舆情排查 PDF 报告失败: " + e.getMessage(), e);
        }
    }

    /** 基于落库报表实体与客户明细渲染 PDF 报告。 */
    public byte[] renderFromEntities(
            BsgNewsPatrolReportEntity report,
            List<BsgNewsPatrolCustomersEntity> customers,
            String fallbackTitle) {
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
        return renderReportPdf(title, uid, sessionId, warningDate, summary, markdown, customers);
    }

    /**
     * 自动加载可用中文字体（按以下优先级）：
     * <ol>
     *   <li>{@code platform.pdf-font-path} 显式指定的磁盘字体文件；</li>
     *   <li>项目内置 classpath 字体 {@code fonts/ArialUnicode.ttf}（随 JAR 打包，免宿主机安装）；</li>
     *   <li>宿主机系统常见 TTF 字体候选路径兜底。</li>
     * </ol>
     */
    private void registerCjkFont(PdfRendererBuilder builder) {
        if (configuredFontPath != null && !configuredFontPath.isBlank()) {
            File configured = new File(configuredFontPath.trim());
            if (configured.isFile()) {
                builder.useFont(configured, CJK_FONT_FAMILY);
                return;
            }
            log.warn("[PDF] 配置字体不存在: {}，尝试加载项目内置中文字体", configuredFontPath);
        }
        ClassPathResource bundled = new ClassPathResource(BUNDLED_FONT_CLASSPATH);
        if (bundled.exists()) {
            builder.useFont(() -> openClassPathFont(bundled), CJK_FONT_FAMILY);
            log.debug("[PDF] 使用项目内置 classpath 字体: {}", BUNDLED_FONT_CLASSPATH);
            return;
        }
        for (String candidate : DEFAULT_FONT_CANDIDATES) {
            File fontFile = new File(candidate);
            if (fontFile.isFile() && candidate.toLowerCase(Locale.ROOT).endsWith(".ttf")) {
                builder.useFont(fontFile, CJK_FONT_FAMILY);
                log.debug("[PDF] 使用系统字体: {}", candidate);
                return;
            }
        }
        log.warn("[PDF] 未找到可用 TTF 中文字体，PDF 中文字形可能回退");
    }

    /** 打开 classpath 内置字体输入流（每次渲染按需打开，兼容 Fat JAR 嵌套资源）。 */
    private InputStream openClassPathFont(ClassPathResource resource) {
        try {
            return resource.getInputStream();
        } catch (IOException e) {
            throw new UncheckedIOException("读取内置 PDF 中文字体失败: " + resource.getPath(), e);
        }
    }

    /** 组装符合 XHTML 规范的黑白简洁公文风 HTML 字符串。 */
    private String buildXhtml(
            String reportTitle,
            String uid,
            String sessionId,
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
        sb.append("@page { size: A4; margin: 22mm 18mm 20mm 18mm; ")
                .append("@bottom-right { content: \"第 \" counter(page) \" 页 / 共 \" counter(pages) \" 页\"; ")
                .append("font-family: '").append(CJK_FONT_FAMILY).append("', sans-serif; font-size: 9px; color: #555555; } }\n");
        sb.append("body { font-family: '").append(CJK_FONT_FAMILY)
                .append("', sans-serif; font-size: 10.5px; line-height: 1.75; color: #111111; margin: 0; background: #ffffff; }\n");
        sb.append(".header { padding-bottom: 10px; margin-bottom: 14px; border-bottom: 1px solid #222222; }\n");
        sb.append(".title { font-size: 16px; font-weight: bold; color: #000000; margin: 0 0 10px 0; line-height: 1.4; }\n");
        sb.append(".meta-table { width: 100%; border-collapse: collapse; font-size: 10px; color: #222222; }\n");
        sb.append(".meta-table td { padding: 2px 8px 2px 0; width: 50%; }\n");
        sb.append(".section-title { font-size: 12.5px; font-weight: bold; color: #000000; margin: 16px 0 8px 0; }\n");
        sb.append(".summary-body p { margin: 0 0 6px 0; text-indent: 2em; text-align: justify; }\n");
        sb.append(".summary-body ul, .summary-body ol { margin: 4px 0 6px 0; padding-left: 20px; }\n");
        sb.append(".md-body h1 { font-size: 12px; font-weight: bold; color: #000000; margin: 10px 0 5px 0; }\n");
        sb.append(".md-body h2 { font-size: 11.5px; font-weight: bold; color: #000000; margin: 9px 0 4px 0; }\n");
        sb.append(".md-body h3 { font-size: 10.5px; font-weight: bold; color: #111111; margin: 7px 0 4px 0; }\n");
        sb.append(".md-body p { margin: 4px 0 6px 0; text-align: justify; }\n");
        sb.append(".md-body ul, .md-body ol { margin: 4px 0 6px 0; padding-left: 20px; }\n");
        sb.append(".md-body li { margin: 3px 0; }\n");
        sb.append(".md-body table { width: 100%; border-collapse: collapse; font-size: 9px; margin: 8px 0; }\n");
        sb.append(".md-body th, .md-body td { border: 1px solid #333333; padding: 4px 6px; color: #111111; }\n");
        sb.append(".md-body th { background: #f2f2f2; font-weight: bold; text-align: left; }\n");
        sb.append(".md-body code { background: #f5f5f5; padding: 1px 3px; font-size: 9.5px; }\n");
        sb.append(".md-body pre { background: #fafafa; border: 1px solid #cccccc; padding: 6px; white-space: pre-wrap; word-break: break-all; font-size: 8.5px; }\n");
        sb.append(".data-table { width: 100%; border-collapse: collapse; font-size: 9px; margin-top: 8px; table-layout: fixed; word-wrap: break-word; }\n");
        sb.append(".data-table th { background: #f2f2f2; color: #111111; font-weight: bold; padding: 6px 5px; text-align: left; border: 1px solid #333333; }\n");
        sb.append(".data-table td { padding: 5px; border: 1px solid #333333; vertical-align: top; color: #111111; background: #ffffff; }\n");
        sb.append(".col-center { text-align: center; }\n");
        sb.append(".col-right { text-align: right; }\n");
        sb.append(".empty-tip { color: #555555; padding: 4px 0; margin: 0; }\n");
        sb.append("</style>\n</head>\n<body>\n");

        // Header（黑白公文头：标题 + 报告时间 / 报告编号）
        sb.append("<div class=\"header\">\n");
        sb.append("  <div class=\"title\">").append(escapeXml(safeTitle)).append("</div>\n");
        sb.append("  <table class=\"meta-table\"><tr>\n");
        sb.append("    <td><strong>报告时间：</strong>").append(escapeXml(reportDate)).append("</td>\n");
        sb.append("    <td><strong>报告编号：</strong>").append(escapeXml(orDash(uid))).append("</td>\n");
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
        if (reportMarkdown != null && !reportMarkdown.isBlank()) {
            sb.append(renderMarkdownToXhtml(reportMarkdown));
        } else {
            sb.append("<p class=\"empty-tip\">暂无详细分析总结。</p>");
        }
        sb.append("\n</div>\n");

        // 三、排查名单
        sb.append("<div class=\"section-title\">三、排查名单</div>\n");
        if (customers.isEmpty()) {
            sb.append("<p class=\"empty-tip\">本次排查未命中行内有效用信客户。</p>\n");
        } else {
            sb.append("<table class=\"data-table\">\n<thead><tr>\n");
            sb.append("<th class=\"col-center\" style=\"width:5%;\">序号</th>");
            sb.append("<th style=\"width:18%;\">客户名称</th>");
            sb.append("<th style=\"width:12%;\">客户号</th>");
            sb.append("<th class=\"col-center\" style=\"width:8%;\">传导类型</th>");
            sb.append("<th style=\"width:10%;\">条线</th>");
            sb.append("<th style=\"width:14%;\">所属机构</th>");
            sb.append("<th style=\"width:12%;\">业务品种</th>");
            sb.append("<th class=\"col-right\" style=\"width:11%;\">用信余额</th>");
            sb.append("<th style=\"width:10%;\">担保方式</th>\n");
            sb.append("</tr></thead>\n<tbody>\n");
            int idx = 1;
            for (BsgNewsPatrolCustomersEntity c : customers) {
                String usedAmt = formatUsedAmt(c);
                sb.append("<tr>");
                sb.append("<td class=\"col-center\">").append(idx++).append("</td>");
                sb.append("<td>").append(escapeXml(orDash(c.getCustomerName()))).append("</td>");
                sb.append("<td>").append(escapeXml(orDash(c.getCustomerCode()))).append("</td>");
                sb.append("<td class=\"col-center\">").append(escapeXml(orDash(c.getConductionType()))).append("</td>");
                sb.append("<td>").append(escapeXml(orDash(c.getBizLine()))).append("</td>");
                sb.append("<td>").append(escapeXml(orDash(c.getNodeName()))).append("</td>");
                sb.append("<td>").append(escapeXml(orDash(c.getBusiType()))).append("</td>");
                sb.append("<td class=\"col-right\">").append(escapeXml(usedAmt)).append("</td>");
                sb.append("<td>").append(escapeXml(orDash(c.getGuarMode()))).append("</td>");
                sb.append("</tr>\n");
            }
            sb.append("</tbody>\n</table>\n");
        }

        sb.append("</body>\n</html>");
        return sb.toString();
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

    private String orDash(String value) {
        return value == null || value.isBlank() ? "-" : value.trim();
    }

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
