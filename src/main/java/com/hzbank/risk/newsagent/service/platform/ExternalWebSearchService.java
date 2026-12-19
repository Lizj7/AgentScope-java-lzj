package com.hzbank.risk.newsagent.service.platform;

import com.hzbank.risk.newsagent.dto.tripartite.bdsearch.BdSearchMessage;
import com.hzbank.risk.newsagent.dto.tripartite.bdsearch.BdSearchParams;
import com.hzbank.risk.newsagent.dto.tripartite.bdsearch.BdSearchReference;
import com.hzbank.risk.newsagent.dto.tripartite.bdsearch.BdSearchRequestBody;
import com.hzbank.risk.newsagent.dto.tripartite.bdsearch.BdSearchResourceTypeFilter;
import com.hzbank.risk.newsagent.dto.tripartite.bdsearch.BdSearchReturnObject;
import com.hzbank.risk.newsagent.service.common.persistent.BdSearchService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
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
import java.time.LocalDateTime;
import java.time.ZonedDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;
import java.util.regex.Pattern;

/**
 * 联网检索服务：优先走行内可达的百度千帆 AI 智能搜索网关（{@link BdSearchService}），
 * 网关不可用或无结果时降级至 Google News / Bing Web 公开 RSS（仅本地/外网回归可用），
 * 全部不可用时返回带 {@code degraded=true} 标记的空结果，避免中断智能体执行链路。
 */
@Slf4j
@Service
@RequiredArgsConstructor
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
    private static final DateTimeFormatter REQ_DATE_FMT =
            DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");

    /** 百度千帆固定产品编号与角色。 */
    private static final String BD_PRODUCT_NO = "publicBdSearch";
    private static final String BD_ROLE_USER = "user";

    private final BdSearchService bdSearchService;

    @Value("${baidu-search.actual-app-name:}")
    private String bdActualAppName;

    @Value("${baidu-search.app-id:}")
    private String bdAppId;

    @Value("${baidu-search.biz-type:}")
    private String bdBizType;

    @Value("${baidu-search.depart:}")
    private String bdDepart;

    @Value("${baidu-search.scene:}")
    private String bdScene;

    @Value("${platform.local-mcp-fallback:false}")
    private boolean localMcpFallback;

    private final HttpClient httpClient =
            HttpClient.newBuilder()
                    .connectTimeout(REQUEST_TIMEOUT)
                    .followRedirects(HttpClient.Redirect.NORMAL)
                    .build();

    /**
     * 执行联网检索，返回与舆情/通用 SKILL 兼容的 {@code references[]} 结构。
     *
     * <p>优先调用行内百度千帆 AI 智能搜索网关；网关未配置准入凭证、调用失败或无召回时，
     * 降级至 Google News 中文 RSS → Bing Web RSS；全部不可用时安全降级返回空列表。
     *
     * @param query   检索关键词
     * @param recency 可选时效过滤（day/week/month/year，映射至百度 searchRecencyFilter）
     * @param limit   返回条数上限（默认 8，最大 15）
     * @return 结构化检索结果，含 {@code query}、{@code provider}、{@code degraded}、{@code references}
     */
    public Map<String, Object> searchWeb(String query, String recency, Integer limit) {
        String trimmedQuery = query == null ? "" : query.trim();
        int maxItems = normalizeLimit(limit);
        if (trimmedQuery.isBlank()) {
            return buildResponse(trimmedQuery, "none", true, "检索关键词为空", List.of());
        }

        // 1. 优先走行内百度千帆 AI 智能搜索网关（行内可达，不依赖公网出口）
        List<Map<String, Object>> refs = searchViaBaiduQianfan(trimmedQuery, recency, maxItems);
        if (!refs.isEmpty()) {
            return buildResponse(trimmedQuery, "baidu_qianfan", false, null, refs);
        }

        // 2. 降级至 Google News 中文 RSS（适合新闻/舆情核验及热点事件检索）
        String newsQuery = appendRecencyFilter(trimmedQuery, recency);
        String googleNewsUrl =
                "https://news.google.com/rss/search?q="
                        + URLEncoder.encode(newsQuery, StandardCharsets.UTF_8)
                        + "&hl=zh-CN&gl=CN&ceid=CN:zh-Hans";
        refs = fetchRssReferences(googleNewsUrl, maxItems, "google_news_rss");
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

        // 3. 再降级至 Bing Web RSS（补充常规网页问答场景）
        String bingUrl =
                "https://www.bing.com/search?q="
                        + URLEncoder.encode(trimmedQuery, StandardCharsets.UTF_8)
                        + "&format=rss&setlang=zh-CN";
        refs = fetchRssReferences(bingUrl, maxItems, "bing_web_rss");
        if (!refs.isEmpty()) {
            return buildResponse(trimmedQuery, "bing_web_rss", false, null, refs);
        }

        // 4. 全部源均无有效结果或网络受限：安全降级，返回空列表供智能体按规则标记“存疑/未找到来源”
        return buildResponse(
                trimmedQuery,
                "degraded",
                true,
                "联网搜索暂未召回有效网页结果，已降级返回空列表",
                List.of());
    }

    /**
     * 调用行内百度千帆 AI 智能搜索网关并转换为标准化引用列表。
     *
     * <p>未配置准入凭证（actual-app-name/app-id/biz-type/depart/scene 任一缺失）时直接跳过，
     * 由上层降级至公开 RSS；调用异常同样吞掉返回空列表，保证主链路不被打断。
     */
    private List<Map<String, Object>> searchViaBaiduQianfan(String query, String recency, int maxItems) {
        if (localMcpFallback) {
            log.info("[ext-web-search] local-mcp-fallback 已启用，跳过行内百度千帆网关，直接降级至公开 RSS");
            return List.of();
        }
        if (!isBaiduConfigured()) {
            log.info("[ext-web-search] 百度千帆准入凭证未配置，跳过行内网关检索，降级至公开 RSS");
            return List.of();
        }
        try {
            BdSearchMessage message = BdSearchMessage.builder().role(BD_ROLE_USER).content(query).build();
            BdSearchParams params =
                    BdSearchParams.builder()
                            .messages(List.of(message))
                            .resourceTypeFilter(
                                    List.of(
                                            BdSearchResourceTypeFilter.builder()
                                                    .type("web")
                                                    .topK(maxItems)
                                                    .build()))
                            .searchRecencyFilter(mapRecencyToBaidu(recency))
                            .build();
            BdSearchRequestBody body =
                    BdSearchRequestBody.builder()
                            .useOriginalMsg(false)
                            .actualAppName(bdActualAppName)
                            .appId(bdAppId)
                            .bizFlowNo(UUID.randomUUID().toString().replace("-", ""))
                            .bizType(bdBizType)
                            .depart(bdDepart)
                            .params(params)
                            .productNo(BD_PRODUCT_NO)
                            .reqFlowNo(UUID.randomUUID().toString().replace("-", ""))
                            .requestDate(LocalDateTime.now().format(REQ_DATE_FMT))
                            .scene(bdScene)
                            .useCache(true)
                            .userId("supervisor-websearch")
                            .build();

            BdSearchReturnObject result = bdSearchService.search(body);
            List<BdSearchReference> references =
                    result == null || result.getReferences() == null
                            ? List.of()
                            : result.getReferences();
            List<Map<String, Object>> refs = new ArrayList<>(Math.min(references.size(), maxItems));
            for (BdSearchReference ref : references) {
                if (refs.size() >= maxItems) {
                    break;
                }
                String title = cleanText(ref.getTitle());
                String url = cleanText(ref.getUrl());
                String content = cleanText(ref.getContent());
                if (title.isBlank() && url.isBlank() && content.isBlank()) {
                    continue;
                }
                Map<String, Object> item = new LinkedHashMap<>();
                item.put("title", title);
                item.put("content", truncate(content, 400));
                item.put("url", url);
                item.put("date", normalizeBaiduDate(ref.getDate()));
                item.put("website", firstNonBlank(cleanText(ref.getWebsite()), cleanText(ref.getWebAnchor())));
                refs.add(item);
            }
            log.info(
                    "[ext-web-search] 百度千帆检索 query={} recency={} 命中={}",
                    query,
                    recency,
                    refs.size());
            return refs;
        } catch (Exception e) {
            log.warn("[ext-web-search] 百度千帆网关检索失败，降级至公开 RSS: {}", e.getMessage());
            return List.of();
        }
    }

    /** 判断百度千帆准入约定字段是否已全部配置。 */
    private boolean isBaiduConfigured() {
        return !bdActualAppName.isBlank()
                && !bdAppId.isBlank()
                && !bdBizType.isBlank()
                && !bdDepart.isBlank()
                && !bdScene.isBlank();
    }

    /** 将工具侧 recency 值映射为百度千帆 searchRecencyFilter 枚举（week/month/semiyear/year）。 */
    private String mapRecencyToBaidu(String recency) {
        if (recency == null || recency.isBlank()) {
            return null;
        }
        return switch (recency.trim().toLowerCase(Locale.ROOT)) {
            case "day", "1d" -> null; // 百度不支持天级，不过滤以保证召回
            case "week", "7d" -> "week";
            case "month", "30d" -> "month";
            case "year", "1y" -> "year";
            default -> null;
        };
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

    /** 归一化百度千帆返回的网页日期：能解析则转 yyyy-MM-dd，否则原样保留。 */
    private String normalizeBaiduDate(String date) {
        if (date == null || date.isBlank()) {
            return "";
        }
        String trimmed = date.trim();
        try {
            return LocalDateTime.parse(trimmed, DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss"))
                    .toLocalDate()
                    .format(OUTPUT_DATE_FORMAT);
        } catch (Exception ignored) {
            // 兼容纯日期等其它格式，截取前 10 位作为兜底
            return trimmed.length() >= 10 ? trimmed.substring(0, 10) : trimmed;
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

    private String firstNonBlank(String... values) {
        for (String v : values) {
            if (v != null && !v.isBlank()) {
                return v;
            }
        }
        return "";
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
