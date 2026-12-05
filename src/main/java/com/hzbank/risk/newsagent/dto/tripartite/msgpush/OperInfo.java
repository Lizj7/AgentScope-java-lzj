package com.hzbank.risk.newsagent.dto.tripartite.msgpush;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * 消息推送（MPSS MESS0001）- 操作员信息
 *
 * @author cbow
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
@Schema(name = "MsgPushOperInfo", description = "消息推送操作员信息")
public class OperInfo {

    /**
     * 操作员编号
     */
    @Schema(description = "操作员编号")
    private String operrNo;

    /**
     * 操作员名称
     */
    @Schema(description = "操作员名称")
    private String alias;

}
