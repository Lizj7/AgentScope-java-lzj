package com.hzbank.risk.newsagent.dto.tripartite.msgpush;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * 消息推送（MPSS MESS0001）- 响应公共报文体
 * <p>
 * 文档未给出 bodyBusi 的具体字段结构，先用 Object 承接原始报文，后续按实际联调结果细化。
 *
 * @author cbow
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
@Schema(name = "RspBodyBusi", description = "消息推送响应公共报文体")
public class RspBodyBusi {

    /**
     * 响应数据（文档未给出具体结构，暂用 Object 承接）
     */
    @Schema(description = "批次号")
    private String batNo;

}
