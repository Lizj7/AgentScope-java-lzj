package com.hzbank.risk.newsagent.service.ExternalCall;

import com.hzbank.risk.newsagent.client.forest.mail.dto.FileAttachment;

import java.util.List;

/**
 * 邮件发送服务。
 * <p>
 * 对接统一邮件服务 {@code /sys/mail/sendMail}，以 multipart/form-data 方式向指定收件人发送带附件的邮件。
 *
 * @author cbow
 */
public interface MailService {

    /**
     * 发送邮件（带附件）
     * <p>
     * 发件人须已在邮箱配置表中完成配置（邮箱 + 密码均非空），否则下游返回业务错误码；
     * 收件人已单独配置邮箱则用配置地址，未配置则默认拼接为 {@code {操作员号}@hzbank.com}。
     *
     * @param appNo          应用编号
     * @param sender         发件人操作员号
     * @param receivers      收件人操作员号，多个用英文逗号分隔
     * @param mailSubject    邮件主题
     * @param messageContent 邮件正文内容，可空
     * @param attachments    附件列表，可空或空列表
     * @throws com.hzbank.risk.newsagent.util.CustomException 网络异常或下游业务失败时抛出
     */
    void sendMail(String appNo, String sender, String receivers,
                  String mailSubject, String messageContent,
                  List<FileAttachment> attachments);

    /**
     * 发送 PDF 报告邮件：从子任务 output 目录读取 PDF 文件作为附件发送给收件人。
     * <p>
     * 文件路径约定：{@code workspaces/<operNo>/<conversationId>/tasks/<sessionId>/output/<fileName>}，
     * 通过 {@link com.hzbank.risk.newsagent.service.platform.SupervisorWorkspaceService#readFileBytes}
     * 执行归属校验与路径越狱拦截后读取文件字节；归属校验的操作员号取自
     * {@code jng_chat_conversation.oper_no}（会话发起人），而非外部传入的 sendOper。
     *
     * @param sendOper         发件人操作员号（仅用于邮件发件人，不做工作区归属校验）
     * @param receiverOperList 收件人操作员号列表
     * @param conversationId   会话ID
     * @param sessionId        任务ID（子智能体会话ID）
     * @param fileName         文件名（含扩展名，如 report.pdf）
     * @throws com.hzbank.risk.newsagent.util.CustomException 文件不存在或邮件发送失败时抛出
     */
    void sendPdfReportMail(String sendOper, List<String> receiverOperList,
                           String conversationId, String sessionId, String fileName);

    /**
     * 发送报告邮件（支持多附件同封发送）。
     * <p>
     * 对每个待发送文件解析工作区受控路径（优先使用 {@link ReportMailFile#target()}，
     * 否则按 {@code sessionId} 与 {@code fileName} 拼接），执行归属校验、路径越狱拦截并按解析路径去重后，
     * 作为多个附件一次性发送单封邮件。
     *
     * @param sendOper         发件人操作员号（仅用于邮件发件人，不做工作区归属校验）
     * @param receiverOperList 收件人操作员号列表
     * @param conversationId   会话ID
     * @param sessionId        默认任务ID（当条目未指定 sessionId 且未指定 target 时使用）
     * @param files            待发送文件列表
     * @throws com.hzbank.risk.newsagent.util.CustomException 参数无效、文件不存在或邮件发送失败时抛出
     */
    void sendPdfReportMail(String sendOper, List<String> receiverOperList,
                           String conversationId, String sessionId, List<ReportMailFile> files);

    /**
     * 报告邮件附件描述对象。
     *
     * @param sessionId 文件所属任务会话ID（{@code supervisor} 表示主智能体目录）
     * @param fileName  文件名（含扩展名）
     * @param target    工作区受控可读路径（可选，优先于 sessionId/fileName 拼接）
     */
    record ReportMailFile(String sessionId, String fileName, String target) {}
}
