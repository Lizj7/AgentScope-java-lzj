package com.hzbank.risk.newsagent.config;

import cn.hutool.core.util.StrUtil;
import com.hzbank.risk.newsagent.util.MdcUtils;
import com.hzbank.risk.newsagent.util.TokenUtils;
import feign.RequestInterceptor;
import feign.RequestTemplate;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.context.annotation.Configuration;
import org.springframework.web.context.request.RequestAttributes;
import org.springframework.web.context.request.RequestContextHolder;
import org.springframework.web.context.request.ServletRequestAttributes;

import java.util.Objects;

/**
 * feign 接口 转发 token 和 trace
 *
 * @author yf014
 */
@Configuration
public class FeignInterceptor implements RequestInterceptor {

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
    public void apply(RequestTemplate requestTemplate) {
        addToken(requestTemplate);
        addTrace(requestTemplate);
    }

    private void addToken(RequestTemplate requestTemplate) {
        RequestAttributes requestAttributes = RequestContextHolder.getRequestAttributes();
        if (Objects.isNull(requestAttributes)) {
            return;
        }
        if (requestAttributes instanceof ServletRequestAttributes servletRequestAttributes) {
            HttpServletRequest httpServletRequest = servletRequestAttributes.getRequest();
            String token = TokenUtils.getToken(httpServletRequest);
            if (StrUtil.isNotBlank(token)) {
                requestTemplate.header(JWT_HEADER, token);
            }
        }
    }

    private void addTrace(RequestTemplate requestTemplate) {
        String traceId = MdcUtils.getTraceId(), spanId = MdcUtils.getSpanId();
        if (StrUtil.isBlank(traceId) || StrUtil.isBlank(spanId)) {
            return;
        }
        String traceparent = MdcUtils.getTraceparent(traceId, spanId);
        requestTemplate.header(TRACEPARENT, traceparent);
        requestTemplate.header(ZIPKIN_TRACE_ID, traceId);
        requestTemplate.header(ZIPKIN_SPAN_ID, spanId);
        requestTemplate.header(ZIPKIN_SAMPLED, ZIPKIN_SAMPLED_VALUE);
    }

}
