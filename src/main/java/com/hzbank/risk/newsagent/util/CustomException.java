package com.hzbank.risk.newsagent.util;

import com.hzbank.risk.newsagent.enums.CustomErrorCodeEnum;
import com.hzbank.risk.newsagent.enums.SystemErrorCodeEnum;
import lombok.Data;
import lombok.EqualsAndHashCode;

/**
 * 自定义异常
 *
 * @author yf014
 */
@Data
@EqualsAndHashCode(callSuper = true)
@SuppressWarnings("unused")
public class CustomException extends RuntimeException {

    /**
     * 错误码
     */
    private Integer errorCode;

    /**
     * 错误信息
     */
    private String errorMessage;

    public CustomException() {
    }

    public CustomException(String errorMessage) {
        super(errorMessage);
    }

    public CustomException(Integer errorCode, String errorMessage) {
        super(errorMessage);
        this.errorCode = errorCode;
        this.errorMessage = errorMessage;
    }

    public CustomException(Integer errorCode, String errorMessage, Throwable cause) {
        super(errorMessage, cause);
        this.errorCode = errorCode;
        this.errorMessage = errorMessage;
    }

    public CustomException(SystemErrorCodeEnum systemErrorCodeEnum) {
        super(systemErrorCodeEnum.getMessage());
        this.errorCode = systemErrorCodeEnum.getErrorCode();
        this.errorMessage = systemErrorCodeEnum.getMessage();
    }

    public CustomException(SystemErrorCodeEnum systemErrorCodeEnum, Object... errorMessageArgs) {
        this.errorCode = systemErrorCodeEnum.getErrorCode();
        this.errorMessage = ErrorMessageUtils.analysis(systemErrorCodeEnum.getMessage(), errorMessageArgs);
    }

    public CustomException(CustomErrorCodeEnum customErrorCodeEnum) {
        super(customErrorCodeEnum.getMessage());
        this.errorCode = customErrorCodeEnum.getErrorCode();
        this.errorMessage = customErrorCodeEnum.getMessage();
    }

    public CustomException(CustomErrorCodeEnum customErrorCodeEnum, Object... errorMessageArgs) {
        this.errorCode = customErrorCodeEnum.getErrorCode();
        this.errorMessage = ErrorMessageUtils.analysis(customErrorCodeEnum.getMessage(), errorMessageArgs);
    }

    @Override
    public String getMessage() {
        return this.errorMessage;
    }

}
