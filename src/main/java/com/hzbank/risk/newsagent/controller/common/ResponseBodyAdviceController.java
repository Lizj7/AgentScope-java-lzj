package com.hzbank.risk.newsagent.controller.common;

import cn.hutool.core.util.StrUtil;
import com.hzbank.risk.newsagent.util.MdcUtils;
import com.hzbank.risk.newsagent.util.ResultObject;
import lombok.RequiredArgsConstructor;
import org.jetbrains.annotations.NotNull;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.core.MethodParameter;
import org.springframework.http.MediaType;
import org.springframework.http.converter.HttpMessageConverter;
import org.springframework.http.server.ServerHttpRequest;
import org.springframework.http.server.ServerHttpResponse;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.servlet.mvc.method.annotation.ResponseBodyAdvice;

import java.util.Objects;

/**
 * tomcat 的 access 日志获取返回头信息
 * 1.对接 UMS 需要的系统错误码，增加头 x-ums-code ，值 ResultObject.getErrorCode()
 * 2.链路跟踪需要的 traceId ，增加头 trace-id ，值 MdcUtils.getTraceId()
 *
 * @author yf014
 */
@RestControllerAdvice
@RequiredArgsConstructor(onConstructor = @__(@Autowired))
public class ResponseBodyAdviceController implements ResponseBodyAdvice<Object> {

    private static final String X_UMS_CODE = "x-ums-code";

    private static final String TRACE_ID = "trace-id";

    /** 仅处理统一响应体。 */
    @Override
    public boolean supports(MethodParameter methodParameter,
                            @NotNull Class<? extends HttpMessageConverter<?>> converterType) {
        // 这里false的话，就不会执行下面的beforeBodyWrite
        return methodParameter.getParameterType() == ResultObject.class;
    }

    /** 补齐错误码并覆盖同名追踪头，避免重复响应头。 */
    @Override
    public Object beforeBodyWrite(Object object, @NotNull MethodParameter methodParameter, @NotNull MediaType mediaType,
                                  @NotNull Class<? extends HttpMessageConverter<?>> converterType,
                                  @NotNull ServerHttpRequest serverHttpRequest,
                                  @NotNull ServerHttpResponse serverHttpResponse) {
        // 对接 UMS 需要的系统错误码，增加头 x-ums-code ，值 ResultObject.getErrorCode()
        if (object instanceof ResultObject<?> resultObject && mediaType.isCompatibleWith(MediaType.APPLICATION_JSON)) {
            Integer errorCode = resultObject.getErrorCode();
            if (Objects.nonNull(errorCode)) {
                serverHttpResponse.getHeaders().add(X_UMS_CODE, String.valueOf(errorCode));
            }
        }
        // 链路跟踪需要的 traceId ，增加头 trace-id ，值 MdcUtils.getTraceId()
        String traceId = MdcUtils.getTraceId();
        if (StrUtil.isNotBlank(traceId)) {
            serverHttpResponse.getHeaders().set(TRACE_ID, traceId);
        }
        return object;
    }

}
