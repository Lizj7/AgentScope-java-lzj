package com.hzbank.risk.newsagent.config;

import com.hzbank.risk.newsagent.runtime.McpClientFactory;
import com.hzbank.risk.newsagent.util.MdcScope;
import com.hzbank.risk.newsagent.util.MdcUtils;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;
import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** 紧接 Spring MVC Observation 过滤器，覆盖白名单、文件和 SSE 响应。 */
@Component
@Order(Ordered.HIGHEST_PRECEDENCE + 2)
public class TraceContextFilter extends OncePerRequestFilter {
    private static final Pattern CONVERSATION = Pattern.compile("/conversations/([^/]+)");
    private static final Pattern PARENT = Pattern.compile("00-([a-f0-9]{32})-([a-f0-9]{16})-[a-f0-9]{2}");
    private static final String TRACE_ATTRIBUTE = TraceContextFilter.class.getName() + ".trace";

    /** MVC 异步派发再次进入拦截器时也必须有独立作用域。 */
    @Override
    protected boolean shouldNotFilterAsyncDispatch() {
        return false;
    }

    /** 在响应提交前写入追踪头，退出时还原外层 Brave 上下文。 */
    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain chain)
            throws ServletException, IOException {
        String trace = MdcUtils.getTraceId();
        String span = MdcUtils.getSpanId();
        if (trace == null || trace.isBlank()) {
            trace = inboundTrace(request);
            span = null;
        }
        Matcher path = CONVERSATION.matcher(request.getRequestURI());
        String conversation = path.find() ? path.group(1) : request.getHeader(McpClientFactory.HEADER_CONVERSATION_ID);
        try (MdcScope ignored = MdcScope.withTaskContext(trace, span, null, conversation,
                request.getHeader(McpClientFactory.HEADER_AGENT_SESSION_ID),
                request.getHeader(McpClientFactory.HEADER_AGENT_RUN_ID), null)) {
            request.setAttribute(TRACE_ATTRIBUTE, MdcUtils.getTraceId());
            response.setHeader("trace-id", MdcUtils.getTraceId());
            chain.doFilter(request, response);
        }
    }

    /** 只接受非零十六进制追踪号，远端 parent span 不作为本地 span。 */
    private String inboundTrace(HttpServletRequest request) {
        if (request.getAttribute(TRACE_ATTRIBUTE) instanceof String saved) {
            return saved;
        }
        String parent = request.getHeader("traceparent");
        if (parent != null) {
            Matcher matcher = PARENT.matcher(parent);
            if (matcher.matches() && !matcher.group(1).matches("0+") && !matcher.group(2).matches("0+")) {
                return matcher.group(1);
            }
        }
        for (String name : new String[]{"X-B3-TraceId", "X-Trace-Id"}) {
            String value = request.getHeader(name);
            if (value != null && value.matches("(?i)[a-f0-9]{16}([a-f0-9]{16})?") && !value.matches("0+")) {
                return value.toLowerCase(Locale.ROOT);
            }
        }
        return null;
    }
}
