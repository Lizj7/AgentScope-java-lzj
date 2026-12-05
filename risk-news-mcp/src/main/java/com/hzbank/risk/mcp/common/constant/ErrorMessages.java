package com.hzbank.risk.mcp.common.constant;

/** 统一维护中文错误消息，接口代码和技术协议字段保持原契约。 */
public final class ErrorMessages {

    /** MCP_PLATFORM_BASE_URL 必须为不含凭据的 HTTP(S) 服务地址。 */
    public static final String MCP_PLATFORM_BASE_URL_MUST_BE_AN_HTTP_S_ORIGIN_WITHOUT_CREDENTIALS =
            "MCP_PLATFORM_BASE_URL 必须为不含凭据的 HTTP(S) 服务地址";

    /** 必须配置 MCP_PLATFORM_DATA_TOKEN。 */
    public static final String MCP_PLATFORM_DATA_TOKEN_IS_REQUIRED = "必须配置 MCP_PLATFORM_DATA_TOKEN";

    /** 平台数据接口暂时不可用。 */
    public static final String PLATFORM_DATA_API_UNAVAILABLE = "平台数据接口暂时不可用";

    /** 平台数据接口返回了空响应。 */
    public static final String PLATFORM_DATA_API_RETURNED_AN_EMPTY_RESPONSE =
            "平台数据接口返回了空响应";

    /** 平台数据接口请求失败。 */
    public static final String PLATFORM_DATA_API_REQUEST_FAILED = "平台数据接口请求失败";

    /** 无效的数据查询参数。 */
    public static final String INVALID_DATA_QUERY_PARAMETERS = "无效的数据查询参数";

    /** 创建业务对象并返回处理结果。 */
    private ErrorMessages() {}
}
