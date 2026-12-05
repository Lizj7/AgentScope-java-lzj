package com.hzbank.risk.newsagent.dto.tripartite.msgpush;

import com.fasterxml.jackson.annotation.JsonInclude;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * 消息推送（MPSS MESS0001）- 下游请求报文载体
 * <p>
 * 接口地址：/mpss/mpev/MESS0001/v1.0.0，交易码 MES50001。
 * <p>
 * Forest 默认使用 NON_NULL 序列化（null 字段会被丢弃），而下游要求必填字段必须随报文下发，
 * 故此处强制 ALWAYS，保证所有字段（含空值）都随报文下发，避免必填字段缺失导致下游报错。
 *
 * @author cbow
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
@JsonInclude(JsonInclude.Include.ALWAYS)
@Schema(name = "MsgPushRequestBody", description = "消息推送下游请求报文载体")
public class MsgPushRequestBody {

    /**
     * 请求头
     */
    @Schema(description = "请求头")
    private ReqHead reqHead;

    /**
     * 公共报文体
     */
    @Schema(description = "公共报文体")
    private BodyPub bodyPub;

       /**
     * 业务报文体
     */
    @Schema(description = "业务报文体")
    private BodyBusi bodyBusi;

}
