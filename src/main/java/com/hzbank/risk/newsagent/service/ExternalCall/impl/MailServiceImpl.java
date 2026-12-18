package com.hzbank.risk.newsagent.service.ExternalCall.impl;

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

import java.util.Collections;
import java.util.List;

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

    @Override
    public void sendMail(String appNo, String sender, String receivers,
                         String mailSubject, String messageContent,
                         List<FileAttachment> attachments) {
        log.info("[Mail] 开始发送邮件 appNo={} sender={} receivers={} subject={}",
                appNo, sender, receivers, mailSubject);

        ForestResponse<SendMailResponse> resp;
        try {
            List<ByteArrayMultipart> files = convertFiles(attachments);
            // messageContent 为可选字段，但 forest 对 null 值不生成 part，下游业务要求该 part 必须存在；null 回退空串
            String content = messageContent == null ? "" : messageContent;
            resp = mailClient.sendMail(appNo, sender, receivers, mailSubject, content, files);
        } catch (CustomException e) {
            throw e;
        } catch (Exception e) {
            log.error("[Mail] 调用邮件发送接口异常 appNo={} sender={}", appNo, sender, e);
            throw new CustomException(SystemErrorCodeEnum.FOREST_ERROR, "邮件发送");
        }

        if (resp == null || !resp.isSuccess()) {
            log.error("[Mail] 邮件发送接口调用失败 appNo={} sender={}", appNo, sender);
            throw new CustomException(SystemErrorCodeEnum.FOREST_ERROR, "邮件发送");
        }

        SendMailResponse result = resp.getResult();
        if (result == null) {
            log.error("[Mail] 邮件发送接口返回为空 appNo={} sender={}", appNo, sender);
            throw new CustomException(SystemErrorCodeEnum.OTHER_SYSTEM_NON_RETURN_ERROR, "邮件发送");
        }

        if (!Boolean.TRUE.equals(result.getSuccess()) || !Boolean.TRUE.equals(result.getResult())) {
            String message = StrUtil.blankToDefault(result.getMessage(), "未知错误");
            log.error("[Mail] 邮件发送业务失败 appNo={} sender={} errorCode={} message={}",
                    appNo, sender, result.getErrorCode(), message);
            throw new CustomException(SystemErrorCodeEnum.EMAIL_SEND_FAILED, message);
        }

        log.info("[Mail] 邮件发送成功 appNo={} sender={} receivers={}", appNo, sender, receivers);
    }

    @Override
    public void sendPdfReportMail(String sendOper, List<String> receiverOperList,
                                  String conversationId, String sessionId, String fileName) {
        if (CollUtil.isEmpty(receiverOperList)) {
            throw new CustomException(SystemErrorCodeEnum.PARAMS_VALIAD_ERROR);
        }
        log.info("[Mail] 发送PDF报告邮件 sendOper={} receivers={} conversationId={} sessionId={} fileName={}",
                sendOper, receiverOperList, conversationId, sessionId, fileName);

        // 1. 从 jng_chat_conversation 查会话发起人 oper_no，作为工作区归属校验依据
        String ownerOperNo = chatConversationMapper.findOperNoById(conversationId);
        if (StrUtil.isBlank(ownerOperNo)) {
            log.error("[Mail] 会话发起人为空，无法做工作区归属校验 conversationId={}", conversationId);
            throw new CustomException(SystemErrorCodeEnum.PARAMS_VALIAD_ERROR);
        }

        // 2. 拼子任务 output 目录下的可读路径
        String target = "tasks/" + sessionId + "/output/" + fileName;

        // 3. 通过工作区服务读取文件字节（含归属校验与路径越狱拦截，归属人取会话发起人）
        byte[] fileBytes;
        try {
            fileBytes = supervisorWorkspaceService.readFileBytes(ownerOperNo, conversationId, target);
        } catch (IllegalArgumentException | SecurityException e) {
            log.error("[Mail] 读取PDF报告文件失败 ownerOperNo={} conversationId={} target={}: {}",
                    ownerOperNo, conversationId, target, e.getMessage());
            throw new CustomException(SystemErrorCodeEnum.FILE_DOWNLOAD_ERROR, fileName);
        } catch (Exception e) {
            log.error("[Mail] 读取PDF报告文件异常 ownerOperNo={} conversationId={} target={}",
                    ownerOperNo, conversationId, target, e);
            throw new CustomException(SystemErrorCodeEnum.FILE_DOWNLOAD_ERROR, fileName);
        }

        // 4. 构建附件
        FileAttachment attachment = FileAttachment.builder()
                .fileName(fileName)
                .fileBytes(fileBytes)
                .build();

        String title = this.stripAfterUnderscore(fileName);

        // 5. 组装邮件主题（模板中 {title} 替换）
        String mailSubject = reportSubjectTemplate.replace("{title}", title);

        // 6. 组装邮件正文（模板中 {title} 替换）
        String mailContent = reportContentTemplate.replace("{title}", title);

        // 7. 收件人列表转为逗号分隔字符串
        String receivers = String.join(",", receiverOperList);

        // 8. 调用 sendMail 发送（发件人仍用外部传入的 sendOper）
        this.sendMail(appNo, sendOper, receivers, mailSubject, mailContent, Collections.singletonList(attachment));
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
