package com.hzbank.risk.newsagent.dto.tripartite.msgpush;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * 消息推送（MPSS MESS0001）- 发起方信息
 *
 * @author cbow
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
@Schema(name = "MsgPushInitiatorInfo", description = "消息推送发起方信息")
public class InitiatorInfo {

    /**
     * 调用方子系统编码，比如: mpev
     */
    @Schema(description = "调用方子系统编码，比如: mpev")
    private String initrChnlNo;

}
