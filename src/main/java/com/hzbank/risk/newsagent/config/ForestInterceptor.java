package com.hzbank.risk.newsagent.config;

import cn.hutool.core.util.StrUtil;
import com.dtflys.forest.http.ForestRequest;
import com.dtflys.forest.interceptor.Interceptor;
import com.hzbank.risk.newsagent.util.MdcUtils;
import com.hzbank.risk.newsagent.util.TokenUtils;
import jakarta.servlet.http.HttpServletRequest;
import lombok.extern.slf4j.Slf4j;
import org.springframework.web.context.request.RequestAttributes;
import org.springframework.web.context.request.RequestContextHolder;
import org.springframework.web.context.request.ServletRequestAttributes;

import java.util.Objects;

/**
 * forest 接口 转发 token 和 trace
 *
 * @author yf014
 */
@Slf4j
@SuppressWarnings("unused")
public class ForestInterceptor<T> implements Interceptor<T> {

    /**
     * header过滤签名
     */
    private static final String JWT_HEADER = "Token";

    private static final String TRACEPARENT = "traceparent";

    private static final String ZIPKIN_TRACE_ID = "X-B3-TraceId";

    private static final String ZIPKIN_SPAN_ID = "X-B3-SpanId";

    private static final String ZIPKIN_SAMPLED = "X-B3-Sampled";

    private static final String ZIPKIN_SAMPLED_VALUE = "1";

    @Override
    public boolean beforeExecute(ForestRequest forestRequest) {
        addToken(forestRequest);
        addTrace(forestRequest);
        return true;
    }

    private void addToken(ForestRequest<?> forestRequest) {
        RequestAttributes requestAttributes = RequestContextHolder.getRequestAttributes();
        if (Objects.isNull(requestAttributes)) {
            return;
        }
        if (requestAttributes instanceof ServletRequestAttributes servletRequestAttributes) {
            HttpServletRequest httpServletRequest = servletRequestAttributes.getRequest();
            String token = TokenUtils.getToken(httpServletRequest);
            if (StrUtil.isNotBlank(token)) {
                forestRequest.addHeader(JWT_HEADER, token);
            }
        }
    }

    private void addTrace(ForestRequest<?> forestRequest) {
        String traceId = MdcUtils.getTraceId(), spanId = MdcUtils.getSpanId();
        if (StrUtil.isBlank(traceId) || StrUtil.isBlank(spanId)) {
            return;
        }
        String traceparent = MdcUtils.getTraceparent(traceId, spanId);
        forestRequest.addHeader(TRACEPARENT, traceparent);
        forestRequest.addHeader(ZIPKIN_TRACE_ID, traceId);
        forestRequest.addHeader(ZIPKIN_SPAN_ID, spanId);
        forestRequest.addHeader(ZIPKIN_SAMPLED, ZIPKIN_SAMPLED_VALUE);
    }

}