package com.hzbank.risk.newsagent.dto.tripartite.msgpush;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.List;

/**
 * 消息推送（MPSS MESS0001）- 入参实体类（插入消息信息明细）
 *
 * @author cbow
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
@Schema(name = "MsgPushInsertTMsgInfoInputDetail", description = "消息推送入参实体类")
public class InsertTMsgInfoInputDetail {

    /**
     * 批次号，送值时保证每个批次号唯一
     */
    @Schema(description = "批次号，送值时保证每个批次号唯一")
    private String batNo;

    /**
     * 消息信息集合对象
     */
    @Schema(description = "消息信息集合对象")
    private List<ListBsMsgInfo> listBsMsgInfo;

}
