package com.hzbank.risk.newsagent.service.ExternalCall.impl;

import com.hzbank.risk.newsagent.util.LogSupport;

import cn.hutool.core.collection.CollUtil;
import cn.hutool.core.util.StrUtil;
import com.dtflys.forest.http.ForestResponse;
import com.dtflys.forest.multipart.ByteArrayMultipart;
import com.hzbank.risk.newsagent.client.forest.mail.MailClient;
import com.hzbank.risk.newsagent.client.forest.mail.dto.FileAttachment;
import com.hzbank.risk.newsagent.client.forest.mail.dto.SendMailResponse;
import com.hzbank.risk.newsagent.enums.SystemErrorCodeEnum;
import com.hzbank.risk.newsagent.mapper.platform.JngChatConversationMapper;
import com.hzbank.risk.newsagent.service.ExternalCall.MailService;
import com.hzbank.risk.newsagent.service.platform.SupervisorWorkspaceService;
import com.hzbank.risk.newsagent.util.CustomException;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;

/**
 * 邮件发送服务实现。
 * <p>
 * 通过 {@link MailClient} 以 multipart/form-data 方式调用统一邮件服务，
 * 解析响应体判定成功 / 失败；失败时抛出 {@link CustomException} 携带下游错误码与提示信息。
 *
 * @author cbow
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class MailServiceImpl implements MailService {

    private final MailClient mailClient;
    private final SupervisorWorkspaceService supervisorWorkspaceService;
    private final JngChatConversationMapper chatConversationMapper;

    /**
     * 应用编号，取配置文件 app-name（当前值 risk-agent）。
     */
    @Value("${app-no:300103}")
    private String appNo;

    /**
     * PDF 报告邮件主题模板，{title} 占位符由文件名替换。
     */
    @Value("${mail.reportSubject:舆情排查{title}}")
    private String reportSubjectTemplate;

    @Value("${mail.reportContent:请查收{title}报告。}")
    private String reportContentTemplate;

    /** {@inheritDoc} */
    @Override
    public void sendMail(String appNo, String sender, String receivers,
                         String mailSubject, String messageContent,
                         List<FileAttachment> attachments) {
        long startNanos = System.nanoTime();
        log.info("[Mail] 开始发送邮件 appNo={} sender={} receivers={} subject={} attachmentCount={}",
                appNo, sender, receivers, LogSupport.summary(mailSubject),
                attachments == null ? 0 : attachments.size());

        ForestResponse<SendMailResponse> resp;
        try {
            List<ByteArrayMultipart> files = convertFiles(attachments);
            // messageContent 为可选字段，但 forest 对 null 值不生成 part，下游业务要求该 part 必须存在；null 回退空串
            String content = messageContent == null ? "" : messageContent;
            resp = mailClient.sendMail(appNo, sender, receivers, mailSubject, content, files);
        } catch (CustomException e) {
            throw e;
        } catch (Exception e) {
            log.error("[Mail] 调用邮件发送接口异常 appNo={} sender={} costMs={}",
                    appNo, sender, LogSupport.costMs(startNanos), e);
            throw new CustomException(SystemErrorCodeEnum.FOREST_ERROR, "邮件发送");
        }

        if (resp == null || !resp.isSuccess()) {
            log.error("[Mail] 邮件发送接口调用失败 appNo={} sender={} costMs={}",
                    appNo, sender, LogSupport.costMs(startNanos));
            throw new CustomException(SystemErrorCodeEnum.FOREST_ERROR, "邮件发送");
        }

        SendMailResponse result = resp.getResult();
        if (result == null) {
            log.error("[Mail] 邮件发送接口返回为空 appNo={} sender={} costMs={}",
                    appNo, sender, LogSupport.costMs(startNanos));
            throw new CustomException(SystemErrorCodeEnum.OTHER_SYSTEM_NON_RETURN_ERROR, "邮件发送");
        }

        if (!Boolean.TRUE.equals(result.getSuccess()) || !Boolean.TRUE.equals(result.getResult())) {
            String message = StrUtil.blankToDefault(result.getMessage(), "未知错误");
            log.error("[Mail] 邮件发送业务失败 appNo={} sender={} errorCode={} message={} costMs={}",
                    appNo, sender, result.getErrorCode(), LogSupport.summary(message),
                    LogSupport.costMs(startNanos));
            throw new CustomException(SystemErrorCodeEnum.EMAIL_SEND_FAILED, message);
        }

        log.info("[Mail] 邮件发送成功 appNo={} sender={} receivers={} costMs={}",
                appNo, sender, receivers, LogSupport.costMs(startNanos));
    }

    /** {@inheritDoc} */
    @Override
    public void sendPdfReportMail(String sendOper, List<String> receiverOperList,
                                  String conversationId, String sessionId, String fileName) {
        if (StrUtil.isBlank(fileName)) {
            throw new CustomException(SystemErrorCodeEnum.PARAMS_VALIAD_ERROR);
        }
        sendPdfReportMail(
                sendOper,
                receiverOperList,
                conversationId,
                sessionId,
                List.of(new ReportMailFile(sessionId, fileName, null)));
    }

    /** {@inheritDoc} */
    @Override
    public void sendPdfReportMail(String sendOper, List<String> receiverOperList,
                                  String conversationId, String sessionId, List<ReportMailFile> files) {
        long startNanos = System.nanoTime();
        if (CollUtil.isEmpty(receiverOperList) || CollUtil.isEmpty(files) || StrUtil.isBlank(conversationId)) {
            throw new CustomException(SystemErrorCodeEnum.PARAMS_VALIAD_ERROR);
        }
        log.info("[Mail] 发送报告邮件 sendOper={} receivers={} conversationId={} sessionId={} fileCount={}",
                sendOper, receiverOperList, conversationId, sessionId, files.size());

        // 1. 从 jng_chat_conversation 查会话发起人 oper_no，作为工作区归属校验依据
        String ownerOperNo = chatConversationMapper.findOperNoById(conversationId);
        if (StrUtil.isBlank(ownerOperNo)) {
            log.error("[Mail] 会话发起人为空，无法做工作区归属校验 conversationId={}", conversationId);
            throw new CustomException(SystemErrorCodeEnum.PARAMS_VALIAD_ERROR);
        }

        // 2. 逐个解析并读取文件（按解析后的 target 去重，保持传入顺序）
        List<FileAttachment> attachments = new ArrayList<>();
        Set<String> seenTargets = new LinkedHashSet<>();
        for (ReportMailFile file : files) {
            if (file == null) {
                continue;
            }
            String target = resolveReportTarget(file, sessionId);
            if (!seenTargets.add(target)) {
                continue;
            }
            attachments.add(loadAttachment(ownerOperNo, conversationId, target, file.fileName()));
        }
        if (attachments.isEmpty()) {
            throw new CustomException(SystemErrorCodeEnum.PARAMS_VALIAD_ERROR);
        }

        // 3. 邮件主题/正文标题优先取首个 PDF 文件名，无 PDF 时取首个附件文件名
        String title = this.stripAfterUnderscore(resolveTitleFileName(attachments));

        // 4. 组装邮件主题（模板中 {title} 替换）
        String mailSubject = reportSubjectTemplate.replace("{title}", title);

        // 5. 组装邮件正文（模板中 {title} 替换）
        String mailContent = reportContentTemplate.replace("{title}", title);

        // 6. 收件人列表转为逗号分隔字符串
        String receivers = String.join(",", receiverOperList);

        // 7. 一次性调用 sendMail 发送包含全部附件的单封邮件（发件人仍用外部传入的 sendOper）
        this.sendMail(appNo, sendOper, receivers, mailSubject, mailContent, attachments);
        log.info("[Mail] 报告邮件发送完成 sendOper={} conversationId={} sessionId={} attachmentCount={} costMs={}",
                sendOper, conversationId, sessionId, attachments.size(), LogSupport.costMs(startNanos));
    }

    /**
     * 解析报告邮件附件在工作区中的受控读取路径。
     * <p>
     * 优先使用显式传入的 {@code target}；未传时按 {@code sessionId} 与 {@code fileName} 拼接。
     */
    private String resolveReportTarget(ReportMailFile file, String defaultSessionId) {
        if (StrUtil.isNotBlank(file.target())) {
            return file.target().trim();
        }
        String effectiveSessionId = StrUtil.blankToDefault(file.sessionId(), defaultSessionId);
        if (StrUtil.isBlank(effectiveSessionId) || StrUtil.isBlank(file.fileName())) {
            throw new CustomException(SystemErrorCodeEnum.PARAMS_VALIAD_ERROR);
        }
        String cleanFileName = file.fileName().trim();
        if ("supervisor".equals(effectiveSessionId)) {
            return "supervisor/" + cleanFileName;
        }
        return "tasks/" + effectiveSessionId + "/output/" + cleanFileName;
    }

    /**
     * 通过工作区服务执行归属校验、路径越狱拦截并读取单个邮件附件。
     */
    private FileAttachment loadAttachment(String ownerOperNo, String conversationId,
                                          String target, String requestedFileName) {
        String displayName = StrUtil.blankToDefault(requestedFileName, target);
        try {
            SupervisorWorkspaceService.WorkspaceFileDownload download =
                    supervisorWorkspaceService.downloadFile(ownerOperNo, conversationId, target);
            String attachmentName = StrUtil.blankToDefault(requestedFileName, download.fileName());
            return FileAttachment.builder()
                    .fileName(attachmentName)
                    .fileBytes(download.bytes())
                    .build();
        } catch (IllegalArgumentException | SecurityException e) {
            log.error("[Mail] 读取报告附件失败 ownerOperNo={} conversationId={} target={}: {}",
                    ownerOperNo, conversationId, target, e.getMessage());
            throw new CustomException(SystemErrorCodeEnum.FILE_DOWNLOAD_ERROR, displayName);
        } catch (Exception e) {
            log.error("[Mail] 读取报告附件异常 ownerOperNo={} conversationId={} target={}",
                    ownerOperNo, conversationId, target, e);
            throw new CustomException(SystemErrorCodeEnum.FILE_DOWNLOAD_ERROR, displayName);
        }
    }

    /**
     * 选取用于生成邮件主题和正文标题的文件名：优先首个 PDF 文件，否则回退首个附件。
     */
    private static String resolveTitleFileName(List<FileAttachment> attachments) {
        for (FileAttachment attachment : attachments) {
            String name = attachment.getFileName();
            if (name != null && name.toLowerCase(Locale.ROOT).endsWith(".pdf")) {
                return name;
            }
        }
        return attachments.get(0).getFileName();
    }

    /**
     * 将 Service 层 POJO {@link FileAttachment} 转换为 forest 的 {@link ByteArrayMultipart}。
     * <p>
     * 空列表 / null 返回空集合，forest 不会追加任何文件 part（无附件场景）。
     * part 名固定为 {@code multipartFile}；part ContentType 固定为
     * {@code application/octet-stream}，避免 forest 按文件名猜测 MIME
     * （如 .md→text/markdown）导致下游解析异常。
     */
    private List<ByteArrayMultipart> convertFiles(List<FileAttachment> attachments) {
        if (CollUtil.isEmpty(attachments)) {
            return Collections.emptyList();
        }
        return attachments.stream()
                .filter(att -> att != null && att.getFileBytes() != null)
                .map(att -> {
                    ByteArrayMultipart mp = new ByteArrayMultipart();
                    mp.setName("multipartFile");
                    mp.setFileName(att.getFileName());
                    mp.setData(att.getFileBytes());
                    // 固定二进制附件类型，覆盖 forest 默认的按扩展名猜测逻辑
                    mp.setContentType("application/octet-stream");
                    return mp;
                })
                .toList();
    }

    /**
     * 去除文件名中 "_" 及其之后的全部文字（含扩展名），用于生成邮件主题标题。
     * 例：{@code 恒大暴雷影响分析_排查报告.pdf} -> {@code 恒大暴雷影响分析}
     */
    private static String stripAfterUnderscore(String fileName) {
        if (StrUtil.isBlank(fileName)) {
            return fileName;
        }
        return fileName.replaceAll("_.*$", "");
    }
}
