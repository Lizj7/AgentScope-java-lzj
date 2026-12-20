package com.hzbank.risk.newsagent.config.platform;

import com.hzbank.risk.newsagent.storage.NasTextWriter;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.task.TaskExecutor;
import org.springframework.scheduling.annotation.EnableAsync;
import org.springframework.scheduling.concurrent.ThreadPoolTaskExecutor;

import lombok.extern.slf4j.Slf4j;

/**
 * NAS 归档专用线程池 + 开启 @Async。
 *
 * <p>独立于 agent-runtime worker，避免归档 IO 抢占 LLM 执行线程；队列满时丢弃任务并记日志，
 * 绝不阻塞或拒绝主流程（归档失败不应影响会话终态落库）。
 */
@Slf4j
@Configuration
@EnableAsync
public class NasArchiveExecutorConfiguration {

    /** 创建 nasArchiveExecutor Bean。 */
    @Bean("nasArchiveExecutor")
    public TaskExecutor nasArchiveExecutor() {
        ThreadPoolTaskExecutor executor = new ThreadPoolTaskExecutor();
        executor.setTaskDecorator(new ContextPropagatingTaskDecorator());
        executor.setCorePoolSize(5);
        executor.setMaxPoolSize(10);
        executor.setQueueCapacity(200);
        executor.setThreadNamePrefix("nas-archive-");
        executor.setWaitForTasksToCompleteOnShutdown(true);
        executor.setAwaitTerminationSeconds(30);
        // 队列满时静默丢弃：归档属尽力而为的旁路能力，不可反噬主流程
        executor.setRejectedExecutionHandler(
                (r, ex) -> log.warn("[NAS-ARCHIVE] queue full, dropping one archive task"));
        executor.initialize();
        return executor;
    }

    /** 创建 NasTextWriter Bean：无状态工具类，由容器统一托管供构造器注入。 */
    @Bean
    public NasTextWriter nasTextWriter() {
        return new NasTextWriter();
    }
}
