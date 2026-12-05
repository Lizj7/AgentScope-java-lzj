package com.hzbank.risk.newsagent.dto.tripartite.msgpush;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * 消息推送（MPSS MESS0001）- 响应参数
 *
 * @author cbow
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
@Schema(name = "MsgPushResponse", description = "消息推送响应参数")
public class MsgPushResponse {

    /**
     * 响应头
     */
    @Schema(description = "响应头")
    private SysRspHead sysRspHead;

    /**
     * 公共报文体
     */
    @Schema(description = "公共报文体")
    private RspBodyBusi bodyBusi;

}
