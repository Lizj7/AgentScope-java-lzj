package com.hzbank.risk.newsagent.client.forest.mail.dto;

import lombok.Data;

/**
 * 发送邮件接口响应体。
 * <p>
 * 对应统一返回体 {@code ApiResultResponse<Boolean>}：
 * <ul>
 *   <li>{@code success == true} 且 {@code result == true} 表示发送成功；</li>
 *   <li>失败时 {@code errorCode} 携带业务错误码，{@code message} 携带可读提示。</li>
 * </ul>
 *
 * @author cbow
 */
@Data
public class SendMailResponse {

    /**
     * 是否成功
     */
    private Boolean success;

    /**
     * 错误码（失败时返回），如 3001029 / 3001030 / 3001031 / 3001032
     */
    private String errorCode;

    /**
     * 提示信息
     */
    private String message;

    /**
     * 业务结果，发送成功为 true
     */
    private Boolean result;
}
