package com.hzbank.risk.newsagent.config;

import com.hzbank.risk.newsagent.util.MdcScope;
import com.hzbank.risk.newsagent.util.MdcUtils;
import org.junit.jupiter.api.Test;
import org.slf4j.MDC;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;

import java.io.IOException;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

class TraceContextFilterTest {
    private final TraceContextFilter filter = new TraceContextFilter();

    @Test
    void reusesValidatedHeadersBeforeStreamingAndCleansUp() throws Exception {
        String trace = MdcUtils.newTraceId();
        for (String header : new String[]{"traceparent", "X-B3-TraceId", "X-Trace-Id"}) {
            var request = new MockHttpServletRequest("GET", "/api/v1/conversations/conv-1/events");
            request.addHeader(header, header.equals("traceparent") ? "00-" + trace + "-123456789abcdef0-01" : trace);
            request.addHeader("X-Agent-Session-Id", "session");
            request.addHeader("X-Agent-Run-Id", "run");
            var response = new MockHttpServletResponse();
            try (var dirty = MdcScope.withSnapshot(Map.of("jobId", "old"))) {
                filter.doFilter(request, response, (req, res) -> {
                    assertEquals(trace, response.getHeader("trace-id"));
                    assertEquals(trace, MdcUtils.getTraceId());
                    assertEquals("conv-1", MDC.get("convId"));
                    assertEquals("session", MDC.get("sessionId"));
                    assertEquals("run", MDC.get("runId"));
                    assertNull(MDC.get("jobId"));
                    res.flushBuffer();
                });
                assertEquals(Map.of("jobId", "old"), MDC.getCopyOfContextMap());
            }
        }
    }

    @Test
    void generatesFallbackAndPreservesOuterBraveEvenOnException() {
        var request = new MockHttpServletRequest();
        request.addHeader("X-B3-TraceId", "0000000000000000");
        request.addHeader("X-Trace-Id", "invalid");
        var response = new MockHttpServletResponse();
        try (var empty = MdcScope.withSnapshot(null)) {
            assertThrows(IOException.class, () -> filter.doFilter(request, response, (req, res) -> {
                assertTrue(MdcUtils.getSpanId().matches("[0-9a-f]{16}"));
                throw new IOException();
            }));
            assertTrue(response.getHeader("trace-id").matches("[0-9a-f]{32}"));
            assertNull(MdcUtils.getTraceId());
            try (var brave = MdcScope.newTask()) {
                var parent = MDC.getCopyOfContextMap();
                assertThrows(IOException.class, () -> filter.doFilter(request, response, (req, res) -> {
                    assertEquals(parent.get("traceId"), response.getHeader("trace-id"));
                    assertEquals(parent.get("spanId"), MdcUtils.getSpanId());
                    throw new IOException();
                }));
                assertEquals(parent, MDC.getCopyOfContextMap());
            }
        }
    }
}
