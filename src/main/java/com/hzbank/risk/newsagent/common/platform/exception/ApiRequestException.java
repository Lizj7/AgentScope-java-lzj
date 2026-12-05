package com.hzbank.risk.newsagent.common.platform.exception;

import org.springframework.http.HttpStatus;

/** ApiRequestException 业务异常，由公共异常处理器统一维护响应。 */
public class ApiRequestException extends RuntimeException {

    private final HttpStatus status;

    private final Object detail;

    /** 创建业务对象并返回处理结果。 */
    public ApiRequestException(HttpStatus status, Object detail) {
        super(String.valueOf(detail));
        this.status = status;
        this.detail = detail;
    }

    /** 读取当前对象的配置或业务属性。 */
    public HttpStatus getStatus() {
        return status;
    }

    /** 读取当前对象的配置或业务属性。 */
    public Object getDetail() {
        return detail;
    }
}
