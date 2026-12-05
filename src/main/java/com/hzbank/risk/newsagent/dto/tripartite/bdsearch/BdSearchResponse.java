package com.hzbank.risk.newsagent.dto.tripartite.bdsearch;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * 百度千帆AI智能搜索 - 响应参数
 *
 * @author cbow
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
@Schema(name = "BdSearchResponse", description = "百度千帆AI智能搜索响应参数")
public class BdSearchResponse {

    /**
     * 失败接口信息
     */
    @Schema(description = "失败接口信息")
    private String errorInterMsg;

    /**
     * 错误码
     */
    @Schema(description = "错误码")
    private String exceptionCode;

    /**
     * 错误描述
     */
    @Schema(description = "错误描述")
    private String exceptionMsg;

    /**
     * 内部流水号
     */
    @Schema(description = "内部流水号")
    private String innerSerial;

    /**
     * 下游请求时间
     */
    @Schema(description = "下游请求时间")
    private String requestDate;

    /**
     * 系统响应时间
     */
    @Schema(description = "系统响应时间")
    private String responseDate;

    /**
     * 产品报文
     */
    @Schema(description = "产品报文")
    private BdSearchReturnObject returnObject;

    /**
     * 成功标识 true or false
     */
    @Schema(description = "成功标识 true or false")
    private String success;

}
