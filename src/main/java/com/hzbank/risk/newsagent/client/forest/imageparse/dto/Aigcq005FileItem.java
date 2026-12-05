package com.hzbank.risk.newsagent.client.forest.imageparse.dto;

import com.alibaba.fastjson2.annotation.JSONField;
import lombok.Data;

/**
 * AIGCQ005 图像识别请求中的文件项。
 * <p>
 * 单个图像引用，传输方式为远程 URL（S3）。
 * 字段名含下划线，使用 {@link JSONField} 映射为 snake_case。
 *
 * @author cbow
 */
@Data
public class Aigcq005FileItem {

    /**
     * 文件类型，固定 image
     */
    private String type;

    /**
     * 传输方式，固定 remote_url
     */
    @JSONField(name = "transfer_method")
    private String transferMethod;

    /**
     * 文件来源，固定 S3
     */
    @JSONField(name = "file_source")
    private String fileSource;

    /**
     * 文件访问 URL（AIGCQ009 上传后返回的 insideUrl）
     */
    private String url;
}
