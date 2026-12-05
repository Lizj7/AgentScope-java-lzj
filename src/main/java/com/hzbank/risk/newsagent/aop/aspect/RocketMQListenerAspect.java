/*
package com.hzbank.risk.newsagent.aop.aspect;

import com.hzbank.risk.newsagent.util.MdcUtils;
import io.micrometer.tracing.TraceContext;
import io.micrometer.tracing.Tracer;
import lombok.RequiredArgsConstructor;
import org.apache.rocketmq.common.message.Message;
import org.aspectj.lang.JoinPoint;
import org.aspectj.lang.annotation.Aspect;
import org.aspectj.lang.annotation.Before;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;

import java.util.Map;

*/
/**
 * @author yf014
 *//*

@Aspect
@Component
@RequiredArgsConstructor(onConstructor = @__(@Autowired))
public class RocketMQListenerAspect {

    private final Tracer tracer;

    private static final String TRACE_ID = "traceId";

    private static final String SPAN_ID = "spanId";

    private static final String ZIPKIN_TRACE_ID = "X-B3-TraceId";

    private static final String ZIPKIN_SPAN_ID = "X-B3-SpanId";

    @Before("execution(* com.hzbank.risk.newsagent.mq.rocket.consumer.RocketTestConsumer.*(..))")
    public void rocketMqListenerBefore(JoinPoint joinPoint) {
        Object[] args = joinPoint.getArgs();
        boolean flag = true;
        for (Object arg : args) {
            if (arg instanceof Message message) {
                Map<String, String> properties = message.getProperties();
                String traceId = properties.get(TRACE_ID);
                String spanId = properties.get(SPAN_ID);
                MdcUtils.putTraceId(traceId);
                MdcUtils.putSpanId(spanId);
                MdcUtils.put(ZIPKIN_TRACE_ID, traceId);
                MdcUtils.put(ZIPKIN_SPAN_ID, spanId);
                flag = false;
                break;
            }
        }
        if (flag) {
            Span span = tracer.nextSpan();
            TraceContext traceContext = span.context();
            MdcUtils.putTraceId(traceContext.traceId());
            MdcUtils.putSpanId(traceContext.spanId());
            MdcUtils.put(ZIPKIN_TRACE_ID, traceContext.traceId());
            MdcUtils.put(ZIPKIN_SPAN_ID, traceContext.spanId());
            span.end();
        }
    }

}
*/
