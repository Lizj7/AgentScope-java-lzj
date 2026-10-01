package com.agentscope.platform.config;

import java.util.concurrent.ThreadPoolExecutor;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.task.TaskExecutor;
import org.springframework.scheduling.concurrent.ThreadPoolTaskExecutor;

@Configuration
public class RuntimeExecutorConfiguration {

    @Bean("agentRuntimeExecutor")
    public TaskExecutor agentRuntimeExecutor(PlatformProperties properties) {
        ThreadPoolTaskExecutor executor = new ThreadPoolTaskExecutor();
        executor.setCorePoolSize(properties.getRuntimeWorkers());
        executor.setMaxPoolSize(properties.getRuntimeWorkers());
        executor.setQueueCapacity(properties.getRuntimeQueueCapacity());
        executor.setThreadNamePrefix("agent-runtime-");
        executor.setWaitForTasksToCompleteOnShutdown(true);
        executor.setAwaitTerminationSeconds(30);
        executor.setRejectedExecutionHandler(new ThreadPoolExecutor.AbortPolicy());
        executor.initialize();
        return executor;
    }
}
