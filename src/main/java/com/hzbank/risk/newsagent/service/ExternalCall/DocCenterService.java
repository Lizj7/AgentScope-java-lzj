package com.hzbank.risk.newsagent.service.ExternalCall;

import com.hzbank.risk.newsagent.dto.tripartite.docCenter.DocCenterDownloadResult;

public interface DocCenterService {

    /**
     * PC端获取文件在线预览地址：sessionId 由调用方显式传入（必填，为空抛 PARAMS_VALIAD_ERROR），不再从 target 解析；
     * 取 target 最后一段作为 fileName，按 (conversationId, sessionId, fileName) 查/建 jng_file_preview_record 记录，
     * 再调用文档中台（WPS-4 签名）获取在线预览 URL。
     *
     * @param conversationId 会话ID
     * @param target         工作区受控路径（NAS 相对路径）
     * @param sessionId      会话任务ID（tasks/ 后第一段完整目录名），必填
     * @return 文件在线预览链接
     */
    public String getPreviewInfo(String conversationId, String target, String sessionId);

    /**
     * 文档中台回调下载文件接口
     * @param fileId 文件唯一编号
     * @return conversationId|target（供调用方后续业务使用）
     */
    public String callbackQuery(String fileId);

    /**
     * 按 fileId 下载工作区文件：先从 jng_file_preview_record 查出 conversationId/target（target 为空时回退拼接），
     * 再从 jng_chat_conversation 按会话 ID 查出会话发起人 oper_no 作为归属校验人，
     * 最后走 NAS 读取逻辑（归属校验、路径越狱拦截不变）。
     * <p>
     * 文件不存在或越权时抛出 {@link com.hzbank.risk.newsagent.util.CustomException}（FILE_DOWNLOAD_ERROR）。
     *
     * @param fileId 文件唯一编号
     * @return 文件名 + 文件字节内容
     */
    public DocCenterDownloadResult downloadFileByFileId(String fileId);

    /**
     * 杭易联移动端文件预览：sessionId 由调用方显式传入（必填，为空抛 PARAMS_VALIAD_ERROR），不再从 target 解析；
     * 取 target 最后一段作为 fileName，按 (conversationId, sessionId, fileName)
     * 查/建 jng_file_preview_record 记录（fileId = agentAppNo_ + UUID），operNo 取当前登录上下文 OperBaseInfo，
     * 返回文档中心下载预览 URL。
     *
     * @param conversationId 会话ID
     * @param target         工作区受控路径（NAS 相对路径）
     * @param sessionId      会话任务ID（tasks/ 后第一段完整目录名），必填
     * @return 文档中心下载预览 URL
     */
    public String filePreview(String conversationId, String target, String sessionId);

}
