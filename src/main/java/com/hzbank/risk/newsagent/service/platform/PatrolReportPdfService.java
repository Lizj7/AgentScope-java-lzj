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
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.Locale;

/**
 * 舆情排查报告 PDF 生成服务：将「分析总结 Markdown + 排查客户名单表格」渲染为带中文排版、页码与样式的 PDF 字节流。
 *
 * <p>基于 CommonMark（Markdown → XHTML）+ OpenHTMLToPDF（XHTML/CSS → PDF），自动探测本地/服务器中文字体
 * （支持通过 {@code platform.pdf-font-path} 显式覆盖），避免中文乱码。
 */
@Slf4j
@Service
public class PatrolReportPdfService {

    private static final DateTimeFormatter TS_FMT = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");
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
     * 渲染完整的舆情排查 PDF 报告（含报告头、核心摘要、排查客户名单表格与完整 Markdown 分析总结）。
     *
     * @param reportTitle    报告标题
     * @param uid            排查批次 UID（可空）
     * @param sessionId      任务会话 ID（可空）
     * @param warningDate    预警日期（可空）
     * @param summaryText    核心摘要文本（可空）
     * @param reportMarkdown 完整 Markdown 分析正文（可空）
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

    /** 组装符合 XHTML 规范的 HTML 字符串。 */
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
        BigDecimal totalUsedAmt = BigDecimal.ZERO;
        int directCount = 0;
        int indirectCount = 0;
        int transmitCount = 0;
        for (BsgNewsPatrolCustomersEntity c : customers) {
            if (c.getUsedAmt() != null) {
                totalUsedAmt = totalUsedAmt.add(c.getUsedAmt());
            }
            String ct = c.getConductionType();
            if ("直接".equals(ct)) {
                directCount++;
            } else if ("间接".equals(ct)) {
                indirectCount++;
            } else if ("传导".equals(ct)) {
                transmitCount++;
            }
        }

        StringBuilder sb = new StringBuilder(16 * 1024);
        sb.append("<?xml version=\"1.0\" encoding=\"UTF-8\"?>\n");
        sb.append("<!DOCTYPE html PUBLIC \"-//W3C//DTD XHTML 1.0 Strict//EN\" ")
                .append("\"http://www.w3.org/TR/xhtml1/DTD/xhtml1-strict.dtd\">\n");
        sb.append("<html xmlns=\"http://www.w3.org/1999/xhtml\" lang=\"zh-CN\">\n<head>\n");
        sb.append("<meta charset=\"UTF-8\" />\n");
        sb.append("<title>").append(escapeXml(safeTitle)).append("</title>\n");
        sb.append("<style type=\"text/css\">\n");
        sb.append("@page { size: A4; margin: 18mm 14mm 18mm 14mm; ")
                .append("@bottom-right { content: \"第 \" counter(page) \" 页 / 共 \" counter(pages) \" 页\"; ")
                .append("font-family: '").append(CJK_FONT_FAMILY).append("', sans-serif; font-size: 9px; color: #64748b; } ")
                .append("@bottom-left { content: \"智能体舆情风险排查报告\"; ")
                .append("font-family: '").append(CJK_FONT_FAMILY).append("', sans-serif; font-size: 9px; color: #94a3b8; } }\n");
        sb.append("body { font-family: '").append(CJK_FONT_FAMILY)
                .append("', sans-serif; font-size: 10.5px; line-height: 1.65; color: #1e293b; margin: 0; }\n");
        sb.append(".header { border-bottom: 2px solid #1d4ed8; padding-bottom: 10px; margin-bottom: 14px; }\n");
        sb.append(".title { font-size: 18px; font-weight: bold; color: #0f172a; margin: 0 0 8px 0; }\n");
        sb.append(".meta-table { width: 100%; border-collapse: collapse; font-size: 9.5px; color: #475569; }\n");
        sb.append(".meta-table td { padding: 3px 6px 3px 0; }\n");
        sb.append(".kpi-table { width: 100%; border-collapse: separate; border-spacing: 6px 0; margin: 10px -6px 14px -6px; }\n");
        sb.append(".kpi-card { background: #f8fafc; border: 1px solid #dbeafe; border-radius: 4px; padding: 8px 10px; text-align: center; }\n");
        sb.append(".kpi-label { font-size: 9px; color: #64748b; }\n");
        sb.append(".kpi-val { font-size: 14px; font-weight: bold; color: #1d4ed8; margin-top: 2px; }\n");
        sb.append(".section-title { font-size: 13px; font-weight: bold; color: #0f172a; border-left: 3px solid #1d4ed8; padding-left: 8px; margin: 16px 0 8px 0; }\n");
        sb.append(".summary-box { background: #f0f6fc; border: 1px solid #cfe3fb; border-radius: 4px; padding: 10px 12px; margin-bottom: 12px; }\n");
        sb.append(".data-table { width: 100%; border-collapse: collapse; font-size: 9px; margin-top: 6px; table-layout: fixed; word-wrap: break-word; }\n");
        sb.append(".data-table th { background: #1e3a8a; color: #ffffff; padding: 6px 5px; text-align: left; border: 1px solid #cbd5e1; }\n");
        sb.append(".data-table td { padding: 5px; border: 1px solid #cbd5e1; vertical-align: top; }\n");
        sb.append(".data-table tr:nth-child(even) td { background: #f8fafc; }\n");
        sb.append(".badge { display: inline-block; padding: 1px 5px; border-radius: 3px; font-size: 8.5px; font-weight: bold; }\n");
        sb.append(".badge-direct { background: #fee2e2; color: #b91c1c; }\n");
        sb.append(".badge-indirect { background: #fef3c7; color: #b45309; }\n");
        sb.append(".badge-transmit { background: #dbeafe; color: #1d4ed8; }\n");
        sb.append(".md-body h1 { font-size: 13.5px; color: #0f172a; margin: 12px 0 6px 0; }\n");
        sb.append(".md-body h2 { font-size: 12px; color: #1e3a8a; margin: 10px 0 5px 0; }\n");
        sb.append(".md-body h3 { font-size: 11px; color: #334155; margin: 8px 0 4px 0; }\n");
        sb.append(".md-body p { margin: 4px 0; }\n");
        sb.append(".md-body ul, .md-body ol { margin: 4px 0 6px 0; padding-left: 18px; }\n");
        sb.append(".md-body li { margin: 2px 0; }\n");
        sb.append(".md-body table { width: 100%; border-collapse: collapse; font-size: 9px; margin: 6px 0; }\n");
        sb.append(".md-body th, .md-body td { border: 1px solid #cbd5e1; padding: 4px 6px; }\n");
        sb.append(".md-body th { background: #f1f5f9; }\n");
        sb.append(".md-body code { background: #f1f5f9; padding: 1px 3px; border-radius: 2px; font-size: 9.5px; }\n");
        sb.append(".md-body pre { background: #f8fafc; border: 1px solid #e2e8f0; padding: 6px; white-space: pre-wrap; word-break: break-all; font-size: 8.5px; }\n");
        sb.append(".empty-tip { color: #64748b; font-style: italic; padding: 8px 0; }\n");
        sb.append("</style>\n</head>\n<body>\n");

        // Header
        sb.append("<div class=\"header\">\n");
        sb.append("  <div class=\"title\">").append(escapeXml(safeTitle)).append("</div>\n");
        sb.append("  <table class=\"meta-table\"><tr>\n");
        sb.append("    <td><strong>预警日期：</strong>").append(escapeXml(orDash(warningDate))).append("</td>\n");
        sb.append("    <td><strong>报告编号：</strong>").append(escapeXml(orDash(uid))).append("</td>\n");
        sb.append("  </tr><tr>\n");
        sb.append("    <td><strong>任务会话：</strong>").append(escapeXml(orDash(sessionId))).append("</td>\n");
        sb.append("    <td><strong>生成时间：</strong>").append(TS_FMT.format(LocalDateTime.now())).append("</td>\n");
        sb.append("  </tr></table>\n");
        sb.append("</div>\n");

        // KPI Strip
        sb.append("<table class=\"kpi-table\"><tr>\n");
        sb.append("  <td class=\"kpi-card\"><div class=\"kpi-label\">命中客户数</div><div class=\"kpi-val\">")
                .append(customers.size()).append(" 家</div></td>\n");
        sb.append("  <td class=\"kpi-card\"><div class=\"kpi-label\">传导分布（直接/间接/传导）</div><div class=\"kpi-val\">")
                .append(directCount).append(" / ").append(indirectCount).append(" / ").append(transmitCount)
                .append("</div></td>\n");
        sb.append("  <td class=\"kpi-card\"><div class=\"kpi-label\">合计用信余额</div><div class=\"kpi-val\">")
                .append(totalUsedAmt.stripTrailingZeros().toPlainString()).append("</div></td>\n");
        sb.append("</tr></table>\n");

        // Executive summary
        if (summaryText != null && !summaryText.isBlank()) {
            sb.append("<div class=\"section-title\">一、核心排查摘要</div>\n");
            sb.append("<div class=\"summary-box md-body\">")
                    .append(renderMarkdownToXhtml(summaryText))
                    .append("</div>\n");
        }

        // Screened customer list
        sb.append("<div class=\"section-title\">二、涉险排查客户名单（共 ")
                .append(customers.size())
                .append(" 家）</div>\n");
        if (customers.isEmpty()) {
            sb.append("<div class=\"empty-tip\">本次排查未命中行内有效用信客户。</div>\n");
        } else {
            sb.append("<table class=\"data-table\">\n<thead><tr>\n");
            sb.append("<th style=\"width:5%;\">序</th>");
            sb.append("<th style=\"width:11%;\">客户号</th>");
            sb.append("<th style=\"width:18%;\">客户名称</th>");
            sb.append("<th style=\"width:8%;\">传导</th>");
            sb.append("<th style=\"width:13%;\">行业</th>");
            sb.append("<th style=\"width:15%;\">机构/团队</th>");
            sb.append("<th style=\"width:11%;\">业务品种</th>");
            sb.append("<th style=\"width:9%;\">用信余额</th>");
            sb.append("<th style=\"width:10%;\">担保方式</th>\n");
            sb.append("</tr></thead>\n<tbody>\n");
            int idx = 1;
            for (BsgNewsPatrolCustomersEntity c : customers) {
                String orgTeam = combineOrgTeam(c.getNodeName(), c.getTeamName());
                String usedAmt =
                        c.getUsedAmt() != null
                                ? c.getUsedAmt().stripTrailingZeros().toPlainString()
                                : orDash(c.getUsedAmtStr());
                sb.append("<tr>");
                sb.append("<td>").append(idx++).append("</td>");
                sb.append("<td>").append(escapeXml(orDash(c.getCustomerCode()))).append("</td>");
                sb.append("<td>").append(escapeXml(orDash(c.getCustomerName()))).append("</td>");
                sb.append("<td>").append(renderConductionBadge(c.getConductionType())).append("</td>");
                sb.append("<td>").append(escapeXml(orDash(c.getIndustryAgg()))).append("</td>");
                sb.append("<td>").append(escapeXml(orDash(orgTeam))).append("</td>");
                sb.append("<td>").append(escapeXml(orDash(c.getBusiType()))).append("</td>");
                sb.append("<td>").append(escapeXml(usedAmt)).append("</td>");
                sb.append("<td>").append(escapeXml(orDash(c.getGuarMode()))).append("</td>");
                sb.append("</tr>\n");
            }
            sb.append("</tbody>\n</table>\n");
        }

        // Full Markdown analysis report
        sb.append("<div class=\"section-title\">三、舆情风险分析总结</div>\n");
        sb.append("<div class=\"md-body\">\n");
        if (reportMarkdown != null && !reportMarkdown.isBlank()) {
            sb.append(renderMarkdownToXhtml(reportMarkdown));
        } else {
            sb.append("<p class=\"empty-tip\">暂无详细 Markdown 分析正文。</p>");
        }
        sb.append("\n</div>\n</body>\n</html>");
        return sb.toString();
    }

    /** 将 Markdown 文本转换为严格闭合的 XHTML 片段，保证 OpenHTMLToPDF 正常解析。 */
    private String renderMarkdownToXhtml(String markdown) {
        Node document = markdownParser.parse(markdown);
        String html = htmlRenderer.render(document);
        // CommonMark 输出的 <br> / <hr> 转换为 XHTML 自闭合标签
        return html.replace("<br>", "<br />").replace("<hr>", "<hr />");
    }

    private String renderConductionBadge(String type) {
        if ("直接".equals(type)) {
            return "<span class=\"badge badge-direct\">直接</span>";
        }
        if ("间接".equals(type)) {
            return "<span class=\"badge badge-indirect\">间接</span>";
        }
        if ("传导".equals(type)) {
            return "<span class=\"badge badge-transmit\">传导</span>";
        }
        return escapeXml(orDash(type));
    }

    private String combineOrgTeam(String nodeName, String teamName) {
        boolean hasNode = nodeName != null && !nodeName.isBlank();
        boolean hasTeam = teamName != null && !teamName.isBlank();
        if (hasNode && hasTeam) {
            return teamName.contains(nodeName) ? teamName : nodeName + " / " + teamName;
        }
        return hasTeam ? teamName : (hasNode ? nodeName : "-");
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
