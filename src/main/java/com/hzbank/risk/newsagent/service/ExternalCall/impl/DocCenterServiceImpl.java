package com.hzbank.risk.newsagent.service.ExternalCall.impl;

import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.Date;
import java.util.Map;
import java.util.UUID;

import cn.hutool.core.util.StrUtil;
import com.alibaba.fastjson.JSONObject;

import org.apache.http.HttpResponse;
import org.apache.http.client.methods.HttpGet;
import org.apache.http.impl.client.CloseableHttpClient;
import org.apache.http.impl.client.HttpClients;
import org.apache.http.util.EntityUtils;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.hzbank.risk.newsagent.config.OperBaseInfo;
import com.hzbank.risk.newsagent.dto.tripartite.docCenter.DocCenterDownloadResult;
import com.hzbank.risk.newsagent.dto.tripartite.docCenter.DocCenterFileInfoDTO;
import com.hzbank.risk.newsagent.dto.tripartite.docCenter.DocCenterRespDTO;
import com.hzbank.risk.newsagent.dto.tripartite.docCenter.DocCenterUserAclDTO;
import com.hzbank.risk.newsagent.dto.tripartite.docCenter.DocCenterUserInfoDTO;
import com.hzbank.risk.newsagent.entity.platform.JngFilePreviewRecordEntity;
import com.hzbank.risk.newsagent.enums.DocCenterMediaTypeEnum;
import com.hzbank.risk.newsagent.enums.SystemErrorCodeEnum;
import com.hzbank.risk.newsagent.mapper.platform.JngChatConversationMapper;
import com.hzbank.risk.newsagent.repository.platform.JngFilePreviewRecordRepository;
import com.hzbank.risk.newsagent.service.ExternalCall.DocCenterService;
import com.hzbank.risk.newsagent.service.common.BsgRiskWarnCommonService;
import com.hzbank.risk.newsagent.service.common.utils.WPS4Signature;
import com.hzbank.risk.newsagent.service.platform.SupervisorWorkspaceService;
import com.hzbank.risk.newsagent.util.CustomException;


import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

/** 文档中台服务实现：通过 WPS-4 签名调用预览接口获取文件预览链接。 */
@Slf4j
@Service
@RequiredArgsConstructor
public class DocCenterServiceImpl implements DocCenterService {

    private final JngFilePreviewRecordRepository filePreviewRecordRepository;

    private final OperBaseInfo operBaseInfo;

    private final SupervisorWorkspaceService supervisorWorkspaceService;

    private final JngChatConversationMapper chatConversationMapper;

    /** 文档中台基础地址。 */
    @Value("${docCenter.baseUrl:}")
    private String baseUrl;

    /** 预览接口 querystring 模板，{fileId}/{type} 为占位符。 */
    @Value("${docCenter.previewQuerystring:}")
    private String previewQuerystring;

    /** 应用 AK（对应 WPS4Signature appId）。 */
    @Value("${docCenter.ak:}")
    private String ak;

    /** 应用 SK（对应 WPS4Signature secretKey）。 */
    @Value("${docCenter.sk:}")
    private String sk;

    @Value("${docCenter.agentAppNo:}")
    private String agentAppNo;

    /** 本应用对外下载接口完整地址前缀（含 /risk-agent），用于文档中台 download_url 回跳。 */
    @Value("${docCenter.downloadBaseUrl:}")
    private String downloadBaseUrl;

    @Override
    public String getPreviewInfo(String conversationId, String target, String sessionId) {
        if (StrUtil.isBlank(conversationId) || StrUtil.isBlank(target) || StrUtil.isBlank(sessionId)) {
            log.error("[DocCenter] getPreviewInfo 参数为空 conversationId={} target={} sessionId={}",
                    conversationId, target, sessionId);
            throw new CustomException(SystemErrorCodeEnum.PARAMS_VALIAD_ERROR);
        }
        target = target.trim();
        sessionId = sessionId.trim();

        // fileName 取 target 最后一段；sessionId 由调用方显式传入，不再从 target 解析
        String fileName = extractFileId(target);

        // 入口查/建：按 (conversationId, sessionId, fileName) 查 jng_file_preview_record，命中复用 file_id；未命中则新建 agentAppNo_uuid 并落库
        JngFilePreviewRecordEntity record = filePreviewRecordRepository
                .findByConversationAndSessionAndFile(conversationId, sessionId, fileName);
        String fileId;
        if (record != null && StrUtil.isNotBlank(record.getFileId())) {
            fileId = record.getFileId();
        } else {
            String newFileId = agentAppNo + "_" + UUID.randomUUID().toString().replace("-", "");
            JngFilePreviewRecordEntity newRecord = new JngFilePreviewRecordEntity();
            newRecord.setConversationId(conversationId);
            newRecord.setSessionId(sessionId);
            // 落库真实 NAS 相对路径，供 downloadFileByFileId 回查时直接拼读取路径，避免硬编码 tasks/{sessionId}/output/ 约定
            newRecord.setTarget(target);
            newRecord.setFileName(fileName);
            newRecord.setFileId(newFileId);
            // operNo：OperBaseInfo 为 @RequestScope，MCP 白名单路径 operNo 可能为 null（不抛异常），留痕字段允许空
            try {
                newRecord.setOperNo(operBaseInfo.getOperNo());
            } catch (Exception ignore) { /* 留痕字段允许空 */ }
            newRecord.setCreatedAt(LocalDateTime.now());
            newRecord.setUpdatedAt(LocalDateTime.now());
            filePreviewRecordRepository.save(newRecord);
            fileId = newFileId;
        }
        // 根据真实文件名的扩展名推导 type 参数（fileId 可能是 agentAppNo_uuid，无扩展名）
        String fileType = resolveMediaType(extractFileId(target));

        // 允许的文档类型由 DocCenterMediaTypeEnum 维护（pdf→f, md→x, xlsx→s），不再依赖字典表
        if (!DocCenterMediaTypeEnum.isSupported(fileType)) {
            log.error("文件预览不支持的文件类型。仅支持: pdf, md, xlsx, 当前: {}", fileType);
            throw new CustomException("文件预览不支持的文件类型");
        }
        String mediaType = DocCenterMediaTypeEnum.fromExt(fileType).getMediaType();
        try (CloseableHttpClient client = HttpClients.createDefault()) {
            String fullUrl = baseUrl;
            String querystring = previewQuerystring
                    .replace("{fileId}", fileId)
                    .replace("{type}", mediaType)
                    .replace("{agentAppNo}", agentAppNo);
            String url = fullUrl + querystring;

            HttpGet request = new HttpGet(url);
            Date date = new Date();
            String contentType = "application/json";
            String body = "";

            // WPS-4 签名请求头（ak→appId, sk→secretKey）
            WPS4Signature signature = new WPS4Signature(ak, sk);
            Map<String, String> headers = signature.getSignatureHeaders("GET", querystring, body, date, contentType);
            for (Map.Entry<String, String> entry : headers.entrySet()) {
                request.addHeader(entry.getKey(), entry.getValue());
            }

            HttpResponse response = client.execute(request);
            String responseBody = EntityUtils.toString(response.getEntity(), "UTF-8");
            JsonNode jsonNode = new ObjectMapper().readTree(responseBody);
            JsonNode dataNode = jsonNode.get("data");
            if (dataNode == null || !dataNode.isObject()) {
                log.error("[DocCenter] 文件预览失败，响应无 data 节点 conversationId={} target={}", conversationId, target);
                throw new CustomException(SystemErrorCodeEnum.GLOBAL_SYS_ERROR);
            }
            JsonNode linkNode = dataNode.get("link");
            if (linkNode == null || !linkNode.isTextual()) {
                log.error("[DocCenter] 文件预览失败，响应无 link 字段 conversationId={} target={}", conversationId, target);
                throw new CustomException(SystemErrorCodeEnum.GLOBAL_SYS_ERROR);
            }
            return linkNode.asText().replace("\\u0026", "&");
        } catch (CustomException e) {
            throw e;
        } catch (Exception e) {
            log.error("[DocCenter] 文件预览异常 conversationId={} target={}", conversationId, target, e);
            throw new CustomException(SystemErrorCodeEnum.GLOBAL_SYS_ERROR);
        }
    }


    /** 从受控路径中提取文件名（tasks/xxx/file.md → file.md）。 */
    private static String extractFileId(String target) {
        int lastSlash = target.lastIndexOf('/');
        return lastSlash >= 0 ? target.substring(lastSlash + 1) : target;
    }

    /** 根据扩展名推导文档中台 type 参数，缺省返回 pdf。 */
    private static String resolveMediaType(String fileName) {
        int dot = fileName.lastIndexOf('.');
        if (dot < 0 || dot == fileName.length() - 1) {
            return "pdf";
        }
        return fileName.substring(dot + 1).toLowerCase();
    }

    /** LocalDateTime → Unix 秒级时间戳（系统默认时区），null 兜底返回当前秒级时间戳。 */
    private static long toEpochSeconds(LocalDateTime ldt) {
        if (ldt == null) {
            return System.currentTimeMillis() / 1000;
        }
        return ldt.atZone(ZoneId.systemDefault()).toInstant().getEpochSecond();
    }

    @Override
    public String callbackQuery(String fileId) {
        if (StrUtil.isBlank(fileId)) {
            log.error("[DocCenter] callbackQuery fileId 为空");
            throw new CustomException(SystemErrorCodeEnum.GLOBAL_SYS_ERROR);
        }
        JngFilePreviewRecordEntity record = filePreviewRecordRepository.findByFileId(fileId);
        if (record == null) {
            log.error("[DocCenter] callbackQuery 未找到 fileId={} 对应的预览记录", fileId);
            throw new CustomException(SystemErrorCodeEnum.GLOBAL_SYS_ERROR);
        }
        // 下载接口完整地址：{前缀}/whiteList/utility/docCenter/download?fileId={fileId}，供文档中台回跳下载（免鉴权）
        String downloadUrl = downloadBaseUrl + "/whiteList/utility/docCenter/download?fileId=" + fileId;
        //创建用户权限对象
        DocCenterUserAclDTO userAclDTO = DocCenterUserAclDTO.builder()
                .rename(0)
                .history(0)
                .copy(0)
                .export(0)
                .print(0)
                .build();
        //创建文件信息对象
        DocCenterFileInfoDTO fileInfoDTO = DocCenterFileInfoDTO.builder()
                .id(fileId)
                .name(record.getFileName())
                .version(1)
                .readonly(false)
                .size((long) -1)
                .creator(record.getOperNo())
                .createTime(toEpochSeconds(record.getCreatedAt()))
                .modifier(record.getOperNo())
                .modifyTime(toEpochSeconds(record.getUpdatedAt()))
                .downloadUrl(downloadUrl)
                .previewPages(0)
                .userAcl(userAclDTO)
                .build();

        //创建用户信息对象
        DocCenterUserInfoDTO userInfoDTO = DocCenterUserInfoDTO.builder()
                .id(record.getOperNo())
                .name(record.getOperNo())
                .permission("read")
                .build();

        //创建响应对象
        DocCenterRespDTO respDTO = DocCenterRespDTO.builder()
                .file(fileInfoDTO)
                .user(userInfoDTO)
                .build();

        log.info("[DocCenter] callbackQuery 构建完成 fileId={} downloadUrl={}", fileId, downloadUrl);
        return JSONObject.toJSONString(respDTO);
    }

    @Override
    public DocCenterDownloadResult downloadFileByFileId(String fileId) {
        if (StrUtil.isBlank(fileId)) {
            log.error("[DocCenter] downloadFileByFileId fileId 为空");
            throw new CustomException(SystemErrorCodeEnum.PARAMS_VALIAD_ERROR);
        }
        JngFilePreviewRecordEntity record = filePreviewRecordRepository.findByFileId(fileId);
        if (record == null || StrUtil.isBlank(record.getConversationId())
                || StrUtil.isBlank(record.getSessionId()) || StrUtil.isBlank(record.getFileName())) {
            log.error("[DocCenter] downloadFileByFileId 未找到 fileId={} 对应的预览记录或记录缺少 conversationId/sessionId/fileName", fileId);
            throw new CustomException(SystemErrorCodeEnum.FILE_DOWNLOAD_ERROR, fileId);
        }
        // 归属校验人取会话发起人：按 conversationId 从 jng_chat_conversation 查 oper_no，与 MailServiceImpl 取值方式一致
        String ownerOperNo = chatConversationMapper.findOperNoById(record.getConversationId());
        if (StrUtil.isBlank(ownerOperNo)) {
            log.error("[DocCenter] downloadFileByFileId 会话发起人为空，无法做归属校验 conversationId={}", record.getConversationId());
            throw new CustomException(SystemErrorCodeEnum.PARAMS_VALIAD_ERROR);
        }
        // 优先使用落库时的真实 NAS 相对路径；历史数据 target 为空时回退到 tasks/{sessionId}/output/{fileName} 约定，保持向后兼容
        String target = StrUtil.isNotBlank(record.getTarget())
                ? record.getTarget()
                : "tasks/" + record.getSessionId() + "/output/" + record.getFileName();
        byte[] bytes = doReadFileBytes(ownerOperNo, record.getConversationId(), target);
        return new DocCenterDownloadResult(record.getFileName(), bytes);
    }

    /** 按 conversationId + target 从 NAS 读取文件字节（归属校验、路径越狱拦截由 readFileBytes 完成）。 */
    private byte[] doReadFileBytes(String operNo, String conversationId, String target) {
        try {
            // readFileBytes 内含归属校验与路径越狱拦截，越权抛 SecurityException、不存在抛 IllegalArgumentException
            return supervisorWorkspaceService.readFileBytes(operNo, conversationId, target.trim());
        } catch (IllegalArgumentException | SecurityException e) {
            log.error("[DocCenter] 文件下载失败 operNo={} conversationId={} target={}: {}",
                    operNo, conversationId, target, e.getMessage());
            throw new CustomException(SystemErrorCodeEnum.FILE_DOWNLOAD_ERROR, extractFileId(target));
        } catch (Exception e) {
            log.error("[DocCenter] 文件下载异常 operNo={} conversationId={} target={}",
                    operNo, conversationId, target, e);
            throw new CustomException(SystemErrorCodeEnum.FILE_DOWNLOAD_ERROR, extractFileId(target));
        }
    }

    @Override
    public String filePreview(String conversationId, String target, String sessionId) {
        if (StrUtil.isBlank(conversationId) || StrUtil.isBlank(target) || StrUtil.isBlank(sessionId)) {
            log.error("[DocCenter] filePreview 参数为空 conversationId={} target={} sessionId={}",
                    conversationId, target, sessionId);
            throw new CustomException(SystemErrorCodeEnum.PARAMS_VALIAD_ERROR);
        }
        target = target.trim();
        sessionId = sessionId.trim();

        // fileName 取 target 最后一段；sessionId 由调用方显式传入，不再从 target 解析
        String fileName = extractFileId(target);

        // 获取当前登录人 operNo（SSO 正常鉴权下 OperBaseInfo 必有值）
        String operNo = operBaseInfo.getOperNo();

        // 查/建预览流水：按 (conversationId, sessionId, fileName) 命中复用 file_id；未命中生成 RIAG_uuid 并落库（静默失败）
        JngFilePreviewRecordEntity record = filePreviewRecordRepository
                .findByConversationAndSessionAndFile(conversationId, sessionId, fileName);
        String fileId;
        if (record != null && StrUtil.isNotBlank(record.getFileId())) {
            fileId = record.getFileId();
        } else {
            fileId = agentAppNo + "_" + UUID.randomUUID().toString().replace("-", "");
            JngFilePreviewRecordEntity newRecord = new JngFilePreviewRecordEntity();
            newRecord.setConversationId(conversationId);
            newRecord.setSessionId(sessionId);
            // 落库真实 NAS 相对路径（入口已 trim），供 downloadFileByFileId 回查时直接拼读取路径
            newRecord.setTarget(target);
            newRecord.setFileName(fileName);
            newRecord.setFileId(fileId);
            newRecord.setOperNo(operNo);
            newRecord.setCreatedAt(LocalDateTime.now());
            newRecord.setUpdatedAt(LocalDateTime.now());
            filePreviewRecordRepository.save(newRecord);
        }

        log.info("[DocCenter] filePreview conversationId={} sessionId={} fileName={} operNo={} fileId={}",
                conversationId, sessionId, fileName, operNo, fileId);
        return downloadBaseUrl + "/whiteList/utility/docCenter/download?fileId=" + fileId;
    }
}
