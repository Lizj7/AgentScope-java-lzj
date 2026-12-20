package com.hzbank.risk.newsagent.config.platform;

import com.hzbank.risk.newsagent.util.MdcScope;
import org.slf4j.MDC;
import org.springframework.core.task.TaskDecorator;

import java.util.Map;

/** Spring 异步任务同时透传日志快照和应用类加载器。 */
public final class ContextPropagatingTaskDecorator implements TaskDecorator {
    /** 提交时捕获 MDC，执行时固定使用 fat JAR 的 LaunchedClassLoader 以支持 ServiceLoader。 */
    @Override
    public Runnable decorate(Runnable runnable) {
        Map<String, String> snapshot = MDC.getCopyOfContextMap();
        return () -> {
            Thread thread = Thread.currentThread();
            ClassLoader previous = thread.getContextClassLoader();
            try (MdcScope ignored = MdcScope.withSnapshot(snapshot)) {
                thread.setContextClassLoader(ContextPropagatingTaskDecorator.class.getClassLoader());
                runnable.run();
            } finally {
                thread.setContextClassLoader(previous);
            }
        };
    }
}
