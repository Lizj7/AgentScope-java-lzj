package com.hzbank.risk.newsagent.dto.tripartite.msgpush;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * 消息推送（MPSS MESS0001）- 业务报文体
 *
 * @author cbow
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
@Schema(name = "MsgPushBodyBusi", description = "消息推送业务报文体")
public class BodyBusi {

    /**
     * 入参实体类（插入消息信息明细）
     */
    @Schema(description = "入参实体类（插入消息信息明细）")
    private InsertTMsgInfoInputDetail insertMsgInfoInputDetail;

}
