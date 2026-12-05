package com.hzbank.risk.newsagent.dto.tripartite.msgpush;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * 消息推送（MPSS MESS0001）- 服务方信息
 *
 * @author cbow
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
@Schema(name = "MsgPushProviderInfo", description = "消息推送服务方信息")
public class ProviderInfo {

    /**
     * 接口交易码，固定值 MES50001
     */
    @Schema(description = "接口交易码，固定值 MES50001")
    private String servSysTransCd;

}
