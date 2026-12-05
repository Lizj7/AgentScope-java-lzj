package com.hzbank.risk.newsagent.enums;

import lombok.Getter;

/**
 * 系统异常 一般是全局异常、拦截器、工具类、数据库、IO异常
 *
 * @author yf014
 */
@Getter
@SuppressWarnings("unused")
public enum SystemErrorCodeEnum {

    // 系统异常
    GLOBAL_SYS_ERROR(1000001, "系统异常！提示：{}"),
    PARAMS_VALIAD_ERROR(1000002, "参数检验异常！"),
    USER_TOKEN_EXPIRE(1000003, "Token已失效，请重新登录！"),
    CREATE_ERROR(1000004, "{}：新增失败！"),
    RETRIEVE_ERROR(1000005, "{}：查询失败！"),
    UPDATE_ERROR(1000006, "{}：更新失败！"),
    DELETE_ERROR(1000007, "{}：删除失败！"),
    RETRIEVE_MENU_ERROR(1000008, "查询菜单失败！"),
    UNSUPPORTED_ENCODING_ERROR(1000009, "转码失败！"),
    CREATE_SERIAL_NO_ERROR(1000010, "生成序列号失败！"),
    CREATE_ERROR_DATA_EXITS(1000011, "{}：根据唯一索引查询记录已存在，新增失败！"),

    // 文件异常
    CUSTOM_HANDLENO_NOT_FOUND(1000101, "文件处理器不存在！"),
    FILE_NAME_EXCEED_MAX_LENGTH(1000102, "{}文件名长度超过限制，当前大小：[{}]，限制大小：[{}]！"),
    FILE_SIZE_EXCEED_MAX_LENGTH(1000103, "{}文件大小超过限制，文件大小：[{}]，限制大小：[{}]！"),
    FILE_TYPE_NOT_MATCH(1000104, "上传文件类型不匹配！"),
    CUSTOM_HANDLENO_NON_EXISTENT(1000105, "文件处理器编号为空！"),
    FILE_UPLOAD_ERROR(1000106, "文件上传失败！"),
    FILE_DOWNLOAD_ERROR(1000107, "文件下载失败！"),
    FILE_DELETE_ERROR(1000108, "文件删除失败！"),
    FILE_IS_NULL(1000109, "没有上传文件！"),
    FILE_RETRIEVE_ERROR(1000110, "文件查询失败！"),
    FILE_CONTENT_ID_ERROR(1000111, "文件上传模型内容码不存在！"),

    // 查询条件异常
    QUERY_WRAPPER(1000201, "字段：{}，按规则填这么难吗？"),

    // feign接口异常
    FEIGN_ERROR(1000301, "feign接口异常！"),

    // forest接口异常
    FOREST_ERROR(1000311, "forest接口异常！"),

    // 入参存在危险敏感词
    SENSITIVE_WORDS_ERROR(1000401, "入参存在危险敏感词！"),

    // 入参url或参数异常
    URL_ERROR(1000501, "入参URL路径或参数异常，请仔细核对！"),

    // 其它系统异常
    OTHER_SYSTEM_ERROR(1999998, "{}系统报错，错误码：{}，错误信息：{}"),
    OTHER_SYSTEM_NON_RETURN_ERROR(1999999, "{}系统接口返回值为空！"),

    // 断路器异常
    SENTINEL_FLOW_ERROR(2000001, "断路器限流-异常！"),
    SENTINEL_DEGRADE_ERROR(2000002, "断路器降级-异常！"),
    SENTINEL_PARAM_FLOW_ERROR(2000003, "断路器热点-异常！"),
    SENTINEL_SYSTEM_BLOCK_ERROR(2000004, "断路器系统规则-异常！"),
    SENTINEL_AUTHORITY_ERROR(2000005, "断路器认证-异常！"),
    ;

    private final Integer errorCode;

    private final String message;

    SystemErrorCodeEnum(Integer errorCode, String message) {
        this.errorCode = errorCode;
        this.message = message;
    }

    /**
     * 根据错误码查询错误信息
     *
     * @param errorCode 错误码
     * @return 返回
     */
    public static String getMessageByErrorCode(Integer errorCode) {
        for (SystemErrorCodeEnum enums : values()) {
            if (errorCode.equals(enums.getErrorCode())) {
                return enums.getMessage();
            }
        }
        return SystemErrorCodeEnum.GLOBAL_SYS_ERROR.getMessage();
    }
}
