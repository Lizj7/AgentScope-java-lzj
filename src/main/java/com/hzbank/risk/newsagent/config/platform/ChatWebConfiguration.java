package com.hzbank.risk.newsagent.config.platform;

import com.hzbank.risk.newsagent.common.platform.constant.ChatLimits;
import com.hzbank.risk.newsagent.common.platform.constant.RuntimeLimits;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.scheduling.concurrent.ThreadPoolTaskExecutor;
import org.springframework.web.servlet.config.annotation.AsyncSupportConfigurer;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

import java.util.concurrent.ThreadPoolExecutor;

/** ChatWebConfiguration 组件装配配置。 */
@Configuration
public class ChatWebConfiguration implements WebMvcConfigurer {

    private final ThreadPoolTaskExecutor chatHttpExecutor;

    public ChatWebConfiguration(PlatformProperties properties) {
        this.chatHttpExecutor = createExecutor(properties);
    }

    /** 处理 chatHttpExecutor 对应的业务逻辑。 */
    private ThreadPoolTaskExecutor createExecutor(PlatformProperties properties) {
        ThreadPoolTaskExecutor executor = new ThreadPoolTaskExecutor();
        executor.setCorePoolSize(properties.getRuntimeWorkers());
        executor.setMaxPoolSize(properties.getRuntimeWorkers());
        executor.setQueueCapacity(properties.getRuntimeQueueCapacity());
        executor.setThreadNamePrefix("chat-http-");
        executor.setRejectedExecutionHandler(new ThreadPoolExecutor.AbortPolicy());
        executor.setWaitForTasksToCompleteOnShutdown(true);
        executor.setAwaitTerminationSeconds(RuntimeLimits.EXECUTOR_SHUTDOWN_SECONDS);
        return executor;
    }

    /** 处理 configureAsyncSupport 对应的业务逻辑。 */
    @Override
    public void configureAsyncSupport(AsyncSupportConfigurer configurer) {
        configurer
                .setTaskExecutor(chatHttpExecutor)
                .setDefaultTimeout(ChatLimits.HTTP_ASYNC_TIMEOUT_MILLIS);
    }
}
