package com.hzbank.risk.newsagent.dto.tripartite.bdsearch;

import com.fasterxml.jackson.annotation.JsonInclude;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * 百度千帆AI智能搜索 - 下游请求报文载体
 * <p>
 * 产品编号：publicBdSearch，通过 query 全网召回相关网页。
 * <p>
 * 注意：本类为 Forest client 下发下游的完整报文载体，对外入参以 {@link BdSearchMcpRequest} 为准，
 * 故除 params 外其余字段均 @Schema(hidden = true) 不在 Swagger 中展示。
 * <p>
 * Forest 默认使用 NON_NULL 序列化（null 字段会被丢弃），而下游网关要求报文与准入约定完全一致，
 * 故此处强制 ALWAYS，保证所有字段（含空值）都随报文下发，避免必填字段缺失导致 D20002。
 *
 * @author cbow
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
@JsonInclude(JsonInclude.Include.ALWAYS)
@Schema(name = "BdSearchRequestBody", description = "百度千帆AI智能搜索下游报文载体（不直接对外暴露）")
public class BdSearchRequestBody {

    /**
     * 是否使用原始报文，true则返回厂商的原始报文数据；false或null则不返回
     */
    @Schema(hidden = true)
    private Boolean useOriginalMsg;

    /**
     * 应用标识，和申请准入时填写值保持一致
     */
    @Schema(hidden = true)
    private String actualAppName;

    /**
     * 下游系统标识，和申请准入时填写值保持一致
     */
    @Schema(hidden = true)
    private String appId;

    /**
     * 业务流水号
     */
    @Schema(hidden = true)
    private String bizFlowNo;

    /**
     * 业务类型，和申请准入时填写值保持一致
     */
    @Schema(hidden = true)
    private String bizType;

    /**
     * 业务部门标识，和申请准入时填写值保持一致
     */
    @Schema(hidden = true)
    private String depart;

    /**
     * 指定调用接口编号，可不填
     */
    @Schema(hidden = true)
    private String interfaceNo;

    /**
     * 业务参数
     */
    @Schema(description = "业务参数")
    private BdSearchParams params;

    /**
     * 产品编号，固定值为 publicBdSearch
     */
    @Schema(hidden = true)
    private String productNo;

    /**
     * 请求流水号
     */
    @Schema(hidden = true)
    private String reqFlowNo;

    /**
     * 请求时间，如 2024-10-21 11:19:03
     */
    @Schema(hidden = true)
    private String requestDate;

    /**
     * 业务场景标识，必须与提交准入时填写的值保持一致
     */
    @Schema(hidden = true)
    private String scene;

    /**
     * 是否使用缓存，原则上需要设置为 true
     */
    @Schema(hidden = true)
    private Boolean useCache;

    /**
     * 查询人id
     */
    @Schema(hidden = true)
    private String userId;

}
