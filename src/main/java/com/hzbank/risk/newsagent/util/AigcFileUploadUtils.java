package com.hzbank.risk.newsagent.util;

import cn.hutool.core.util.StrUtil;
import cn.hutool.http.HttpResponse;
import cn.hutool.http.HttpUtil;
import com.alibaba.fastjson2.JSONObject;
import com.hzbank.risk.newsagent.enums.SystemErrorCodeEnum;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import javax.annotation.PostConstruct;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/**
 * AIGC 中间站文件上传工具类（multipart/form-data）。
 * <p>
 * 移动端导出 Excel 后通过该接口上传到 AIGC 中间站，拿回浏览地址供手机端下载。
 * 参考 {@link FileAnalyzeUtils} 的 hutool multipart + {@code @Value}/{@code @PostConstruct} 静态注入模式。
 *
 * @author cbow
 */
@Slf4j
@Component
public class AigcFileUploadUtils {

    /**
     * AIGCQ009 成功判定：顶层 responseCode 必须为该值。
     */
    private static final String SUCCESS_RESPONSE_CODE = "000000";

    @Value("${aigc.baseUrl:http://aigw.aims.hzb:9080}")
    private String uploadUrlConfig;

    @Value("${aigc.upload.channelCode:0097}")
    private String channelCodeConfig;

    @Value("${aigc.upload.sceneCode:W0490}")
    private String sceneCodeConfig;

    @Value("${aigc.upload.transCode:AIGCQ009}")
    private String transCodeConfig;

    private static String uploadUrl;
    private static String channelCode;
    private static String sceneCode;
    private static String transCode;

    @PostConstruct
    public void init() {
        uploadUrl = uploadUrlConfig + "/aigc/qa/AIGCQ009";;
        channelCode = channelCodeConfig;
        sceneCode = sceneCodeConfig;
        transCode = transCodeConfig;
    }

    /**
     * 上传文件到 AIGC 中间站并返回浏览地址（senderJournalNo 由服务端生成随机 UUID）。
     *
     * @param fileBytes 文件字节内容
     * @param fileName  文件名（含扩展名）
     * @return 文件浏览地址
     * @throws CustomException 网络/HTTP 异常或响应中解析不到浏览地址时抛出，禁止静默降级
     */
    public static String upload(byte[] fileBytes, String fileName) {
        return upload(fileBytes, fileName, null);
    }

    /**
     * 上传文件到 AIGC 中间站并返回浏览地址，允许外部指定 senderJournalNo。
     * <p>
     * {@code senderJournalNo} 为空时回退为随机 UUID（去除横杠），与默认行为一致；
     * 非空时原样使用，便于上游以业务键（如智能体会话ID）作为流水号追溯。
     *
     * @param fileBytes       文件字节内容
     * @param fileName        文件名（含扩展名）
     * @param senderJournalNo 外部指定的流水号，可空
     * @return 文件浏览地址
     * @throws CustomException 网络/HTTP 异常或响应中解析不到浏览地址时抛出，禁止静默降级
     */
    public static String upload(byte[] fileBytes, String fileName, String senderJournalNo) {
        String journalNo = StrUtil.isBlank(senderJournalNo)
                ? UUID.randomUUID().toString().replace("-", "")
                : StrUtil.trim(senderJournalNo);
        try {
            log.info("[AigcFileUpload] 调用文件上传接口 url={}, channelCode={}, sceneCode={}, transCode={}, senderJournalNo={}, fileName={}",
                    uploadUrl, channelCode, sceneCode, transCode, journalNo, fileName);

            Map<String, Object> paramMap = new HashMap<>();
            paramMap.put("channelCode", channelCode);
            paramMap.put("sceneCode", sceneCode);
            paramMap.put("transCode", transCode);
            paramMap.put("senderJournalNo", journalNo);

            HttpResponse response = HttpUtil.createPost(uploadUrl)
                    .form(paramMap)
                    .form("file", fileBytes, fileName)
                    .execute();

            String responseBody = response.body();
            log.info("[AigcFileUpload] 文件上传接口响应：{}", responseBody);

            if (StrUtil.isBlank(responseBody)) {
                throw new CustomException(SystemErrorCodeEnum.OTHER_SYSTEM_NON_RETURN_ERROR, "AIGC文件上传");
            }

            return extractBrowseUrl(responseBody);
        } catch (CustomException e) {
            // 业务异常直接抛出，由全局异常处理器接管
            throw e;
        } catch (Exception e) {
            log.error("[AigcFileUpload] 调用文件上传接口失败 fileName={}", fileName, e);
            throw new CustomException(SystemErrorCodeEnum.FILE_UPLOAD_ERROR);
        }
    }

    /**
     * 按真实响应结构精确解析 AIGCQ009 上传结果并返回内网浏览地址。
     * <p>
     * 成功判定：顶层 {@code success == true} 且 {@code responseCode == "000000"}；
     * 浏览地址取 {@code data.insideUrl}（内网地址）。任一条件不满足均抛异常，禁止静默降级。
     *
     * @param responseBody 响应体 JSON 字符串
     * @return 内网浏览地址 data.insideUrl
     * @throws CustomException 解析失败 / 业务不成功 / insideUrl 为空时抛出
     */
    private static String extractBrowseUrl(String responseBody) {
        JSONObject json;
        try {
            json = JSONObject.parseObject(responseBody);
        } catch (Exception e) {
            log.error("[AigcFileUpload] 响应体非合法 JSON，无法解析上传结果 body={}", responseBody, e);
            throw new CustomException(SystemErrorCodeEnum.FILE_UPLOAD_ERROR);
        }
        if (json == null) {
            throw new CustomException(SystemErrorCodeEnum.FILE_UPLOAD_ERROR);
        }

        // 成功判定：success==true 且 responseCode=="000000"，否则视为业务失败
        boolean success = Boolean.TRUE.equals(json.getBoolean("success"));
        String responseCode = json.getString("responseCode");
        if (!success || !SUCCESS_RESPONSE_CODE.equals(responseCode)) {
            log.error("[AigcFileUpload] 文件上传接口业务失败 success={} responseCode={} responseMsg={}",
                    success, responseCode, json.getString("responseMsg"));
            throw new CustomException(SystemErrorCodeEnum.FILE_UPLOAD_ERROR,
                    "AIGC文件上传失败 responseCode=" + responseCode + " responseMsg=" + json.getString("responseMsg"));
        }

        // 浏览地址取 data.insideUrl（内网地址），为空视为失败
        JSONObject data = json.getJSONObject("data");
        String insideUrl = data == null ? null : data.getString("insideUrl");
        if (StrUtil.isBlank(insideUrl)) {
            log.error("[AigcFileUpload] 响应中 data.insideUrl 为空，body={}", responseBody);
            throw new CustomException(SystemErrorCodeEnum.FILE_UPLOAD_ERROR, "AIGC文件上传未返回浏览地址");
        }
        return insideUrl;
    }
}
