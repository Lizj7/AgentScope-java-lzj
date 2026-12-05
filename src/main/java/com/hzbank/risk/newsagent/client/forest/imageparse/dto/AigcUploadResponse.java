package com.hzbank.risk.newsagent.client.forest.imageparse.dto;

import lombok.Data;

/**
 * AIGCQ009 文件上传响应体（完整信封）。
 * <p>
 * 成功判定：顶层 {@code success == true} 且 {@code responseCode == "000000"}；
 * 内网浏览地址取 {@code data.insideUrl}。
 *
 * @author cbow
 */
@Data
public class AigcUploadResponse {

    /**
     * 响应码，"000000" 表示成功
     */
    private String responseCode;

    /**
     * 响应消息
     */
    private String responseMsg;

    /**
     * 序列号
     */
    private String serialNumber;

    /**
     * 是否成功
     */
    private Boolean success;

    /**
     * 业务数据
     */
    private UploadData data;

    /**
     * 内层业务数据节点（命名为 UploadData 避免与 Lombok @Data 注解冲突）。
     */
    @lombok.Data
    public static class UploadData {

        /**
         * 内网浏览地址
         */
        private String insideUrl;

        /**
         * 外网浏览地址
         */
        private String outsideUrl;
    }
}
