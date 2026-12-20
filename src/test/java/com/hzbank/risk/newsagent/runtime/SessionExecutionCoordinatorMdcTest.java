package com.hzbank.risk.newsagent.runtime;

import ch.qos.logback.classic.Logger;
import ch.qos.logback.classic.PatternLayout;
import ch.qos.logback.classic.spi.ILoggingEvent;
import ch.qos.logback.core.read.ListAppender;
import com.hzbank.risk.newsagent.config.platform.PlatformProperties;
import com.hzbank.risk.newsagent.config.platform.RuntimeExecutorConfiguration;
import com.hzbank.risk.newsagent.runtime.RuntimeModels.RuntimeCheckpoint;
import com.hzbank.risk.newsagent.service.platform.RunArchiveService;
import com.hzbank.risk.newsagent.service.platform.RuntimeJournalService;
import com.hzbank.risk.newsagent.util.MdcScope;
import com.hzbank.risk.newsagent.util.MdcUtils;
import com.hzbank.risk.newsagent.util.SessionTraceCache;
import org.junit.jupiter.api.Test;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.concurrent.ThreadPoolTaskExecutor;
import org.springframework.scheduling.concurrent.ThreadPoolTaskScheduler;

import java.nio.file.Path;
import java.util.Map;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class SessionExecutionCoordinatorMdcTest {
    @Test
    void capturesExecutionAndLeaseLossOnRealPools() throws Exception {
        var config = new RuntimeExecutorConfiguration();
        var properties = new PlatformProperties();
        var executor = (ThreadPoolTaskExecutor) config.agentRuntimeExecutor(properties);
        var scheduler = (ThreadPoolTaskScheduler) config.agentRuntimeHeartbeatScheduler();
        var journal = mock(RuntimeJournalService.class);
        var runtime = mock(AgentScopeRuntime.class);
        var checkpoint = new RuntimeCheckpoint("session-mdc", "run-mdc", "agent", "conv-mdc", "221588",
                null, null, null, null, null, null);
        var done = new CountDownLatch(1);
        var leaseLost = new CountDownLatch(1);
        var coordinator = new SessionExecutionCoordinator(executor, scheduler, runtime, journal, properties,
                mock(RunArchiveService.class), event -> done.countDown());
        when(journal.claimExecution(checkpoint)).thenReturn(true);
        when(journal.heartbeat(checkpoint)).thenReturn(false);
        when(runtime.registeringExecute(eq(checkpoint), any())).thenAnswer(call -> {
            assertTrue(leaseLost.await(5, TimeUnit.SECONDS));
            throw new IllegalStateException("测试执行失败");
        });
        var logger = (Logger) LoggerFactory.getLogger(SessionExecutionCoordinator.class);
        var events = new ListAppender<ILoggingEvent>() {
            @Override
            protected void append(ILoggingEvent event) {
                event.prepareForDeferredProcessing();
                super.append(event);
                if (event.getThreadName().startsWith("agent-runtime-heartbeat-")) {
                    leaseLost.countDown();
                }
            }
        };
        events.start();
        logger.addAppender(events);
        String trace = MdcUtils.newTraceId();
        try (var origin = MdcScope.withTaskContext(trace, null, null, null, null, null, null)) {
            SessionTraceCache.remember(checkpoint.sessionId());
            try (var other = MdcScope.withTaskContext(null, null, "old", null, "other", null, "dirty")) {
                coordinator.submitCheckpointAsync(checkpoint);
                assertTrue(done.await(10, TimeUnit.SECONDS));
                assertEquals("dirty", org.slf4j.MDC.get("jobId"));
            }
        } finally {
            executor.shutdown();
            scheduler.shutdown();
            logger.detachAppender(events);
            events.stop();
        }
        var expected = Map.of("traceId", trace, "sessionId", "session-mdc", "runId", "run-mdc",
                "convId", "conv-mdc", "operNo", "221588");
        for (String prefix : new String[]{"agent-runtime-heartbeat-", "agent-runtime-1"}) {
            var event = events.list.stream().filter(e -> e.getThreadName().startsWith(prefix)).findFirst().orElseThrow();
            var mdc = event.getMDCPropertyMap();
            expected.forEach((key, value) -> assertEquals(value, mdc.get(key)));
            assertNull(mdc.get("jobId"));
            assertTrue(mdc.get("spanId").matches("[0-9a-f]{16}"));
            String line = format(logger, event);
            assertTrue(line.matches("[0-9-]{10} [0-9:.]{12} .*"));
            assertTrue(line.contains("[risk-agent," + trace + "," + mdc.get("spanId") + "] ["
                    + event.getThreadName() + "] [221588|conv-mdc|session-mdc|run-mdc|-]"));
            System.out.println(line);
        }
    }

    private String format(Logger logger, ILoggingEvent event) throws Exception {
        var factory = javax.xml.parsers.DocumentBuilderFactory.newInstance();
        var document = factory.newDocumentBuilder().parse(Path.of("src/main/resources/logback-spring.xml").toFile());
        var properties = document.getElementsByTagName("property");
        var values = new java.util.HashMap<String, String>();
        for (int i = 0; i < properties.getLength(); i++) {
            var property = (org.w3c.dom.Element) properties.item(i);
            values.put(property.getAttribute("name"), property.getAttribute("value"));
        }
        var layout = new PatternLayout();
        layout.setContext(logger.getLoggerContext());
        layout.setPattern(values.get("TRACE_ENCODE_PATTERN").replace("${APP_NAME}", values.get("APP_NAME")));
        layout.start();
        return layout.doLayout(event).lines().findFirst().orElseThrow();
    }
}
