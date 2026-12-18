package com.hzbank.risk.newsagent.client.forest.mail.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * 邮件附件 POJO。
 * <p>
 * Service 层使用此 POJO 描述待发送的附件，避免直接依赖 forest 的 {@code ByteArrayMultipart}；
 * 在 {@code MailServiceImpl} 中转换为 {@link com.dtflys.forest.multipart.ByteArrayMultipart} 后交给 client 发送。
 *
 * @author cbow
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class FileAttachment {

    /**
     * 文件名（含扩展名），如 report.pdf
     */
    private String fileName;

    /**
     * 文件字节内容
     */
    private byte[] fileBytes;
}
