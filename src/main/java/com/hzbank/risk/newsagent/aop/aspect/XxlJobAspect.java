package com.hzbank.risk.newsagent.aop.aspect;

import com.hzbank.risk.newsagent.util.MdcScope;
import com.xxl.job.core.handler.annotation.XxlJob;
import io.micrometer.tracing.Span;
import io.micrometer.tracing.TraceContext;
import io.micrometer.tracing.Tracer;
import lombok.RequiredArgsConstructor;
import org.aspectj.lang.annotation.Aspect;
import org.aspectj.lang.annotation.Around;
import org.aspectj.lang.ProceedingJoinPoint;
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

    /** XXL-Job 调度线程复用，任务退出时归还外层 MDC 并结束 span。 */
    @Around(value = "@annotation(xxlJob)")
    public Object runJob(ProceedingJoinPoint joinPoint, XxlJob xxlJob) throws Throwable {
        Span span = tracer.nextSpan();
        try {
            TraceContext context = span.context();
            try (MdcScope ignored = MdcScope.withTaskContext(
                    context.traceId(), context.spanId(), null, null, null, null, null)) {
                return joinPoint.proceed();
            }
        } finally {
            span.end();
        }
    }
}
