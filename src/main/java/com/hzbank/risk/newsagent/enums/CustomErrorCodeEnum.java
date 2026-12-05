package com.hzbank.risk.newsagent.enums;

import lombok.Getter;

/**
 * @author yf014
 */
@Getter
@SuppressWarnings("unused")
public enum CustomErrorCodeEnum {

    // xxx错误枚举 范围xxxxxxx~xxxxxxx
    ELASTIC_CREATE_ERROR(4014000, "Elastic增加失败！"),
    ELASTIC_RETRIEVE_ERROR(4014001, "Elastic查询失败！"),
    ELASTIC_UPDATE_ERROR(4014002, "Elastic更新失败！"),
    ELASTIC_DELETE_ERROR(4014003, "Elastic删除失败！"),

    ODS_HAND_OUT_ERROR(1387250, "ods抽数异常[{}]"),

    SYSTEM_OTHER_ERROR(9999999, "系统异常"),
    ;

    private final Integer errorCode;

    private final String message;

    CustomErrorCodeEnum(Integer errorCode, String message) {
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
        for (CustomErrorCodeEnum enums : values()) {
            if (errorCode.equals(enums.getErrorCode())) {
                return enums.getMessage();
            }
        }
        return SystemErrorCodeEnum.GLOBAL_SYS_ERROR.getMessage();
    }
}
