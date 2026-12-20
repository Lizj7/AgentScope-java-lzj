package com.hzbank.risk.newsagent.config.platform;

import com.hzbank.risk.newsagent.util.MdcScope;
import org.junit.jupiter.api.Test;
import org.slf4j.MDC;

import java.util.Map;
import java.util.concurrent.Executors;
import java.util.concurrent.ExecutionException;

import static org.junit.jupiter.api.Assertions.*;

class ContextPropagatingTaskDecoratorTest {
    @Test
    void restoresClassLoaderAndContextOnSameWorkerEvenAfterFailure() throws Exception {
        var pool = Executors.newSingleThreadExecutor();
        var decorator = new ContextPropagatingTaskDecorator();
        var loader = ClassLoader.getPlatformClassLoader();
        try (var empty = MdcScope.withSnapshot(null)) {
            pool.submit(() -> Thread.currentThread().setContextClassLoader(loader)).get();
            try (var request = MdcScope.withSnapshot(Map.of("traceId", "parent"))) {
                var future = pool.submit(decorator.decorate(() -> {
                    assertEquals("parent", MDC.get("traceId"));
                    assertSame(ContextPropagatingTaskDecorator.class.getClassLoader(),
                            Thread.currentThread().getContextClassLoader());
                    throw new IllegalArgumentException();
                }));
                assertInstanceOf(IllegalArgumentException.class,
                        assertThrows(ExecutionException.class, future::get).getCause());
            }
            pool.submit(() -> {
                assertSame(loader, Thread.currentThread().getContextClassLoader());
                assertNull(MDC.get("traceId"));
            }).get();
            pool.submit(decorator.decorate(() -> assertNull(MDC.get("traceId")))).get();
        } finally {
            pool.shutdownNow();
        }
    }
}
