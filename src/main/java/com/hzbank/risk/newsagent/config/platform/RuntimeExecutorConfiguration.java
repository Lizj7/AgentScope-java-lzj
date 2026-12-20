package com.hzbank.risk.newsagent.config.platform;

import com.hzbank.risk.newsagent.common.platform.constant.RuntimeLimits;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.task.TaskDecorator;
import org.springframework.core.task.TaskExecutor;
import org.springframework.scheduling.TaskScheduler;
import org.springframework.scheduling.concurrent.ThreadPoolTaskExecutor;
import org.springframework.scheduling.concurrent.ThreadPoolTaskScheduler;

import java.util.concurrent.ThreadPoolExecutor;

/** RuntimeExecutorConfiguration 组件装配配置。 */
@Configuration
public class RuntimeExecutorConfiguration {

    /**
     * 强制绑定 Spring Boot 应用类加载器（LaunchedClassLoader）作为任务线程 TCCL，
     * 防止在 Reactor boundedElastic 线程首次触发线程池建线程时继承系统类加载器，
     * 导致 fat JAR 下 ServiceLoader（如 McpJsonMapper）找不到 BOOT-INF/lib 实现类。
     */
    private static TaskDecorator appClassLoaderDecorator() {
        ClassLoader appClassLoader = RuntimeExecutorConfiguration.class.getClassLoader();
        return runnable ->
                () -> {
                    Thread current = Thread.currentThread();
                    ClassLoader previous = current.getContextClassLoader();
                    current.setContextClassLoader(appClassLoader);
                    try {
                        runnable.run();
                    } finally {
                        current.setContextClassLoader(previous);
                    }
                };
    }

    /** 处理 agentRuntimeExecutor 对应的业务逻辑。 */
    @Bean("agentRuntimeExecutor")
    public TaskExecutor agentRuntimeExecutor(PlatformProperties properties) {
        ThreadPoolTaskExecutor executor = new ThreadPoolTaskExecutor();
        executor.setCorePoolSize(properties.getRuntimeWorkers());
        executor.setMaxPoolSize(properties.getRuntimeWorkers());
        executor.setQueueCapacity(properties.getRuntimeQueueCapacity());
        executor.setThreadNamePrefix("agent-runtime-");
        executor.setTaskDecorator(appClassLoaderDecorator());
        executor.setWaitForTasksToCompleteOnShutdown(true);
        executor.setAwaitTerminationSeconds(RuntimeLimits.EXECUTOR_SHUTDOWN_SECONDS);
        executor.setRejectedExecutionHandler(new ThreadPoolExecutor.AbortPolicy());
        executor.initialize();
        return executor;
    }

    /** 外部服务独立线程池，容量不足时留在数据库中排队。 */
    @Bean("asyncServiceJobExecutor")
    public ThreadPoolTaskExecutor asyncServiceJobExecutor(PlatformProperties properties) {
        ThreadPoolTaskExecutor executor = new ThreadPoolTaskExecutor();
        executor.setCorePoolSize(properties.getAsyncJobCorePoolSize());
        executor.setMaxPoolSize(properties.getAsyncJobMaxPoolSize());
        executor.setQueueCapacity(0);
        executor.setThreadNamePrefix("async-service-job-");
        executor.setTaskDecorator(appClassLoaderDecorator());
        executor.setRejectedExecutionHandler(new ThreadPoolExecutor.AbortPolicy());
        return executor;
    }

    /** 处理 chatRuntimeExecutor 对应的业务逻辑。 */
    @Bean("chatRuntimeExecutor")
    public TaskExecutor chatRuntimeExecutor(PlatformProperties properties) {
        ThreadPoolTaskExecutor executor = new ThreadPoolTaskExecutor();
        executor.setCorePoolSize(properties.getRuntimeWorkers());
        executor.setMaxPoolSize(properties.getRuntimeWorkers());
        executor.setQueueCapacity(properties.getRuntimeQueueCapacity());
        executor.setThreadNamePrefix("chat-runtime-");
        executor.setTaskDecorator(appClassLoaderDecorator());
        executor.setWaitForTasksToCompleteOnShutdown(true);
        executor.setAwaitTerminationSeconds(RuntimeLimits.EXECUTOR_SHUTDOWN_SECONDS);
        executor.setRejectedExecutionHandler(new ThreadPoolExecutor.AbortPolicy());
        executor.initialize();
        return executor;
    }

    /** 处理 agentRuntimeHeartbeatScheduler 对应的业务逻辑。 */
    @Bean("agentRuntimeHeartbeatScheduler")
    public TaskScheduler agentRuntimeHeartbeatScheduler() {
        ThreadPoolTaskScheduler scheduler = new ThreadPoolTaskScheduler();
        scheduler.setPoolSize(4);
        scheduler.setThreadNamePrefix("agent-runtime-heartbeat-");
        scheduler.setWaitForTasksToCompleteOnShutdown(true);
        scheduler.setAwaitTerminationSeconds(RuntimeLimits.HEARTBEAT_SHUTDOWN_SECONDS);
        scheduler.initialize();
        return scheduler;
    }
}
