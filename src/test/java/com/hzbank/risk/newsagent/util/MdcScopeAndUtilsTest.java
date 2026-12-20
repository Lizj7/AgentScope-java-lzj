package com.hzbank.risk.newsagent.util;

import org.junit.jupiter.api.Test;
import org.slf4j.MDC;

import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

class MdcScopeAndUtilsTest {
    @Test
    void removesOnlyNamedKeyAndRestoresAfterNestedFailure() {
        var before = MDC.getCopyOfContextMap();
        try (var outer = MdcScope.withTaskContext(null, null, "op", "conv", "session", "run", "job")) {
            var span = MdcUtils.getSpanId();
            MdcUtils.remove("jobId");
            assertNull(MDC.get("jobId"));
            assertTrue(span.matches("[a-f0-9]{16}"));
            assertEquals(span, MdcUtils.getSpanId());
            var parent = MDC.getCopyOfContextMap();
            assertThrows(IllegalStateException.class, () -> {
                try (var inner = MdcScope.newTask()) {
                    assertNull(MDC.get("operNo"));
                    assertNotEquals(parent.get("traceId"), MdcUtils.getTraceId());
                    assertEquals(MdcUtils.getTraceId(), MDC.get("X-B3-TraceId"));
                    throw new IllegalStateException();
                }
            });
            assertEquals(parent, MDC.getCopyOfContextMap());
        }
        assertEquals(before, MDC.getCopyOfContextMap());
    }

    @Test
    void emptySubmissionClearsDirtyWorkerThenRestoresIt() throws Exception {
        try (var outer = MdcScope.withSnapshot(null)) {
            var run = MdcRunnable.builder().runnable(() -> assertNull(MDC.get("dirty"))).build();
            var call = MdcCallable.<String>builder().callable(() -> MDC.get("dirty")).build();
            var get = MdcSupplier.<String>builder().supplier(() -> MDC.get("dirty")).build();
            try (var dirty = MdcScope.withSnapshot(Map.of("dirty", "old"))) {
                run.run();
                assertNull(call.call());
                assertNull(get.get());
                assertEquals(Map.of("dirty", "old"), MDC.getCopyOfContextMap());
            }
        }
    }

    @Test
    void cacheMissDoesNotBorrowEventTraceAndRetryReplacesOrigin() {
        try (var origin = MdcScope.newTask()) {
            String id = MdcUtils.newTraceId();
            String trace = SessionTraceCache.resolve(id);
            assertTrue(trace.matches("[a-f0-9]{32}"));
            assertNotEquals(trace, MdcUtils.getTraceId());
            assertEquals(trace, SessionTraceCache.resolve(id));
            SessionTraceCache.remember(id);
            assertEquals(MdcUtils.getTraceId(), SessionTraceCache.resolve(id));
        }
    }
}
