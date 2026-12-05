package com.hzbank.risk.newsagent.service.platform;

import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.w3c.dom.Document;
import org.w3c.dom.Element;
import org.w3c.dom.NodeList;

import javax.xml.XMLConstants;
import javax.xml.parsers.DocumentBuilder;
import javax.xml.parsers.DocumentBuilderFactory;
import java.io.ByteArrayInputStream;
import java.net.URI;
import java.net.URLEncoder;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.time.ZonedDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.regex.Pattern;

/**
 * 外网免 Key 公开联网检索服务（专用于本地/外网回归测试，不依赖行内百度千帆网关）。
 *
 * <p>优先使用 Google News 中文 RSS（新闻时效与媒体来源准确），无结果或请求失败时降级至 Bing Web RSS；
 * 全部不可用时返回带 {@code degraded=true} 标记的空结果，避免中断智能体执行链路。
 */
@Slf4j
@Service
public class ExternalWebSearchService {

    private static final int DEFAULT_LIMIT = 8;
    private static final int MAX_LIMIT = 15;
    private static final Duration REQUEST_TIMEOUT = Duration.ofSeconds(12);
    private static final String USER_AGENT =
            "Mozilla/5.0 (Macintosh; Intel Mac OS X 10_15_7) AppleWebKit/537.36 "
                    + "(KHTML, like Gecko) Chrome/126.0.0.0 Safari/537.36";
    private static final Pattern HTML_TAG_PATTERN = Pattern.compile("<[^>]+>");
    private static final Pattern WHITESPACE_PATTERN = Pattern.compile("\\s+");
    private static final DateTimeFormatter OUTPUT_DATE_FORMAT = DateTimeFormatter.ISO_LOCAL_DATE;

    private final HttpClient httpClient =
            HttpClient.newBuilder()
                    .connectTimeout(REQUEST_TIMEOUT)
                    .followRedirects(HttpClient.Redirect.NORMAL)
                    .build();

    /**
     * 执行公开联网检索，返回与舆情/通用 SKILL 兼容的 {@code references[]} 结构。
     *
     * @param query   检索关键词
     * @param recency 可选时效过滤（如 day/week/month，追加至 Google News 查询语法）
     * @param limit   返回条数上限（默认 8，最大 15）
     * @return 结构化检索结果，含 {@code query}、{@code provider}、{@code degraded}、{@code references}
     */
    public Map<String, Object> searchWeb(String query, String recency, Integer limit) {
        String trimmedQuery = query == null ? "" : query.trim();
        int maxItems = normalizeLimit(limit);
        if (trimmedQuery.isBlank()) {
            return buildResponse(trimmedQuery, "none", true, "检索关键词为空", List.of());
        }

        // 1. 优先查 Google News 中文 RSS（适合新闻/舆情核验及热点事件检索）
        String newsQuery = appendRecencyFilter(trimmedQuery, recency);
        String googleNewsUrl =
                "https://news.google.com/rss/search?q="
                        + URLEncoder.encode(newsQuery, StandardCharsets.UTF_8)
                        + "&hl=zh-CN&gl=CN&ceid=CN:zh-Hans";
        List<Map<String, Object>> refs = fetchRssReferences(googleNewsUrl, maxItems, "google_news_rss");
        if (!refs.isEmpty()) {
            return buildResponse(trimmedQuery, "google_news_rss", false, null, refs);
        }

        // 若带时效参数无结果，放宽时效重试一次 Google News RSS
        if (!newsQuery.equals(trimmedQuery)) {
            String relaxedUrl =
                    "https://news.google.com/rss/search?q="
                            + URLEncoder.encode(trimmedQuery, StandardCharsets.UTF_8)
                            + "&hl=zh-CN&gl=CN&ceid=CN:zh-Hans";
            refs = fetchRssReferences(relaxedUrl, maxItems, "google_news_rss");
            if (!refs.isEmpty()) {
                return buildResponse(trimmedQuery, "google_news_rss", false, null, refs);
            }
        }

        // 2. 降级至 Bing Web RSS（补充常规网页问答场景）
        String bingUrl =
                "https://www.bing.com/search?q="
                        + URLEncoder.encode(trimmedQuery, StandardCharsets.UTF_8)
                        + "&format=rss&setlang=zh-CN";
        refs = fetchRssReferences(bingUrl, maxItems, "bing_web_rss");
        if (!refs.isEmpty()) {
            return buildResponse(trimmedQuery, "bing_web_rss", false, null, refs);
        }

        // 3. 全部公开源均无有效结果或网络受限：安全降级，返回空列表供智能体按规则标记“存疑/未找到来源”
        return buildResponse(
                trimmedQuery,
                "degraded",
                true,
                "公开联网搜索暂未召回有效网页结果，已降级返回空列表",
                List.of());
    }

    /** 请求指定 RSS 源并安全解析为标准化网页引用列表。 */
    private List<Map<String, Object>> fetchRssReferences(String url, int maxItems, String provider) {
        try {
            HttpRequest request =
                    HttpRequest.newBuilder()
                            .uri(URI.create(url))
                            .timeout(REQUEST_TIMEOUT)
                            .header("User-Agent", USER_AGENT)
                            .header("Accept", "application/rss+xml, application/xml, text/xml;q=0.9, */*;q=0.8")
                            .GET()
                            .build();
            HttpResponse<byte[]> response =
                    httpClient.send(request, HttpResponse.BodyHandlers.ofByteArray());
            if (response.statusCode() < 200 || response.statusCode() >= 300 || response.body() == null) {
                log.warn("[ext-web-search] provider={} HTTP status={}", provider, response.statusCode());
                return List.of();
            }
            return parseRssItems(response.body(), maxItems);
        } catch (Exception e) {
            log.warn("[ext-web-search] provider={} 请求或解析失败: {}", provider, e.getMessage());
            return List.of();
        }
    }

    /** 禁用 XXE 解析 RSS XML 文档，提取 title / content / url / date / website。 */
    private List<Map<String, Object>> parseRssItems(byte[] xmlBytes, int maxItems) throws Exception {
        DocumentBuilderFactory factory = DocumentBuilderFactory.newInstance();
        factory.setFeature(XMLConstants.FEATURE_SECURE_PROCESSING, true);
        factory.setFeature("http://apache.org/xml/features/disallow-doctype-decl", true);
        factory.setFeature("http://xml.org/sax/features/external-general-entities", false);
        factory.setFeature("http://xml.org/sax/features/external-parameter-entities", false);
        factory.setExpandEntityReferences(false);

        DocumentBuilder builder = factory.newDocumentBuilder();
        Document document = builder.parse(new ByteArrayInputStream(xmlBytes));
        NodeList itemNodes = document.getElementsByTagName("item");

        List<Map<String, Object>> results = new ArrayList<>();
        int count = Math.min(itemNodes.getLength(), maxItems);
        for (int i = 0; i < count; i++) {
            Element item = (Element) itemNodes.item(i);
            String title = cleanText(firstTagText(item, "title"));
            String link = cleanText(firstTagText(item, "link"));
            String rawDesc = firstTagText(item, "description");
            String content = cleanHtml(rawDesc);
            if (content.isBlank()) {
                content = title;
            }
            String date = normalizePubDate(firstTagText(item, "pubDate"));
            String website = cleanText(firstTagText(item, "source"));
            if (website.isBlank()) {
                website = extractWebsiteFromTitleOrUrl(title, link);
            }

            if (title.isBlank() && link.isBlank()) {
                continue;
            }
            Map<String, Object> ref = new LinkedHashMap<>();
            ref.put("title", title);
            ref.put("content", truncate(content, 400));
            ref.put("url", link);
            ref.put("date", date);
            ref.put("website", website);
            results.add(ref);
        }
        return results;
    }

    /** 将 recency 参数映射为 Google News 支持的 when 检索修饰符。 */
    private String appendRecencyFilter(String query, String recency) {
        if (recency == null || recency.isBlank()) {
            return query;
        }
        return switch (recency.trim().toLowerCase(Locale.ROOT)) {
            case "day", "1d" -> query + " when:1d";
            case "week", "7d" -> query + " when:7d";
            case "month", "30d" -> query + " when:30d";
            case "year", "1y" -> query + " when:1y";
            default -> query;
        };
    }

    /** 将 RFC-1123 风格的 RSS 发布时间格式化为 yyyy-MM-dd。 */
    private String normalizePubDate(String pubDate) {
        if (pubDate == null || pubDate.isBlank()) {
            return "";
        }
        try {
            ZonedDateTime parsed = ZonedDateTime.parse(pubDate.trim(), DateTimeFormatter.RFC_1123_DATE_TIME);
            return parsed.format(OUTPUT_DATE_FORMAT);
        } catch (Exception ignored) {
            return pubDate.trim();
        }
    }

    /** 从标题后缀或链接域名提取媒体站点名。 */
    private String extractWebsiteFromTitleOrUrl(String title, String url) {
        int dashIdx = title.lastIndexOf(" - ");
        if (dashIdx > 0 && dashIdx + 3 < title.length()) {
            return title.substring(dashIdx + 3).trim();
        }
        try {
            String host = URI.create(url).getHost();
            return host == null ? "" : host;
        } catch (Exception ignored) {
            return "";
        }
    }

    private String firstTagText(Element parent, String tagName) {
        NodeList nodes = parent.getElementsByTagName(tagName);
        if (nodes.getLength() == 0 || nodes.item(0) == null) {
            return "";
        }
        String text = nodes.item(0).getTextContent();
        return text == null ? "" : text;
    }

    private String cleanHtml(String html) {
        if (html == null || html.isBlank()) {
            return "";
        }
        String stripped = HTML_TAG_PATTERN.matcher(html).replaceAll(" ");
        stripped =
                stripped.replace("&nbsp;", " ")
                        .replace("&amp;", "&")
                        .replace("&quot;", "\"")
                        .replace("&lt;", "<")
                        .replace("&gt;", ">");
        return cleanText(stripped);
    }

    private String cleanText(String text) {
        if (text == null) {
            return "";
        }
        return WHITESPACE_PATTERN.matcher(text).replaceAll(" ").trim();
    }

    private String truncate(String text, int maxLen) {
        return text.length() <= maxLen ? text : text.substring(0, maxLen) + "...";
    }

    private int normalizeLimit(Integer limit) {
        if (limit == null || limit <= 0) {
            return DEFAULT_LIMIT;
        }
        return Math.min(limit, MAX_LIMIT);
    }

    private Map<String, Object> buildResponse(
            String query,
            String provider,
            boolean degraded,
            String message,
            List<Map<String, Object>> references) {
        Map<String, Object> payload = new LinkedHashMap<>();
        payload.put("query", query);
        payload.put("provider", provider);
        payload.put("degraded", degraded);
        if (message != null) {
            payload.put("message", message);
        }
        payload.put("total", references.size());
        payload.put("references", references);
        return payload;
    }
}
