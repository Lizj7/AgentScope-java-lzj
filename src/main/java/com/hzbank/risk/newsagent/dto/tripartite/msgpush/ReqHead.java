package com.hzbank.risk.newsagent.dto.tripartite.msgpush;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * 消息推送（MPSS MESS0001）- 请求头
 *
 * @author cbow
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
@Schema(name = "MsgPushReqHead", description = "消息推送请求头")
public class ReqHead {

    /**
     * 发起方信息
     */
    @Schema(description = "发起方信息")
    private InitiatorInfo initiatorInfo;

    /**
     * 服务方信息
     */
    @Schema(description = "服务方信息")
    private ProviderInfo providerInfo;

}
