package com.hzbank.risk.newsagent.service.ExternalCall.impl;

import cn.hutool.core.util.StrUtil;
import cn.hutool.http.HttpResponse;
import cn.hutool.http.HttpUtil;
import com.alibaba.fastjson2.JSONObject;
import com.hzbank.risk.newsagent.client.forest.imageparse.dto.AigcHeaders;
import com.hzbank.risk.newsagent.client.forest.imageparse.dto.Aigcs001Request;
import com.hzbank.risk.newsagent.client.forest.riskqa.dto.Aigcq006Inputs;
import com.hzbank.risk.newsagent.client.forest.riskqa.dto.Aigcq006Request;
import com.hzbank.risk.newsagent.enums.SystemErrorCodeEnum;
import com.hzbank.risk.newsagent.service.ExternalCall.RiskQaService;
import com.hzbank.risk.newsagent.util.CustomException;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import java.io.BufferedReader;
import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.net.HttpURLConnection;
import java.nio.charset.StandardCharsets;
import java.util.Collections;
import java.util.UUID;

/**
 * AIGC 风险问答编排服务实现。
 * <p>
 * 依次调用 AIGCS001（获取会话，普通 JSON）→ AIGCQ006（问答，SSE 长连接流式），
 * 任一步失败即抛出 {@link CustomException}，禁止静默降级；不落留痕。
 *
 * @author cbow
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class RiskQaServiceImpl implements RiskQaService {

    private static final String SYSTEM = "AIGC风险问答";
    private static final String SUCCESS_RESPONSE_CODE = "000000";
    /** AIGCS001 等普通 JSON 接口超时。 */
    private static final int TIMEOUT_MS = 30000;
    private static final String WORKFLOW_FINISHED_EVENT = "workflow_finished";

    /**
     * 渠道编码
     */
    @Value("${aigc.riskqa.channelCode:0280}")
    private String channelCode;

    /**
     * 场景编码
     */
    @Value("${aigc.riskqa.sceneCode:W0629}")
    private String sceneCode;

    /**
     * 问答模式
     */
    @Value("${aigc.riskqa.qaMode:智能模式}")
    private String qaMode;

    /**
     * 应用编号
     */
    @Value("${aigc.riskqa.appNo:1}")
    private String appNo;

    /**
     * 登录渠道
     */
    @Value("${aigc.riskqa.loginChannel:1}")
    private String loginChannel;

    /**
     * 用户 ID
     */
    @Value("${aigc.riskqa.userId:221588}")
    private String userId;

    /**
     * AIGC 中间站基础地址
     */
    @Value("${aigc.baseUrl:http://aigw.aims.hzb:9080}")
    private String baseUrl;

    /**
     * AIGCQ006 长连接总超时（毫秒），自请求发起算起，到点未收到 workflow_finished 即报错。
     * 与 MCP 服务侧 request-timeout / platform-data timeout（均 120s）保持同一口径：两分钟。
     */
    @Value("${aigc.riskqa.askTotalTimeoutMs:120000}")
    private long askTotalTimeoutMs;

    /**
     * AIGCQ006 长连接 socket 读超时（毫秒），兜底防止服务端不发数据导致永久阻塞
     */
    @Value("${aigc.riskqa.askReadTimeoutMs:60000}")
    private long askReadTimeoutMs;

    /**
     * 一步式风险问答：获取会话 → 问答。
     *
     * @param query  用户问题（必填）
     * @param token  登录 token（JWT），取自 OperBaseInfo
     * @param operNo 操作员编号，取自 OperBaseInfo
     * @return 问答结果文本
     * @throws CustomException 任一步骤网络异常或业务失败时抛出
     */
    @Override
    public String ask(String query, String token, String operNo) {
        if (StrUtil.isBlank(query)) {
            throw new CustomException(SystemErrorCodeEnum.GLOBAL_SYS_ERROR, "query不能为空");
        }
        log.info("[RiskQa] 开始风险问答 queryLength={}", query.length());

        long startMs = System.currentTimeMillis();
        try {
            // Step 1: 获取 sessionId
            String sessionId = doCreateSession(userId);
            log.info("[RiskQa] 获取会话成功 sessionId={}", sessionId);

            // Step 2: 风险问答（SSE 长连接）
            String result = doAsk(sessionId, query, token, operNo);
            log.info("[RiskQa] 问答完成 costMs={} resultLength={}",
                    System.currentTimeMillis() - startMs, result == null ? 0 : result.length());
            return result;
        } catch (CustomException e) {
            throw e;
        } catch (Exception e) {
            log.error("[RiskQa] 风险问答未预期异常", e);
            throw new CustomException(SystemErrorCodeEnum.GLOBAL_SYS_ERROR, e.getMessage());
        }
    }

    /**
     * 接口一：hutool JSON POST 获取 sessionId。
     */
    private String doCreateSession(String userId) {
        String journalNo = UUID.randomUUID().toString().replace("-", "");
        String sessionUrl = baseUrl + "/aigc/session/AIGCS001";
        log.info("[RiskQa] 调用获取会话 url={} transCode=AIGCS001 senderJournalNo={}", sessionUrl, journalNo);

        try {
            Aigcs001Request request = new Aigcs001Request();
            request.setHeaders(buildHeaders("AIGCS001", journalNo));
            Aigcs001Request.Body body = new Aigcs001Request.Body();
            body.setUserId(StrUtil.isBlank(userId) ? this.userId : userId);
            request.setBody(body);

            String requestBody = com.alibaba.fastjson2.JSON.toJSONString(request);

            HttpResponse response = HttpUtil.createPost(sessionUrl)
                    .header("Content-Type", "application/json")
                    .body(requestBody)
                    .timeout(TIMEOUT_MS)
                    .execute();

            String responseBody = response.body();
            log.info("[RiskQa] 获取会话响应 status={} body={}", response.getStatus(), responseBody);

            if (StrUtil.isBlank(responseBody)) {
                log.error("[RiskQa] 获取会话响应体为空 status={}", response.getStatus());
                throw new CustomException(SystemErrorCodeEnum.OTHER_SYSTEM_NON_RETURN_ERROR, SYSTEM);
            }
            JSONObject json = parseEnvelope(responseBody, "AIGCS001");
            JSONObject data = json.getJSONObject("data");
            String sessionId = data == null ? null : data.getString("sessionId");
            if (StrUtil.isBlank(sessionId)) {
                log.error("[RiskQa] 获取会话响应 data.sessionId 为空 body={}", responseBody);
                throw new CustomException(SystemErrorCodeEnum.OTHER_SYSTEM_NON_RETURN_ERROR, SYSTEM);
            }
            return sessionId;
        } catch (CustomException e) {
            throw e;
        } catch (Exception e) {
            log.error("[RiskQa] AIGCS001 hutool 调用异常", e);
            throw new CustomException(SystemErrorCodeEnum.OTHER_SYSTEM_NON_RETURN_ERROR, SYSTEM);
        }
    }

    /**
     * 接口二：AIGCQ006 风险问答，SSE 长连接流式读取，
     * 定位 event==workflow_finished 的事件并返回其 data.data.outputs.answer。
     * <p>
     * 用 JDK HttpURLConnection 直接持有 InputStream 逐块读流（hutool 的 execute+body 会一次性读完整个流，
     * 无法在中途按事件终止），总超时由主循环控制，socket 读超时作为兜底。
     */
    private String doAsk(String sessionId, String query, String token, String operNo) throws Exception {
        String journalNo = UUID.randomUUID().toString().replace("-", "");
        String askUrl = baseUrl + "/aigc/qa/AIGCQ006";
        log.info("[RiskQa] 调用风险问答(长连接) url={} transCode=AIGCQ006 senderJournalNo={} sessionId={}",
                askUrl, journalNo, sessionId);

        Aigcq006Request request = buildAskRequest(sessionId, query, token, operNo, journalNo);
        String requestBody = com.alibaba.fastjson2.JSON.toJSONString(request);

        HttpURLConnection connection = (HttpURLConnection) java.net.URI.create(askUrl).toURL().openConnection();
        connection.setRequestMethod("POST");
        connection.setDoOutput(true);
        connection.setConnectTimeout(TIMEOUT_MS);
        connection.setReadTimeout((int) Math.min(askReadTimeoutMs, Integer.MAX_VALUE));
        connection.setRequestProperty("Content-Type", "application/json;charset=UTF-8");
        connection.setRequestProperty("Accept", "text/event-stream");

        long startMs = System.currentTimeMillis();
        try {
            byte[] bodyBytes = requestBody.getBytes(StandardCharsets.UTF_8);
            connection.getOutputStream().write(bodyBytes);
            connection.getOutputStream().flush();

            int status = connection.getResponseCode();
            if (status != HttpURLConnection.HTTP_OK) {
                String errBody = readErrorStream(connection);
                log.error("[RiskQa] 风险问答 HTTP 非 200 status={} body={}", status, errBody);
                throw new CustomException(SystemErrorCodeEnum.OTHER_SYSTEM_NON_RETURN_ERROR, SYSTEM);
            }

            try (BufferedReader reader = new BufferedReader(
                    new InputStreamReader(connection.getInputStream(), StandardCharsets.UTF_8))) {
                StringBuilder eventBuf = new StringBuilder();
                String line;
                while ((line = reader.readLine()) != null) {
                    // 总超时检查：到点仍未收到 workflow_finished 即报错
                    if (System.currentTimeMillis() - startMs > askTotalTimeoutMs) {
                        log.error("[RiskQa] 风险问答等待超过总超时 {}ms 未收到 workflow_finished event", askTotalTimeoutMs);
                        throw new CustomException(SystemErrorCodeEnum.GLOBAL_SYS_ERROR, "风险问答等待超时");
                    }
                    if (line.isEmpty()) {
                        if (!eventBuf.isEmpty()) {
                            String answer = processSseEvent(eventBuf.toString(), startMs);
                            if (answer != null) {
                                return answer;
                            }
                            eventBuf.setLength(0);
                        }
                        continue;
                    }
                    // SSE 规范：一个事件内允许多行 data: 字段，需拼接
                    if (line.startsWith("data:")) {
                        eventBuf.append(line.substring(5).trim()).append('\n');
                    }
                    // 其余字段（event:/id:/retry: 及注释行）本接口信封已含全部信息，忽略
                }
            }

            // 流结束仍未出现 workflow_finished（末尾空行触发的事件也在此前处理过）
            log.error("[RiskQa] SSE 流已结束但未收到 workflow_finished event costMs={}", System.currentTimeMillis() - startMs);
            throw new CustomException(SystemErrorCodeEnum.OTHER_SYSTEM_NON_RETURN_ERROR, SYSTEM);
        } finally {
            connection.disconnect();
        }
    }

    /**
     * 处理单条完整 SSE 事件的 data 内容：解析信封、校验成败、匹配 workflow_finished 取 answer。
     *
     * @return 命中 workflow_finished 且 answer 非空时返回答案；否则返回 null 继续读流
     */
    private String processSseEvent(String eventData, long startMs) {
        String payload = eventData.trim();
        if (StrUtil.isBlank(payload)) {
            return null;
        }
        // 样例首尾可能带引号包裹，容错去除
        if (payload.length() >= 2 && payload.startsWith("\"") && payload.endsWith("\"")) {
            payload = payload.substring(1, payload.length() - 1);
        }
        JSONObject json;
        try {
            json = JSONObject.parseObject(payload);
        } catch (Exception e) {
            log.debug("[RiskQa] 跳过非 JSON 的 SSE 数据 data={}", truncate(payload, 500));
            return null;
        }
        if (json == null) {
            return null;
        }
        checkEnvelope(json);

        JSONObject outerData = json.getJSONObject("data");
        if (outerData == null) {
            return null;
        }
        String event = outerData.getString("event");
        log.debug("[RiskQa] SSE event={} elapsedMs={}", event, System.currentTimeMillis() - startMs);

        if (!WORKFLOW_FINISHED_EVENT.equals(event)) {
            return null;
        }
        JSONObject innerData = outerData.getJSONObject("data");
        JSONObject outputs = innerData == null ? null : innerData.getJSONObject("outputs");
        String answer = outputs == null ? null : outputs.getString("answer");
        if (StrUtil.isBlank(answer)) {
            log.error("[RiskQa] workflow_finished 事件 data.data.outputs.answer 为空 data={}",
                    truncate(innerData == null ? null : innerData.toJSONString(), 1000));
            throw new CustomException(SystemErrorCodeEnum.OTHER_SYSTEM_NON_RETURN_ERROR, SYSTEM);
        }
        return answer;
    }

    /**
     * 读取错误流内容（截断保护），用于日志。
     */
    private String readErrorStream(HttpURLConnection connection) {
        InputStream err = connection.getErrorStream();
        if (err == null) {
            return "";
        }
        try (ByteArrayOutputStream out = new ByteArrayOutputStream()) {
            byte[] buf = new byte[4096];
            int n;
            int total = 0;
            while ((n = err.read(buf)) != -1 && total < 8192) {
                out.write(buf, 0, n);
                total += n;
            }
            return new String(out.toByteArray(), StandardCharsets.UTF_8);
        } catch (Exception e) {
            return "read error stream failed: " + e.getMessage();
        }
    }

    /**
     * 校验 SSE 单条事件信封：success==true + responseCode=="000000"，否则抛异常。
     */
    private void checkEnvelope(JSONObject json) {
        boolean success = Boolean.TRUE.equals(json.getBoolean("success"));
        String responseCode = json.getString("responseCode");
        if (!success || !SUCCESS_RESPONSE_CODE.equals(responseCode)) {
            String responseMsg = json.getString("responseMsg");
            log.error("[RiskQa] AIGCQ006 事件业务失败 success={} responseCode={} responseMsg={}",
                    success, responseCode, responseMsg);
            throw new CustomException(SystemErrorCodeEnum.OTHER_SYSTEM_ERROR,
                    SYSTEM, responseCode, responseMsg == null ? "" : responseMsg);
        }
    }

    /**
     * 校验响应信封：success==true + responseCode=="000000"，否则抛异常。
     *
     * @return 解析后的 JSONObject（供调用方提取 data 字段）
     */
    private JSONObject parseEnvelope(String responseBody, String transCode) {
        JSONObject json;
        try {
            json = JSONObject.parseObject(responseBody);
        } catch (Exception e) {
            log.error("[RiskQa] {} 响应体非合法 JSON body={}", transCode, responseBody, e);
            throw new CustomException(SystemErrorCodeEnum.OTHER_SYSTEM_NON_RETURN_ERROR, SYSTEM);
        }
        if (json == null) {
            log.error("[RiskQa] {} 响应体解析为 null body={}", transCode, responseBody);
            throw new CustomException(SystemErrorCodeEnum.OTHER_SYSTEM_NON_RETURN_ERROR, SYSTEM);
        }

        boolean success = Boolean.TRUE.equals(json.getBoolean("success"));
        String responseCode = json.getString("responseCode");
        if (!success || !SUCCESS_RESPONSE_CODE.equals(responseCode)) {
            String responseMsg = json.getString("responseMsg");
            log.error("[RiskQa] {} 业务失败 success={} responseCode={} responseMsg={}",
                    transCode, success, responseCode, responseMsg);
            throw new CustomException(SystemErrorCodeEnum.OTHER_SYSTEM_ERROR,
                    SYSTEM, responseCode, responseMsg == null ? "" : responseMsg);
        }
        return json;
    }

    private static String truncate(String s, int maxLen) {
        if (s == null) {
            return null;
        }
        return s.length() <= maxLen ? s : s.substring(0, maxLen);
    }

    /**
     * 构建通用 AigcHeaders。
     */
    private AigcHeaders buildHeaders(String transCode, String journalNo) {
        AigcHeaders headers = new AigcHeaders();
        headers.setChannelCode(channelCode);
        headers.setSceneCode(sceneCode);
        headers.setTransCode(transCode);
        headers.setSenderJournalNo(journalNo);
        return headers;
    }

    /**
     * 构建 AIGCQ006 请求体。
     */
    private Aigcq006Request buildAskRequest(String sessionId, String query,
                                             String token, String operNo, String journalNo) {
        Aigcq006Request request = new Aigcq006Request();
        request.setHeaders(buildHeaders("AIGCQ006", journalNo));

        Aigcq006Inputs inputs = new Aigcq006Inputs();
        inputs.setQaMode(qaMode);
        inputs.setToken(token);
        inputs.setAppNo(appNo);
        inputs.setOperNo(operNo);
        inputs.setLoginChannel(loginChannel);
        inputs.setCdIds(Collections.emptyList());

        Aigcq006Request.Body body = new Aigcq006Request.Body();
        body.setUserId(this.userId);
        body.setSessionId(sessionId);
        body.setQuery(query);
        body.setInputs(inputs);
        request.setBody(body);
        return request;
    }
}
