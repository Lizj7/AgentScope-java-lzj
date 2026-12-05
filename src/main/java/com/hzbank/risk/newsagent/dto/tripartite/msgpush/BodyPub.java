package com.hzbank.risk.newsagent.dto.tripartite.msgpush;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * 消息推送（MPSS MESS0001）- 公共报文体
 *
 * @author cbow
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
@Schema(name = "MsgPushBodyPub", description = "消息推送公共报文体")
public class BodyPub {

    /**
     * 操作员信息
     */
    @Schema(description = "操作员信息")
    private OperInfo operInfo;



}
