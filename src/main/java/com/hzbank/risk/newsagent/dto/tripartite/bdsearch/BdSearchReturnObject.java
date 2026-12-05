package com.hzbank.risk.newsagent.dto.tripartite.bdsearch;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.List;

/**
 * 百度千帆AI智能搜索 - 产品报文
 *
 * @author cbow
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
@Schema(name = "BdSearchReturnObject", description = "产品报文")
public class BdSearchReturnObject {

    /**
     * 错误代码，当发生异常时返回
     */
    @Schema(description = "错误代码，当发生异常时返回")
    private String code;

    /**
     * 错误描述，当发生异常时返回
     */
    @Schema(description = "错误描述，当发生异常时返回")
    private String message;

    /**
     * 模型回答参考引用内容
     */
    @Schema(description = "模型回答参考引用内容")
    private List<BdSearchReference> references;

    /**
     * 请求 request_id
     */
    @Schema(description = "请求request_id")
    private String requestId;

}
