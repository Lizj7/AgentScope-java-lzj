package com.hzbank.risk.newsagent.config;

import brave.Tracing;
import brave.TracingCustomizer;
import brave.handler.SpanHandler;
import brave.propagation.CurrentTraceContext;
import brave.propagation.Propagation;
import brave.sampler.Sampler;
import com.hzbank.risk.newsagent.util.IpUtils;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.actuate.autoconfigure.tracing.TracingProperties;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.boot.context.properties.IncompatibleConfigurationException;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Primary;
import org.springframework.stereotype.Component;

import java.util.List;

/**
 * 重写 org.springframework.boot.actuate.autoconfigure.tracing.BraveAutoConfiguration 中的 Tracing 创建
 * 原因为自动配置时，强制发送 zipkin 的服务名为 spring.application.name 的配置值
 * 而行内的 OpenZipkin 对该服务名与巨象系统中应用子系统的子系统编码绑定，进行翻译等操作
 * 所以增加配置类，覆盖源代码进行配置，追加 IP 和 PORT 配置
 *
 * @author yf014
 */
@Slf4j
@Component
@EnableConfigurationProperties(TracingProperties.class)
public class TracingConfig {

    @Value("${zipkin.service.name}")
    private String localServiceName;

    @Value("${server.port}")
    private int localPort;

    @Bean
    @Primary
    public Tracing braveTracing(TracingProperties properties, List<SpanHandler> spanHandlers,
                                List<TracingCustomizer> tracingCustomizers, CurrentTraceContext currentTraceContext,
                                Propagation.Factory propagationFactory, Sampler sampler) {
        if (properties.getBrave().isSpanJoiningSupported()) {
            if (properties.getPropagation().getType() != null
                    && properties.getPropagation().getType().contains(TracingProperties.Propagation.PropagationType.W3C)) {
                throw new IncompatibleConfigurationException("management.tracing.propagation.type",
                        "management.tracing.brave.span-joining-supported");
            }
            if (properties.getPropagation().getType() == null
                    && properties.getPropagation().getProduce().contains(TracingProperties.Propagation.PropagationType.W3C)) {
                throw new IncompatibleConfigurationException("management.tracing.propagation.produce",
                        "management.tracing.brave.span-joining-supported");
            }
            if (properties.getPropagation().getType() == null
                    && properties.getPropagation().getConsume().contains(TracingProperties.Propagation.PropagationType.W3C)) {
                throw new IncompatibleConfigurationException("management.tracing.propagation.consume",
                        "management.tracing.brave.span-joining-supported");
            }
        }
        Tracing.Builder builder = Tracing.newBuilder()
                .currentTraceContext(currentTraceContext)
                .traceId128Bit(true)
                .supportsJoin(properties.getBrave().isSpanJoiningSupported())
                .propagationFactory(propagationFactory)
                .sampler(sampler)
                .localServiceName(localServiceName)
                .localIp(IpUtils.getHostAddress())
                .localPort(localPort);
        spanHandlers.forEach(builder::addSpanHandler);
        for (TracingCustomizer tracingCustomizer : tracingCustomizers) {
            tracingCustomizer.customize(builder);
        }
        return builder.build();
    }

}
