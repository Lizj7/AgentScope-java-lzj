package com.hzbank.risk.mcp;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.hzbank.risk.mcp.common.constant.ErrorMessages;
import com.hzbank.risk.mcp.common.constant.HttpLimits;
import com.hzbank.risk.mcp.common.exception.DataQueryUnavailableException;

import lombok.extern.slf4j.Slf4j;

import org.springframework.core.ParameterizedTypeReference;
import org.springframework.http.MediaType;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;
import org.springframework.web.client.RestClientResponseException;

import java.util.Map;
import java.util.function.Supplier;

/**
 * Thread-safe HTTP adapter. No data source, repositories, or business computation are loaded here.
 */
@Slf4j
@lombok.RequiredArgsConstructor
public final class PlatformDataClient {

    private static final ParameterizedTypeReference<Map<String, Object>> RESULT =
            new ParameterizedTypeReference<>() {};

    private final RestClient client;

    /** 日志序列化专用，独立于业务 ObjectMapper，避免共享配置影响。 */
    private static final ObjectMapper LOG_MAPPER = new ObjectMapper();

    /** 处理 checkAvailability 对应的业务逻辑。 */
    public void checkAvailability() {
        Map<String, Object> result =
                request(() -> client.get().uri("/internal/v1/data/health").retrieve().body(RESULT));
        if (!"ok".equals(result.get("status"))) {
            throw new DataQueryUnavailableException(ErrorMessages.PLATFORM_DATA_API_UNAVAILABLE);
        }
    }

    /**
     * 百度千帆AI智能搜索
     * <p>
     * 通过 query 全网召回相关网页。
     *
     * @param body 完整请求体（含准入约定字段与业务参数 params）
     */
    public Map<String, Object> bdSearch(Map<String, Object> body) {
        return post("whiteList/mcp/bdSearch/search", body);
    }

    /**
     * 关联图谱查询
     * <p>
     * 传入中心客户号，返回所有相关联的关联企业及个人数据（全部关系类型）。
     * 层级、最小股权比例、是否剔除行外客户等参数由后端统一填充固定值，不对外暴露。
     *
     * @param objId 查询客户号（中心客户），必传
     * @param sessionId 智能体会话ID，用于调用留痕溯源；可空
     */
    public Map<String, Object> queryRelaData(String objId, String sessionId) {
        Map<String, Object> body = new java.util.LinkedHashMap<>();
        body.put("objId", objId);
        putSessionId(body, sessionId);
        return post("whiteList/mcp/relaAtlas/queryRelaData", body);
    }

    /**
     * 客户舆情排查宽表 - 按行业检索词模糊匹配查询客户
     * <p>
     * 根据传入的行业检索词，对 industry_agg 字段做 LIKE 模糊匹配，返回去重后的客户号、客户名称与行业集合（industryAgg）。
     *
     * @param keyword 行业检索词，必传
     * @param sessionId 智能体会话ID，用于调用留痕溯源；可空
     */
    public Map<String, Object> searchRiskProfileByIndustry(String keyword, String sessionId) {
        Map<String, Object> body = new java.util.LinkedHashMap<>();
        body.put("keyword", keyword);
        putSessionId(body, sessionId);
        return post("whiteList/mcp/riskProfile/searchByIndustry", body);
    }

    /**
     * 客户舆情排查宽表 - 按客户号查询客户相关信息
     * <p>
     * 根据传入的客户号，返回该客户的各币种敞口金额，以及行业、机构、团队、业务品种、
     * 用信余额、条线、担保方式（每个币种一条记录）。
     *
     * @param custNo 行内客户号，必传
     * @param sessionId 智能体会话ID，用于调用留痕溯源；可空
     */
    public Map<String, Object> queryCustInfoByCustNo(String custNo, String sessionId) {
        Map<String, Object> body = new java.util.LinkedHashMap<>();
        body.put("custNo", custNo);
        putSessionId(body, sessionId);
        return post("whiteList/mcp/riskProfile/queryCustInfoByCustNo", body);
    }

    /**
     * 客户舆情排查宽表 - 按客户号集合批量查询客户相关信息
     * <p>
     * 自动去重并按 custNo 升序返回全部命中记录及未命中客户号清单，避免逐条循环点查。
     *
     * @param custNos 行内客户号列表，至少包含一个非空客户号
     * @param sessionId 智能体会话ID，用于调用留痕溯源；可空
     */
    public Map<String, Object> batchQueryCustInfoByCustNos(
            java.util.List<String> custNos, String sessionId) {
        Map<String, Object> body = new java.util.LinkedHashMap<>();
        body.put("custNos", custNos);
        putSessionId(body, sessionId);
        return post("whiteList/mcp/riskProfile/batchQueryCustInfoByCustNos", body);
    }

    /**
     * 客户上下游关系 - 按客户号列表批量查询上下游关系记录
     * <p>
     * 根据传入的行内客户号列表，返回 bsg_news_cust_updown_relation 表中匹配的全部记录
     * （含占比、上下游方向及中文描述）。
     *
     * @param custNos 行内客户号列表，至少一个非空元素
     * @param sessionId 智能体会话ID，用于调用留痕溯源；可空
     */
    public Map<String, Object> queryNewsCustUpdownRelations(
            java.util.List<String> custNos, String sessionId) {
        Map<String, Object> body = new java.util.LinkedHashMap<>();
        body.put("custNos", custNos);
        putSessionId(body, sessionId);
        return post("whiteList/mcp/newsCustUpdown/queryByCustNos", body);
    }

    /**
     * 客户名模糊搜索，返回匹配的客户号及基本信息
     * <p>
     * custType 固定不传，由远端按全部客户类型匹配。
     *
     * @param keyword 客户名称关键字，必传
     * @param sessionId 智能体会话ID，用于调用留痕溯源；可空
     */
    public Map<String, Object> searchCustomer(String keyword, String sessionId) {
        Map<String, Object> body = new java.util.LinkedHashMap<>();
        body.put("keyword", keyword);
        putSessionId(body, sessionId);
        return post("whiteList/mcp/customer/searchCust", body);
    }

    /**
     * AIGC 风险问答：一步式获取会话并问答，返回答案文本
     * <p>
     * 注意：上游 AIGCQ006 为 SSE 长连接流式，单次耗时最长可达 2 分钟，依赖客户端读超时兜底。
     *
     * @param query 用户问题，必传
     * @param sessionId 智能体会话ID，用于调用留痕溯源；可空
     */
    public Map<String, Object> riskQaAsk(String query, String sessionId) {
        Map<String, Object> body = new java.util.LinkedHashMap<>();
        body.put("query", query);
        putSessionId(body, sessionId);
        return post("whiteList/mcp/riskQa/ask", body);
    }

    /**
     * AIGC 图像识别：Base64 图片解码后执行 AIGC 识别，返回识别文本
     * <p>
     * 注意：上游 ImageParseService 依次调用 AIGCQ009（上传）→ AIGCS001（获取会话）→ AIGCQ005（识别），
     * 单次耗时最长可达 30 秒，依赖客户端读超时兜底。
     *
     * @param body 完整请求体（含 fileBase64 与可选 sessionId）
     */
    public Map<String, Object> imageParseRecognize(Map<String, Object> body) {
        return post("whiteList/mcp/imageParse/recognize", body);
    }

    /** 仅当 sessionId 非空白时写入请求体，供平台侧留痕切面提取。 */
    private static void putSessionId(Map<String, Object> body, String sessionId) {
        if (sessionId != null && !sessionId.isBlank()) {
            body.put("sessionId", sessionId);
        }
    }

    /**
     * 外网免 Key 公开联网检索（本地/外网回归测试专用）
     */
    public Map<String, Object> extWebSearch(
            String query, String recency, Integer limit, String sessionId) {
        Map<String, Object> body = new java.util.LinkedHashMap<>();
        body.put("query", query);
        if (recency != null && !recency.isBlank()) {
            body.put("recency", recency);
        }
        if (limit != null && limit > 0) {
            body.put("limit", limit);
        }
        putSessionId(body, sessionId);
        return post("whiteList/mcp/ext/webSearch", body);
    }

    /**
     * 基于本地 TiDB 宽表按客户名模糊查号（本地/外网回归测试专用）
     */
    public Map<String, Object> extSearchCustomerByName(String keyword, String sessionId) {
        Map<String, Object> body = new java.util.LinkedHashMap<>();
        body.put("keyword", keyword);
        putSessionId(body, sessionId);
        return post("whiteList/mcp/ext/searchCustByName", body);
    }

    /**
     * 保存数据：落库一条舆情排查分析报表，并随其携带的客户名单一并落排查名单表
     * <p>
     * 透传与平台侧 NewsPatrolReportCreateRequest 同构的请求体（camelCase key，含 customers 列表）。
     *
     * @param body 完整请求体（报表字段 + customers 明细）
     */
    public Map<String, Object> newsSaveData(Map<String, Object> body) {
        return post("whiteList/mcp/riskPatrol/newsSaveData", body);
    }

    /**
     * 通用 POST 查询方法（直接透传请求体）
     */
    private Map<String, Object> post(String path, Map<String, Object> body) {
        long start = System.currentTimeMillis();
        try {
            Map<String, Object> result = client.post()
                    .uri("/" + path)
                    .contentType(MediaType.APPLICATION_JSON)
                    .body(body)
                    .retrieve()
                    .body(Map.class);
            // 全量记录写操作链路的请求与响应，用于定位"工具返回成功但表中无数据"类问题。
            log.info("[platformApi] {} 完成 cost={}ms request={} response={}",
                    path, System.currentTimeMillis() - start, safeJson(body), safeJson(result));
            return result;
        } catch (RestClientResponseException e) {
            log.error(
                    "[platformApi] {} HTTP 错误 status={} body={} request={}",
                    path, e.getStatusCode().value(), e.getResponseBodyAsString(), safeJson(body), e);
            throw e;
        } catch (Exception e) {
            log.error("[platformApi] {} 调用异常 cost={}ms request={}",
                    path, System.currentTimeMillis() - start, safeJson(body), e);
            throw new IllegalStateException("平台 API 调用失败: " + path, e);
        }
    }

    /** 日志用 JSON 序列化；失败时降级为 toString，避免日志本身抛异常。 */
    private static String safeJson(Object value) {
        try {
            return LOG_MAPPER.writeValueAsString(value);
        } catch (Exception e) {
            return String.valueOf(value);
        }
    }

    /** 处理 request 对应的业务逻辑。 */
    private Map<String, Object> request(Supplier<Map<String, Object>> request) {
        try {
            Map<String, Object> result = request.get();
            if (result == null) {
                throw new DataQueryUnavailableException(
                        ErrorMessages.PLATFORM_DATA_API_RETURNED_AN_EMPTY_RESPONSE);
            }
            return result;
        } catch (RestClientResponseException exception) {
            if (exception.getStatusCode().value() == HttpLimits.UNPROCESSABLE_STATUS) {
                throw new IllegalArgumentException(ErrorMessages.INVALID_DATA_QUERY_PARAMETERS);
            }
            // Neither upstream bodies nor HTTP exception messages belong in tool results or logs.
            throw new DataQueryUnavailableException(ErrorMessages.PLATFORM_DATA_API_REQUEST_FAILED);
        } catch (RestClientException exception) {
            throw new DataQueryUnavailableException(ErrorMessages.PLATFORM_DATA_API_UNAVAILABLE);
        }
    }
}
