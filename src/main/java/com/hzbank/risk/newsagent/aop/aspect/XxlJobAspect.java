package com.hzbank.risk.newsagent.aop.aspect;

import com.hzbank.risk.newsagent.util.MdcUtils;
import com.xxl.job.core.handler.annotation.XxlJob;
import io.micrometer.tracing.Span;
import io.micrometer.tracing.TraceContext;
import io.micrometer.tracing.Tracer;
import lombok.RequiredArgsConstructor;
import org.aspectj.lang.annotation.Aspect;
import org.aspectj.lang.annotation.Before;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;

/**
 * @author yf014
 */
@Aspect
@Component
@RequiredArgsConstructor(onConstructor = @__(@Autowired))
public class XxlJobAspect {

    private final Tracer tracer;

    private static final String ZIPKIN_TRACE_ID = "X-B3-TraceId";

    private static final String ZIPKIN_SPAN_ID = "X-B3-SpanId";

    @Before(value = "@annotation(xxlJob)")
    public void xxlJobBefore(XxlJob xxlJob) {
        Span span = tracer.nextSpan();
        TraceContext traceContext = span.context();
        MdcUtils.putTraceId(traceContext.traceId());
        MdcUtils.putSpanId(traceContext.spanId());
        MdcUtils.put(ZIPKIN_TRACE_ID, traceContext.traceId());
        MdcUtils.put(ZIPKIN_SPAN_ID, traceContext.spanId());
        span.end();
    }

}
