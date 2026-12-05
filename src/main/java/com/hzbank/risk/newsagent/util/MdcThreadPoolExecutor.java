package com.hzbank.risk.newsagent.util;

import org.jetbrains.annotations.NotNull;

import java.util.concurrent.*;

/**
 * @author yf014
 */
@SuppressWarnings("unused")
public class MdcThreadPoolExecutor extends ThreadPoolExecutor {

    public MdcThreadPoolExecutor(int corePoolSize, int maximumPoolSize, long keepAliveTime, @NotNull TimeUnit unit,
                                 @NotNull BlockingQueue<Runnable> workQueue) {
        super(corePoolSize, maximumPoolSize, keepAliveTime, unit, workQueue);
    }

    public MdcThreadPoolExecutor(int corePoolSize, int maximumPoolSize, long keepAliveTime, @NotNull TimeUnit unit,
                                 @NotNull BlockingQueue<Runnable> workQueue, ThreadFactory threadFactory) {
        super(corePoolSize, maximumPoolSize, keepAliveTime, unit, workQueue, threadFactory);
    }

    public MdcThreadPoolExecutor(int corePoolSize, int maximumPoolSize, long keepAliveTime, @NotNull TimeUnit unit,
                                 @NotNull BlockingQueue<Runnable> workQueue, ThreadFactory threadFactory,
                                 RejectedExecutionHandler handler) {
        super(corePoolSize, maximumPoolSize, keepAliveTime, unit, workQueue, threadFactory, handler);
    }

    @Override
    public void execute(@NotNull Runnable runnable) {
        super.execute(MdcRunnable.builder().runnable(runnable).build());
    }

    @NotNull
    @Override
    public <V> Future<V> submit(@NotNull Callable<V> callable) {
        return super.submit(MdcCallable.<V>builder().callable(callable).build());
    }

}
