package com.hzbank.risk.newsagent.config.platform;

import com.hzbank.risk.newsagent.util.MdcScope;
import com.hzbank.risk.newsagent.util.MdcUtils;
import org.junit.jupiter.api.Test;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;
import reactor.core.scheduler.Schedulers;

import java.time.Duration;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.TimeUnit;

import static org.junit.jupiter.api.Assertions.*;

class ReactorMdcPropagationTest {
    @Test
    void propagatesScheduledAndPeriodicWorkWithoutContaminatingReusedWorker() throws Exception {
        var config = new ReactorMdcPropagationConfiguration();
        config.afterPropertiesSet();
        var worker = Schedulers.boundedElastic().createWorker();
        try (var empty = MdcScope.withSnapshot(null)) {
            var first = new CompletableFuture<Thread>();
            try (var task = MdcScope.withTaskContext(null, null, "op", "conv", "session", "run", "job")) {
                var expected = MdcUtils.getCopyOfContextMap();
                assertEquals(expected, Mono.fromCallable(MdcUtils::getCopyOfContextMap)
                        .subscribeOn(Schedulers.boundedElastic()).block(Duration.ofSeconds(5)));
                var emissions = Flux.interval(Duration.ofMillis(10)).take(2)
                        .map(tick -> MdcUtils.getCopyOfContextMap()).collectList().block(Duration.ofSeconds(5));
                assertEquals(java.util.List.of(expected, expected), emissions);
                worker.schedule(() -> {
                    if (expected.equals(MdcUtils.getCopyOfContextMap())) {
                        first.complete(Thread.currentThread());
                    } else {
                        first.completeExceptionally(new AssertionError());
                    }
                });
            }
            Thread thread = first.get(5, TimeUnit.SECONDS);
            var second = new CompletableFuture<Boolean>();
            worker.schedule(() -> second.complete(thread == Thread.currentThread()
                    && MdcUtils.getCopyOfContextMap().isEmpty()));
            assertTrue(second.get(5, TimeUnit.SECONDS));
        } finally {
            worker.dispose();
            config.destroy();
        }
    }
}
