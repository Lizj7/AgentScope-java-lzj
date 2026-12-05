package com.hzbank.risk.newsagent.dto.tripartite.msgpush;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * 消息推送（MPSS MESS0001）- 响应头
 *
 * @author cbow
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
@Schema(name = "SysRspHead", description = "消息推送响应头")
public class SysRspHead {

    /**
     * 响应码
     */
    @Schema(description = "响应码")
    private String code;

    /**
     * 响应描述
     */
    @Schema(description = "响应描述")
    private String message;

    /**
     * 响应时间
     */
    @Schema(description = "响应时间")
    private String expandMsg;

}
