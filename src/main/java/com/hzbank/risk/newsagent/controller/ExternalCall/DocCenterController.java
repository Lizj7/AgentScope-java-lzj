package com.hzbank.risk.newsagent.controller.ExternalCall;

import java.nio.charset.StandardCharsets;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import com.hzbank.risk.newsagent.dto.tripartite.docCenter.DocCenterDownloadResult;
import com.hzbank.risk.newsagent.dto.tripartite.docCenter.FilePreviewRequestDTO;
import com.hzbank.risk.newsagent.enums.SystemErrorCodeEnum;
import com.hzbank.risk.newsagent.service.ExternalCall.DocCenterService;
import com.hzbank.risk.newsagent.util.CustomException;
import com.hzbank.risk.newsagent.util.ResultObject;

import cn.hutool.core.util.StrUtil;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

/**
 * 文档中心工具接口：工作区文件下载。
 * <p>
 * download 接口供文档中台（WPS WebOffice）回跳调用，不携带用户 SSO Token，
 * 故 /utility/docCenter/download 已加入免鉴权白名单；
 * 归属校验人取会话发起人（jng_chat_conversation.oper_no），不接受前端传入，防止越权伪造。
 *
 * @author cbow
 */
@Tag(name = "工具类接口-文档中心", description = "DocCenterController")
@Slf4j
@RestController
@RequiredArgsConstructor(onConstructor = @__(@Autowired))
public class DocCenterController {

    private final DocCenterService docCenterService;

    /**
     * 根据 fileId 下载工作区文件：按 fileId 从 jng_file_preview_record 查出 conversationId/target（target 为空时回退拼接），
     * 再从 NAS 读取字节并以 attachment 形式流式返回。
     * <p>
     * 归属校验人取会话发起人（jng_chat_conversation.oper_no），归属校验与路径越狱拦截由
     * {@code SupervisorWorkspaceService.readFileBytes} 完成；
     * 记录不存在、文件不存在或越权时由全局异常处理器返回错误信息。
     *
     * @param fileId 文件唯一编号（agentAppNo_uuid）
     * @return 二进制文件流，Content-Disposition 为 attachment
     */
    @Operation(summary = "工作区文件下载（fileId）")
    @GetMapping("/whiteList/utility/docCenter/download")
    public ResponseEntity<byte[]> downloadFile(@RequestParam String fileId) {
        if (StrUtil.isBlank(fileId)) {
            throw new CustomException(SystemErrorCodeEnum.PARAMS_VALIAD_ERROR);
        }
        log.info("[DocCenter] downloadFile 收到请求 fileId={}", fileId);
        DocCenterDownloadResult result = docCenterService.downloadFileByFileId(fileId);
        log.info("[DocCenter] downloadFile 处理完成 fileName={} size={} bytes", result.getFileName(), result.getBytes().length);
        ContentDisposition disposition = ContentDisposition.attachment()
                .filename(result.getFileName(), StandardCharsets.UTF_8)
                .build();
        return ResponseEntity.ok()
                .contentType(MediaType.APPLICATION_OCTET_STREAM)
                .header(HttpHeaders.CONTENT_DISPOSITION, disposition.toString())
                .body(result.getBytes());
    }

    /**
     * 文档中台（WPS WebOffice）回调查询文件信息：按请求头 X-Weboffice-File-Id 携带的 fileId
     * 从 jng_file_preview_record 查出记录，组装 file/user 信息（含回跳下载地址）并以 JSON 返回，
     * 供文档中台在预览页拉取文件元数据。
     * <p>
     * 本接口为文档中台服务端回跳调用，不携带用户 SSO Token，故 /api/docCenter/v1/ 已加入免鉴权白名单；
     * 与 download 不同，本接口不做归属校验（仅查表组装元数据），记录不存在时由全局异常处理器返回错误信息。
     *
     * @param fileId 文件唯一编号（agentAppNo_uuid），来自请求头 X-Weboffice-File-Id
     * @return 文件信息 JSON（DocCenterRespDTO 序列化结果）
     */
    @Operation(summary = "文档中台回调查询文件信息")
    @GetMapping("/whiteList/api/docCenter/v1/3rd/file/info")
    public ResponseEntity<String> callbackQuery(@RequestParam("_w_third_file_id") String fileId) {
        if (StrUtil.isBlank(fileId)) {
            throw new CustomException(SystemErrorCodeEnum.PARAMS_VALIAD_ERROR);
        }
        log.info("[DocCenter] callbackQuery 收到请求 fileId={}", fileId);
        String json = docCenterService.callbackQuery(fileId);
        log.info("[DocCenter] callbackQuery 处理完成 fileId={}", fileId);
        return ResponseEntity.ok()
                .contentType(MediaType.APPLICATION_JSON)
                .body(json);
    }

    /**
     * 杭易联移动端文件预览：sessionId 由调用方显式传入（必填），取 fileName 后查/建
     * jng_file_preview_record 记录，返回文档中心下载预览 URL。
     * <p>
     * 本接口走 SSO 正常鉴权（不在免鉴权白名单内），operNo/nodeNo 取当前登录上下文 OperBaseInfo；
     * conversationId/target/sessionId 任一为空时抛 PARAMS_VALIAD_ERROR。
     *
     * @param request 请求体（conversationId、target、sessionId）
     * @return 文档中心下载预览 URL
     */
    @Operation(summary = "杭易联移动端文件预览")
    @PostMapping("/utility/mobile/filePreview")
    public ResultObject<String> filePreview(@RequestBody FilePreviewRequestDTO request) {
        if (request == null || StrUtil.isBlank(request.getConversationId())
                || StrUtil.isBlank(request.getTarget()) || StrUtil.isBlank(request.getSessionId())) {
            throw new CustomException(SystemErrorCodeEnum.PARAMS_VALIAD_ERROR);
        }
        log.info("[DocCenter] filePreview 收到请求 conversationId={} target={} sessionId={}",
                request.getConversationId(), request.getTarget(), request.getSessionId());
        String url = docCenterService.filePreview(request.getConversationId(), request.getTarget(),
                request.getSessionId());
        log.info("[DocCenter] filePreview 处理完成 url={}", url);
        return ResultObject.success(url);
    }

    /**
     * PC端文件预览：sessionId 由调用方显式传入（必填），调用文档中心获取在线预览 URL。
     * <p>
     * 本接口走 SSO 正常鉴权（不在免鉴权白名单内），operNo/nodeNo 取当前登录上下文 OperBaseInfo；
     * conversationId/target/sessionId 任一为空时抛 PARAMS_VALIAD_ERROR。
     *
     * @param request 请求体（conversationId、target、sessionId）
     * @return 文档中心在线预览 URL
     */
    @Operation(summary = "PC端文件预览")
    @PostMapping("/utility/pc/filePreview")
    public ResultObject<String> getPreviewInfo(@RequestBody FilePreviewRequestDTO request) {
        if (request == null || StrUtil.isBlank(request.getConversationId())
                || StrUtil.isBlank(request.getTarget()) || StrUtil.isBlank(request.getSessionId())) {
            throw new CustomException(SystemErrorCodeEnum.PARAMS_VALIAD_ERROR);
        }
        log.info("[DocCenter] getPreviewInfo 收到请求 conversationId={} target={} sessionId={}",
                request.getConversationId(), request.getTarget(), request.getSessionId());
        String url = docCenterService.getPreviewInfo(request.getConversationId(), request.getTarget(),
                request.getSessionId());
        log.info("[DocCenter] getPreviewInfo 处理完成 url={}", url);
        return ResultObject.success(url);
    }

}
