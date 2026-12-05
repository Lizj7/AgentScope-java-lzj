package com.hzbank.risk.newsagent.util;

import com.hzbank.risk.newsagent.enums.CustomErrorCodeEnum;
import com.hzbank.risk.newsagent.enums.SystemErrorCodeEnum;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import java.io.Serializable;
import java.util.Objects;

/**
 * response 封装类
 *
 * @author yf014
 */
@Data
@Schema(description = "公共返回对象")
public class ResultObject<T> implements Serializable {

    /**
     * 错误码
     */
    @Schema(description = "错误码", type = "Integer")
    private Integer errorCode;

    /**
     * 错误信息
     */
    @Schema(description = "错误信息", type = "String")
    private String message;

    /**
     * 是否成功
     */
    @Schema(description = "是否成功", type = "Boolean")
    private Boolean success;

    /**
     * 响应体
     */
    @Schema(description = "响应体")
    private T result;

    public Boolean isSuccess() {
        return this.success;
    }

    public Boolean isFail() {
        if (Objects.isNull(this.success)) {
            return null;
        }
        return !this.success;
    }

    private ResultObject() {
        this.success = true;
    }

    private ResultObject(Integer errorCode, String message) {
        this.errorCode = errorCode;
        this.message = message;
        this.success = false;
    }

    private ResultObject(Integer errorCode, String message, Object... errorMessageArgs) {
        this.errorCode = errorCode;
        this.message = ErrorMessageUtils.analysis(message, errorMessageArgs);
        this.success = false;
    }

    private ResultObject(String message) {
        this.message = message;
        this.success = true;
    }

    private ResultObject(String message, T result) {
        this.message = message;
        this.result = result;
        this.success = true;
    }

    private ResultObject(T result) {
        this.result = result;
        this.success = true;
    }

    private ResultObject(ResultObjectBuilder<T> builder) {
        this.errorCode = builder.errorCode;
        this.message = builder.message;
        this.success = builder.success;
        this.result = builder.result;
    }

    public static <T> ResultObject<T> success() {
        return new ResultObject<>();
    }

    public static <T> ResultObject<T> success(T data) {
        return new ResultObject<>(data);
    }

    public static <T> ResultObject<T> success(String message, T data) {
        return new ResultObject<>(message, data);
    }

    public static <T> ResultObject<T> fail(Integer errorCode, String message) {
        return new ResultObject<>(errorCode, message);
    }

    public static <T> ResultObject<T> fail(Integer errorCode, String message, Object... errorMessageArgs) {
        return new ResultObject<>(errorCode, message, errorMessageArgs);
    }

    public static <T> ResultObject<T> fail(SystemErrorCodeEnum systemErrorCodeEnum) {
        return new ResultObject<>(systemErrorCodeEnum.getErrorCode(), systemErrorCodeEnum.getMessage());
    }

    public static <T> ResultObject<T> fail(SystemErrorCodeEnum systemErrorCodeEnum, Object... errorMessageArgs) {
        return new ResultObject<>(systemErrorCodeEnum.getErrorCode(), systemErrorCodeEnum.getMessage(), errorMessageArgs);
    }

    public static <T> ResultObject<T> fail(CustomErrorCodeEnum customErrorCodeEnum) {
        return new ResultObject<>(customErrorCodeEnum.getErrorCode(), customErrorCodeEnum.getMessage());
    }

    public static <T> ResultObject<T> fail(CustomErrorCodeEnum customErrorCodeEnum, Object... errorMessageArgs) {
        return new ResultObject<>(customErrorCodeEnum.getErrorCode(), customErrorCodeEnum.getMessage(), errorMessageArgs);
    }

    public static class ResultObjectBuilder<T> {

        private Integer errorCode;

        private String message;

        private Boolean success;

        private T result;

        public ResultObjectBuilder errorCode(Integer errorCode) {
            this.errorCode = errorCode;
            return this;
        }

        public ResultObjectBuilder message(String message) {
            this.message = message;
            return this;
        }

        public ResultObjectBuilder success(Boolean success) {
            this.success = success;
            return this;
        }

        public ResultObjectBuilder result(T result) {
            this.result = result;
            return this;
        }

        public ResultObject<T> build() {
            return new ResultObject<>(this);
        }

    }

    public static <T> ResultObject.ResultObjectBuilder<T> builder() {
        return new ResultObject.ResultObjectBuilder<>();
    }

}
