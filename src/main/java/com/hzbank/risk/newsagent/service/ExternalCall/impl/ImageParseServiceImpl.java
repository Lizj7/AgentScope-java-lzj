package com.hzbank.risk.newsagent.service.ExternalCall.impl;

import cn.hutool.core.util.StrUtil;
import cn.hutool.http.HttpResponse;
import cn.hutool.http.HttpUtil;
import com.alibaba.fastjson2.JSONObject;
import com.hzbank.risk.newsagent.client.forest.imageparse.dto.AigcHeaders;
import com.hzbank.risk.newsagent.client.forest.imageparse.dto.Aigcq005FileItem;
import com.hzbank.risk.newsagent.client.forest.imageparse.dto.Aigcq005Inputs;
import com.hzbank.risk.newsagent.client.forest.imageparse.dto.Aigcq005Request;
import com.hzbank.risk.newsagent.client.forest.imageparse.dto.Aigcs001Request;
import com.hzbank.risk.newsagent.entity.externalCall.RecognizeResult;
import com.hzbank.risk.newsagent.entity.platform.JngAigcImageParseLogEntity;
import com.hzbank.risk.newsagent.enums.SystemErrorCodeEnum;
import com.hzbank.risk.newsagent.repository.platform.JngAigcImageParseLogRepository;
import com.hzbank.risk.newsagent.service.ExternalCall.ImageParseService;
import com.hzbank.risk.newsagent.util.CustomException;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;
import java.util.Collections;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/**
 * 图像输入解析编排服务实现。
 * <p>
 * 依次调用 AIGCQ009（上传）→ AIGCS001（获取会话）→ AIGCQ005（识别），
 * 全部使用 hutool HTTP 客户端，任一步失败即抛出 {@link CustomException}，禁止静默降级。
 *
 * @author cbow
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class ImageParseServiceImpl implements ImageParseService {

    private static final String SYSTEM = "AIGC图像解析";
    private static final String SUCCESS_RESPONSE_CODE = "000000";
    private static final int TIMEOUT_MS = 30000;
    /** error_message 列长上限（varchar(2000)）。 */
    private static final int ERROR_MESSAGE_MAX_LEN = 2000;

    private final JngAigcImageParseLogRepository jngAigcImageParseLogRepRuntimeExeository;

    /**
     * 渠道编码
     */
    @Value("${aigc.imageparse.channelCode:0285}")
    private String channelCode;

    /**
     * 场景编码
     */
    @Value("${aigc.imageparse.sceneCode:W0584}")
    private String sceneCode;

    /**
     * 用户 ID
     */
    @Value("${aigc.imageparse.userId:221588}")
    private String userId;

    /**
     * 识别提示词
     */
    @Value("${aigc.imageparse.prompt:识别图中文本并输出 不输出多余解释}")
    private String prompt;

    /**
     * 模型名称
     */
    @Value("${aigc.imageparse.modelName:Qwen3.8-27B}")
    private String modelName;

    /**
     * AIGC 中间站基础地址
     */
    @Value("${aigc.baseUrl:http://aigw.aims.hzb:9080}")
    private String baseUrl;

    /**
     * 一步式图像识别：上传 → 获取会话 → 识别。
     * <p>
     * 无论成功或失败均向 {@code jng_aigc_image_parse_log} 落一条留痕；留痕写库失败仅记 error 日志，不阻断主流程；
     * 主流程异常（{@link CustomException}）原样 rethrow，保持既有对外错误语义不变。
     *
     * @param imageBytes     图像字节内容
     * @param fileName       文件名（含扩展名）
     * @param conversationId 会话id
     * @param operNo         操作员编号
     * @param nodeNo         机构编号
     * @return 识别结果文本
     * @throws CustomException 任一步骤网络异常或业务失败时抛出
     */
    @Override
    public String recognize(byte[] imageBytes, String fileName, String conversationId,
                            String operNo, String nodeNo) {
        return recognizeWithLogId(imageBytes, fileName, conversationId, operNo, nodeNo).getResult();
    }

    /**
     * 一步式图像识别（同 recognize），额外返回 jng_aigc_image_parse_log 自增主键 id，
     * 供调用方在 createSession 完成后回填 agent_session_id / file_path。
     * <p>
     * 无论成功或失败均向 {@code jng_aigc_image_parse_log} 落一条留痕；留痕写库失败仅记 error 日志，不阻断主流程；
     * 主流程异常（{@link CustomException}）原样 rethrow。
     *
     * @return RecognizeResult(result, logId)
     * @throws CustomException 任一步骤网络异常或业务失败时抛出
     */
    @Override
    public RecognizeResult recognizeWithLogId(byte[] imageBytes, String fileName, String agentSessionId,
                                              String operNo, String nodeNo) {
        if (imageBytes == null || imageBytes.length == 0) {
            throw new CustomException(SystemErrorCodeEnum.FILE_IS_NULL);
        }
        log.info("[ImageParse] 开始图像识别 fileName={}", fileName);

        long startMs = System.currentTimeMillis();
        JngAigcImageParseLogEntity logEntity = buildBaseLogEntity(fileName, imageBytes.length, agentSessionId, operNo, nodeNo);
        boolean success = false;
        String insideUrl = null;
        String sessionId = null;
        String result = null;
        try {
            // Step 1: 上传图像，拿 insideUrl
            insideUrl = doUpload(imageBytes, fileName, agentSessionId);
            logEntity.setInsideUrl(insideUrl);
            log.info("[ImageParse] 上传成功 insideUrl={}", insideUrl);

            // Step 2: 获取 sessionId
            sessionId = doCreateSession();
            logEntity.setSessionId(sessionId);
            log.info("[ImageParse] 获取会话成功 sessionId={}", sessionId);

            // Step 3: 图像识别
            result = doRecognize(insideUrl, sessionId);
            logEntity.setResultText(result);
            log.info("[ImageParse] 识别完成 fileName={} resultLength={}", fileName,
                    result == null ? 0 : result.length());
            success = true;
        } catch (Exception e) {
            log.error("[ImageParse] 图像识别未预期异常 fileName={}", fileName, e);
            logEntity.setExecutionStatus("failed");
            logEntity.setErrorMessage(truncate(e.getMessage(), ERROR_MESSAGE_MAX_LEN));
            throw new CustomException(SystemErrorCodeEnum.GLOBAL_SYS_ERROR, e.getMessage());
        } finally {
            if (success) {
                logEntity.setExecutionStatus("success");
            }
            Long logId = saveLogAndGetId(logEntity, startMs);
            return new RecognizeResult(result, logId);
        }
    }

    /**
     * 构建留痕实体公共字段（不含执行结果），供成功/失败两条路径共用。
     */
    private JngAigcImageParseLogEntity buildBaseLogEntity(String fileName, int fileSize, String conversationId,
                                                          String operNo, String nodeNo) {
        JngAigcImageParseLogEntity entity = new JngAigcImageParseLogEntity();
        entity.setConversationId(conversationId);
        entity.setFileName(fileName);
        entity.setFileSize((long) fileSize);
        entity.setModelName(modelName);
        entity.setPrompt(prompt);
        entity.setOperNo(operNo);
        entity.setNodeNo(nodeNo);
        entity.setCreatedAt(LocalDateTime.now());
        return entity;
    }

    /**
     * 静默保存留痕：写库失败仅记 error 日志，绝不向上抛，避免影响主流程结果/异常。
     */
    private void saveLogQuietly(JngAigcImageParseLogEntity logEntity, long startMs) {
        saveLogAndGetId(logEntity, startMs);
    }

    /**
     * 保存留痕并返回自增主键 id；写库失败返回 null（不阻断主流程）。
     */
    private Long saveLogAndGetId(JngAigcImageParseLogEntity logEntity, long startMs) {
        logEntity.setCostMs(System.currentTimeMillis() - startMs);
        try {
            jngAigcImageParseLogRepRuntimeExeository.save(logEntity);
            return logEntity.getId();
        } catch (Exception e) {
            log.error("[ImageParse] 留痕写入 jng_aigc_image_parse_log 失败 fileName={}", logEntity.getFileName(), e);
            return null;
        }
    }

    private static String truncate(String s, int maxLen) {
        if (s == null) {
            return null;
        }
        return s.length() <= maxLen ? s : s.substring(0, maxLen);
    }

    /**
     * 接口一：hutool multipart 上传图像，返回内网浏览地址。
     */
    private String doUpload(byte[] fileBytes, String fileName, String journalNo) {
        journalNo = StrUtil.isBlank(journalNo) ? UUID.randomUUID().toString().replace("-", "") : journalNo;
        String uploadUrl = baseUrl + "/aigc/qa/AIGCQ009";
        log.info("[ImageParse] 调用文件上传 url={} transCode=AIGCQ009 senderJournalNo={} fileName={}",
                uploadUrl, journalNo, fileName);

        try {
            Map<String, Object> paramMap = new HashMap<>();
            paramMap.put("channelCode", channelCode);
            paramMap.put("sceneCode", sceneCode);
            paramMap.put("transCode", "AIGCQ009");
            paramMap.put("senderJournalNo", journalNo);

            HttpResponse response = HttpUtil.createPost(uploadUrl)
                    .form(paramMap)
                    .form("file", fileBytes, fileName)
                    .timeout(TIMEOUT_MS)
                    .execute();

            String body = response.body();
            log.info("[ImageParse] 文件上传响应 status={} body={}", response.getStatus(), body);

            if (StrUtil.isBlank(body)) {
                log.error("[ImageParse] 上传响应体为空 status={}", response.getStatus());
                throw new CustomException(SystemErrorCodeEnum.FILE_UPLOAD_ERROR, "AIGC图像上传响应为空");
            }
            JSONObject json = parseEnvelope(body, "AIGCQ009");
            JSONObject data = json.getJSONObject("data");
            String insideUrl = data == null ? null : data.getString("insideUrl");
            if (StrUtil.isBlank(insideUrl)) {
                log.error("[ImageParse] 上传响应 data.insideUrl 为空 body={}", body);
                throw new CustomException(SystemErrorCodeEnum.FILE_UPLOAD_ERROR, "AIGC图像上传未返回浏览地址");
            }
            return insideUrl;
        } catch (CustomException e) {
            throw e;
        } catch (Exception e) {
            log.error("[ImageParse] AIGCQ009 hutool 上传异常 fileName={}", fileName, e);
            throw new CustomException(SystemErrorCodeEnum.FILE_UPLOAD_ERROR);
        }
    }

    /**
     * 接口二：hutool JSON POST 获取 sessionId。
     */
    private String doCreateSession() {
        String journalNo = UUID.randomUUID().toString().replace("-", "");
        String sessionUrl = baseUrl + "/aigc/session/AIGCS001";
        log.info("[ImageParse] 调用获取会话 url={} transCode=AIGCS001 senderJournalNo={}", sessionUrl, journalNo);

        try {
            Aigcs001Request request = new Aigcs001Request();
            request.setHeaders(buildHeaders("AIGCS001", journalNo));
            Aigcs001Request.Body body = new Aigcs001Request.Body();
            body.setUserId(userId);
            request.setBody(body);

            String requestBody = com.alibaba.fastjson2.JSON.toJSONString(request);

            HttpResponse response = HttpUtil.createPost(sessionUrl)
                    .header("Content-Type", "application/json")
                    .body(requestBody)
                    .timeout(TIMEOUT_MS)
                    .execute();

            String responseBody = response.body();
            log.info("[ImageParse] 获取会话响应 status={} body={}", response.getStatus(), responseBody);

            if (StrUtil.isBlank(responseBody)) {
                log.error("[ImageParse] 获取会话响应体为空 status={}", response.getStatus());
                throw new CustomException(SystemErrorCodeEnum.OTHER_SYSTEM_NON_RETURN_ERROR, SYSTEM);
            }
            JSONObject json = parseEnvelope(responseBody, "AIGCS001");
            JSONObject data = json.getJSONObject("data");
            String sessionId = data == null ? null : data.getString("sessionId");
            if (StrUtil.isBlank(sessionId)) {
                log.error("[ImageParse] 获取会话响应 data.sessionId 为空 body={}", responseBody);
                throw new CustomException(SystemErrorCodeEnum.OTHER_SYSTEM_NON_RETURN_ERROR, SYSTEM);
            }
            return sessionId;
        } catch (CustomException e) {
            throw e;
        } catch (Exception e) {
            log.error("[ImageParse] AIGCS001 hutool 调用异常", e);
            throw new CustomException(SystemErrorCodeEnum.OTHER_SYSTEM_NON_RETURN_ERROR, SYSTEM);
        }
    }

    /**
     * 接口三：hutool JSON POST 图像识别，返回识别结果文本。
     */
    private String doRecognize(String imageUrl, String sessionId) {
        String journalNo = UUID.randomUUID().toString().replace("-", "");
        String recognizeUrl = baseUrl + "/aigc/qa/AIGCQ005";
        log.info("[ImageParse] 调用图像识别 url={} transCode=AIGCQ005 senderJournalNo={} sessionId={}",
                recognizeUrl, journalNo, sessionId);

        try {
            Aigcq005Request request = buildRecognizeRequest(imageUrl, sessionId, journalNo);
            String requestBody = com.alibaba.fastjson2.JSON.toJSONString(request);

            HttpResponse response = HttpUtil.createPost(recognizeUrl)
                    .header("Content-Type", "application/json")
                    .body(requestBody)
                    .timeout(TIMEOUT_MS)
                    .execute();

            String responseBody = response.body();
            log.info("[ImageParse] 图像识别响应 status={} body={}", response.getStatus(), responseBody);

            if (StrUtil.isBlank(responseBody)) {
                log.error("[ImageParse] 图像识别响应体为空 status={}", response.getStatus());
                throw new CustomException(SystemErrorCodeEnum.OTHER_SYSTEM_NON_RETURN_ERROR, SYSTEM);
            }
            JSONObject json = parseEnvelope(responseBody, "AIGCQ005");
            JSONObject outerData = json.getJSONObject("data");
            JSONObject innerData = outerData == null ? null : outerData.getJSONObject("data");
            JSONObject outputs = innerData == null ? null : innerData.getJSONObject("outputs");
            String result = outputs == null ? null : outputs.getString("result");
            if (StrUtil.isBlank(result)) {
                log.error("[ImageParse] 图像识别响应 data.data.outputs.result 为空 body={}", responseBody);
                throw new CustomException(SystemErrorCodeEnum.OTHER_SYSTEM_NON_RETURN_ERROR, SYSTEM);
            }
            return result;
        } catch (CustomException e) {
            throw e;
        } catch (Exception e) {
            log.error("[ImageParse] AIGCQ005 hutool 调用异常", e);
            throw new CustomException(SystemErrorCodeEnum.OTHER_SYSTEM_NON_RETURN_ERROR, SYSTEM);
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
            log.error("[ImageParse] {} 响应体非合法 JSON body={}", transCode, responseBody, e);
            throw new CustomException(SystemErrorCodeEnum.OTHER_SYSTEM_NON_RETURN_ERROR, SYSTEM);
        }
        if (json == null) {
            log.error("[ImageParse] {} 响应体解析为 null body={}", transCode, responseBody);
            throw new CustomException(SystemErrorCodeEnum.OTHER_SYSTEM_NON_RETURN_ERROR, SYSTEM);
        }

        boolean success = Boolean.TRUE.equals(json.getBoolean("success"));
        String responseCode = json.getString("responseCode");
        if (!success || !SUCCESS_RESPONSE_CODE.equals(responseCode)) {
            String responseMsg = json.getString("responseMsg");
            log.error("[ImageParse] {} 业务失败 success={} responseCode={} responseMsg={}",
                    transCode, success, responseCode, responseMsg);
            throw new CustomException(SystemErrorCodeEnum.OTHER_SYSTEM_ERROR,
                    SYSTEM, responseCode, responseMsg == null ? "" : responseMsg);
        }
        return json;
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
     * 构建 AIGCQ005 请求体。
     */
    private Aigcq005Request buildRecognizeRequest(String imageUrl, String sessionId, String journalNo) {
        Aigcq005Request request = new Aigcq005Request();
        request.setHeaders(buildHeaders("AIGCQ005", journalNo));

        Aigcq005FileItem fileItem = new Aigcq005FileItem();
        fileItem.setType("image");
        fileItem.setTransferMethod("remote_url");
        fileItem.setFileSource("S3");
        fileItem.setUrl(imageUrl);

        Aigcq005Inputs inputs = new Aigcq005Inputs();
        inputs.setFileLists(Collections.singletonList(fileItem));
        inputs.setPrompt(prompt);
        inputs.setModelName(modelName);
        inputs.setRawText("");

        Aigcq005Request.Body body = new Aigcq005Request.Body();
        body.setUserId(userId);
        body.setSessionId(sessionId);
        body.setInputs(inputs);
        request.setBody(body);
        return request;
    }
}
