package com.hzbank.risk.newsagent.client.forest.mail;

import com.dtflys.forest.annotation.BaseRequest;
import com.dtflys.forest.annotation.DataFile;
import com.dtflys.forest.annotation.DataParam;
import com.dtflys.forest.annotation.Post;
import com.dtflys.forest.http.ForestResponse;
import com.dtflys.forest.multipart.ByteArrayMultipart;
import com.hzbank.risk.newsagent.client.forest.mail.dto.SendMailResponse;

import java.util.List;

/**
 * 邮件发送客户端。
 * <p>
 * 对接统一邮件服务 {@code /sys/mail/sendMail}，以 multipart/form-data 方式提交文本参数与附件。
 * 成功判定：响应体 {@code success == true} 且 {@code result == true}；
 * 失败时 {@code errorCode} 携带业务错误码（3001029~3001032）。
 *
 * @author cbow
 */
@BaseRequest(baseURL = "${riskAuth.url}")
public interface MailClient {

    /**
     * 发送邮件（带附件）
     *
     * <p>
     * multipart 绑定说明：文本字段使用 {@code @DataParam}（text part），
     * 附件使用 {@code @DataFile}（file part，part 名固定为 {@code multipartFile}）；
     * 不可对 multipart 请求使用 {@code @FormBody}（其生命周期强制要求
     * application/x-www-form-urlencoded，否则抛 ForestRuntimeException）。
     * <p>
     * 注意：文本字段传 null 时 forest 不会生成对应 part（null 值被跳过），
     * 调用方需自行回退空串以保证可选字段 part 存在；
     * 附件 part 的 ContentType 由 Service 层固定为 application/octet-stream。
     *
     * @param appNo          应用编号
     * @param sender         发件人操作员号
     * @param receivers      收件人操作员号，多个用英文逗号分隔
     * @param mailSubject    邮件主题
     * @param messageContent 邮件正文内容，可为空串但不应为 null（null 将导致 part 缺失）
     * @param files          附件列表，可空；每个元素的 name 为 multipartFile、fileName 为原始文件名
     * @return 统一返回体，{@code result == true} 表示发送成功
     */
    @Post(url = "/sys/mail/sendMail", contentType = "multipart/form-data", dataType = "json")
    ForestResponse<SendMailResponse> sendMail(
            @DataParam("appNo") String appNo,
            @DataParam("sender") String sender,
            @DataParam("receivers") String receivers,
            @DataParam("mailSubject") String mailSubject,
            @DataParam("messageContent") String messageContent,
            @DataFile("multipartFile") List<ByteArrayMultipart> files);
}
