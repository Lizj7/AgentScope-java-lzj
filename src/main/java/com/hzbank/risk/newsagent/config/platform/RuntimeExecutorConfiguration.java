package com.hzbank.risk.newsagent.config.platform;

import com.hzbank.risk.newsagent.common.platform.constant.RuntimeLimits;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.task.TaskExecutor;
import org.springframework.scheduling.TaskScheduler;
import org.springframework.scheduling.concurrent.ThreadPoolTaskExecutor;
import org.springframework.scheduling.concurrent.ThreadPoolTaskScheduler;

import java.util.concurrent.ThreadPoolExecutor;

/** RuntimeExecutorConfiguration 组件装配配置。 */
@Configuration
public class RuntimeExecutorConfiguration {

    /** 处理 agentRuntimeExecutor 对应的业务逻辑。 */
    @Bean("agentRuntimeExecutor")
    public TaskExecutor agentRuntimeExecutor(PlatformProperties properties) {
        ThreadPoolTaskExecutor executor = new ThreadPoolTaskExecutor();
        executor.setCorePoolSize(properties.getRuntimeWorkers());
        executor.setMaxPoolSize(properties.getRuntimeWorkers());
        executor.setQueueCapacity(properties.getRuntimeQueueCapacity());
        executor.setThreadNamePrefix("agent-runtime-");
        executor.setWaitForTasksToCompleteOnShutdown(true);
        executor.setAwaitTerminationSeconds(RuntimeLimits.EXECUTOR_SHUTDOWN_SECONDS);
        executor.setRejectedExecutionHandler(new ThreadPoolExecutor.AbortPolicy());
        executor.initialize();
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
        scheduler.setPoolSize(1);
        scheduler.setThreadNamePrefix("agent-runtime-heartbeat-");
        scheduler.setWaitForTasksToCompleteOnShutdown(true);
        scheduler.setAwaitTerminationSeconds(RuntimeLimits.HEARTBEAT_SHUTDOWN_SECONDS);
        scheduler.initialize();
        return scheduler;
    }
}
