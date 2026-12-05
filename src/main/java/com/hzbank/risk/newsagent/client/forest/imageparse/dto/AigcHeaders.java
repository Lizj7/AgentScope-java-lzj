package com.hzbank.risk.newsagent.client.forest.imageparse.dto;

import lombok.Data;

/**
 * AIGC 中间站通用请求头（接口二 / 接口三共用）。
 * <p>
 * 接口一（AIGCQ009，multipart）通过 {@code @Form} 单独传各字段，不走此 DTO。
 *
 * @author cbow
 */
@Data
public class AigcHeaders {

    /**
     * 渠道编码
     */
    private String channelCode;

    /**
     * 场景编码
     */
    private String sceneCode;

    /**
     * 交易码：AIGCS001 / AIGCQ005
     */
    private String transCode;

    /**
     * 发送方流水号（UUID 去横杠）
     */
    private String senderJournalNo;
}
